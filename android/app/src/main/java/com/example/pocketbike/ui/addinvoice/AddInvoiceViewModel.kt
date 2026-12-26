package com.example.pocketbike.ui.addinvoice

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pocketbike.BuildConfig
import com.example.pocketbike.data.Bike
import com.example.pocketbike.data.GarageRepository
import com.example.pocketbike.data.InvalidPdfFileException
import com.example.pocketbike.data.InvoiceInsert
import com.example.pocketbike.data.PdfFileHelper
import com.example.pocketbike.data.PdfUploadException
import com.example.pocketbike.data.SelectedPdfFile
import com.example.pocketbike.ui.common.DateFormatting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class AddInvoiceUiState(
    val bike: Bike? = null,
    val title: String = "",
    val selectedDate: LocalDate? = null,
    val invoiceNumber: String = "",
    val selectedPdf: SelectedPdfFile? = null,
    val isValidatingPdf: Boolean = false,
    val titleError: String? = null,
    val dateError: String? = null,
    val invoiceNumberError: String? = null,
    val fileError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
    val isSaved: Boolean = false
)

class AddInvoiceViewModel(
    private val bikeId: String,
    private val repository: GarageRepository = GarageRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddInvoiceUiState())
    val uiState: StateFlow<AddInvoiceUiState> = _uiState.asStateFlow()

    init {
        loadBikeSummary()
    }

    private fun loadBikeSummary() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            return
        }

        viewModelScope.launch {
            try {
                val bike = repository.getBike(bikeId)
                _uiState.update { it.copy(bike = bike) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load bike summary for add invoice screen", e)
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.update {
            it.copy(title = value, titleError = null, submitError = null)
        }
    }

    fun onDateSelected(date: LocalDate) {
        _uiState.update {
            it.copy(selectedDate = date, dateError = null, submitError = null)
        }
    }

    fun onInvoiceNumberChange(value: String) {
        _uiState.update {
            it.copy(invoiceNumber = value, invoiceNumberError = null, submitError = null)
        }
    }

    fun onPdfSelected(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isValidatingPdf = true,
                    fileError = null,
                    submitError = null
                )
            }
            try {
                val validated = withContext(Dispatchers.IO) {
                    PdfFileHelper.inspectAndValidatePdf(appContext, uri)
                }
                _uiState.update {
                    it.copy(
                        selectedPdf = validated,
                        isValidatingPdf = false,
                        fileError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidPdfFileException) {
                _uiState.update {
                    it.copy(
                        selectedPdf = null,
                        isValidatingPdf = false,
                        fileError = e.message ?: "Wybrany plik nie jest poprawnym dokumentem PDF."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to validate selected PDF", e)
                _uiState.update {
                    it.copy(
                        selectedPdf = null,
                        isValidatingPdf = false,
                        fileError = "Nie udało się odczytać wybranego pliku PDF."
                    )
                }
            }
        }
    }

    fun submit(context: Context) {
        val current = _uiState.value
        if (current.isSubmitting || current.isValidatingPdf || current.isSaved) return

        val trimmedTitle = current.title.trim()
        val selectedDate = current.selectedDate
        val trimmedInvoiceNumber = current.invoiceNumber.trim()
        val selectedPdf = current.selectedPdf

        val titleError = if (trimmedTitle.isBlank()) {
            "Podaj nazwę faktury"
        } else {
            null
        }
        val dateError = if (selectedDate == null) {
            "Wybierz datę wystawienia"
        } else {
            null
        }
        val invoiceNumberError = if (trimmedInvoiceNumber.isBlank()) {
            "Podaj numer faktury"
        } else {
            null
        }
        val fileError = if (selectedPdf == null) {
            "Wybierz plik PDF z fakturą"
        } else {
            null
        }

        if (titleError != null || dateError != null || invoiceNumberError != null || fileError != null) {
            _uiState.update {
                it.copy(
                    titleError = titleError,
                    dateError = dateError,
                    invoiceNumberError = invoiceNumberError,
                    fileError = fileError,
                    submitError = null
                )
            }
            return
        }

        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            _uiState.update {
                it.copy(
                    submitError = "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL i SUPABASE_ANON_KEY w local.properties."
                )
            }
            return
        }

        val appContext = context.applicationContext
        val invoiceInsert = InvoiceInsert(
            bikeId = bikeId,
            title = trimmedTitle,
            issueDate = DateFormatting.formatToIso(selectedDate!!),
            invoiceNumber = trimmedInvoiceNumber,
            pdfPath = ""
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, submitError = null) }
            try {
                val pdfBytes = withContext(Dispatchers.IO) {
                    PdfFileHelper.readPdfBytes(appContext, selectedPdf!!.uri)
                }
                repository.addInvoice(invoiceInsert = invoiceInsert, pdfBytes = pdfBytes)
                _uiState.update { it.copy(isSubmitting = false, isSaved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidPdfFileException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        fileError = e.message ?: "Wybrany plik nie jest poprawnym dokumentem PDF."
                    )
                }
            } catch (e: PdfUploadException) {
                Log.e(TAG, "Failed to upload invoice PDF", e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = e.message
                            ?: "Nie udało się przesłać pliku PDF. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save invoice", e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = "Nie udało się zapisać faktury. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "AddInvoiceViewModel"

        fun factory(bikeId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AddInvoiceViewModel(bikeId = bikeId) as T
                }
            }
    }
}
