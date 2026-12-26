package com.example.pocketbike.ui.invoices

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pocketbike.BuildConfig
import com.example.pocketbike.data.Bike
import com.example.pocketbike.data.GarageRepository
import com.example.pocketbike.data.Invoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface InvoicesLoadState {
    data object Loading : InvoicesLoadState
    data class Error(val message: String) : InvoicesLoadState
    data class Success(val invoices: List<Invoice>) : InvoicesLoadState
}

data class InvoicesUiState(
    val bike: Bike? = null,
    val invoicesState: InvoicesLoadState = InvoicesLoadState.Loading,
    val openingInvoiceId: String? = null,
    val deletingInvoiceId: String? = null,
    val pendingOpenUrl: String? = null,
    val snackbarMessage: String? = null
)

class InvoicesViewModel(
    private val bikeId: String,
    private val repository: GarageRepository = GarageRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(InvoicesUiState())
    val uiState: StateFlow<InvoicesUiState> = _uiState.asStateFlow()

    init {
        loadBikeSummary()
        loadInvoices()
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
                Log.w(TAG, "Could not load bike summary for invoices screen", e)
            }
        }
    }

    fun loadInvoices() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            _uiState.update {
                it.copy(
                    invoicesState = InvoicesLoadState.Error(
                        "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL i SUPABASE_ANON_KEY w local.properties."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(invoicesState = InvoicesLoadState.Loading) }
            try {
                val invoices = repository.getInvoices(bikeId)
                _uiState.update { it.copy(invoicesState = InvoicesLoadState.Success(invoices)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load invoices", e)
                _uiState.update {
                    it.copy(
                        invoicesState = InvoicesLoadState.Error(
                            "Nie udało się pobrać listy faktur. Sprawdź połączenie z internetem i spróbuj ponownie."
                        )
                    )
                }
            }
        }
    }

    fun openInvoice(invoice: Invoice) {
        if (_uiState.value.openingInvoiceId != null || _uiState.value.deletingInvoiceId != null) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(openingInvoiceId = invoice.id) }
            try {
                val signedUrl = repository.createSignedInvoiceUrl(invoice.pdfPath)
                _uiState.update {
                    it.copy(
                        openingInvoiceId = null,
                        pendingOpenUrl = signedUrl
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create signed URL for invoice ${invoice.id}", e)
                _uiState.update {
                    it.copy(
                        openingInvoiceId = null,
                        snackbarMessage = "Nie udało się otworzyć faktury. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            }
        }
    }

    fun deleteInvoice(invoice: Invoice) {
        if (_uiState.value.deletingInvoiceId != null || _uiState.value.openingInvoiceId != null) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(deletingInvoiceId = invoice.id) }
            try {
                repository.deleteInvoice(invoice)
                _uiState.update { state ->
                    val updatedState = when (val current = state.invoicesState) {
                        is InvoicesLoadState.Success ->
                            InvoicesLoadState.Success(current.invoices.filterNot { it.id == invoice.id })
                        else -> current
                    }
                    state.copy(
                        invoicesState = updatedState,
                        deletingInvoiceId = null,
                        snackbarMessage = "Usunięto fakturę."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete invoice ${invoice.id}", e)
                _uiState.update {
                    it.copy(
                        deletingInvoiceId = null,
                        snackbarMessage = "Nie udało się usunąć faktury. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            }
        }
    }

    fun onOpenUrlHandled() {
        _uiState.update { it.copy(pendingOpenUrl = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun onSnackbarShown() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        private const val TAG = "InvoicesViewModel"

        fun factory(bikeId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return InvoicesViewModel(bikeId = bikeId) as T
                }
            }
    }
}
