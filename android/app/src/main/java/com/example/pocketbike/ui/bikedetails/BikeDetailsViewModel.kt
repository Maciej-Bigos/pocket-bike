package com.example.pocketbike.ui.bikedetails

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pocketbike.BuildConfig
import com.example.pocketbike.data.BikePdfExportResult
import com.example.pocketbike.data.BikePdfExporter
import com.example.pocketbike.data.BikeWithPhoto
import com.example.pocketbike.data.GarageRepository
import com.example.pocketbike.data.PdfExportException
import com.example.pocketbike.data.Repair
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface BikeLoadState {
    data object Loading : BikeLoadState
    data object NotFound : BikeLoadState
    data class Error(val message: String) : BikeLoadState
    data class Success(val bikeWithPhoto: BikeWithPhoto) : BikeLoadState
}

sealed interface RepairsLoadState {
    data object Loading : RepairsLoadState
    data class Error(val message: String) : RepairsLoadState
    data class Success(val repairs: List<Repair>) : RepairsLoadState
}

data class BikeDetailsUiState(
    val bikeState: BikeLoadState = BikeLoadState.Loading,
    val repairsState: RepairsLoadState = RepairsLoadState.Loading,
    val isDeletingBike: Boolean = false,
    val isExportingPdf: Boolean = false,
    val deletingRepairId: String? = null,
    val isBikeDeleted: Boolean = false,
    val pendingPdfExport: BikePdfExportResult? = null,
    val snackbarMessage: String? = null
)

class BikeDetailsViewModel(
    private val bikeId: String,
    private val repository: GarageRepository = GarageRepository(),
    private val pdfExporter: BikePdfExporter = BikePdfExporter(repository)
) : ViewModel() {

    private val _uiState = MutableStateFlow(BikeDetailsUiState())
    val uiState: StateFlow<BikeDetailsUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll() {
        loadBike()
        loadRepairs()
    }

    fun loadBike() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            _uiState.update {
                it.copy(
                    bikeState = BikeLoadState.Error(
                        "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL i SUPABASE_ANON_KEY w local.properties."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(bikeState = BikeLoadState.Loading) }
            try {
                val result = repository.getBikeWithPhoto(bikeId)
                _uiState.update {
                    it.copy(
                        bikeState = if (result != null) {
                            BikeLoadState.Success(result)
                        } else {
                            BikeLoadState.NotFound
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load bike details", e)
                _uiState.update {
                    it.copy(
                        bikeState = BikeLoadState.Error(
                            "Nie udało się pobrać danych roweru. Sprawdź połączenie z internetem i spróbuj ponownie."
                        )
                    )
                }
            }
        }
    }

    fun loadRepairs() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            _uiState.update {
                it.copy(
                    repairsState = RepairsLoadState.Error(
                        "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL i SUPABASE_ANON_KEY w local.properties."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(repairsState = RepairsLoadState.Loading) }
            try {
                val repairs = repository.getRepairs(bikeId)
                _uiState.update { it.copy(repairsState = RepairsLoadState.Success(repairs)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load repairs", e)
                _uiState.update {
                    it.copy(
                        repairsState = RepairsLoadState.Error(
                            "Nie udało się pobrać listy napraw. Sprawdź połączenie z internetem i spróbuj ponownie."
                        )
                    )
                }
            }
        }
    }

    fun deleteRepair(repair: Repair) {
        if (_uiState.value.deletingRepairId != null ||
            _uiState.value.isDeletingBike ||
            _uiState.value.isExportingPdf
        ) return

        viewModelScope.launch {
            _uiState.update { it.copy(deletingRepairId = repair.id) }
            try {
                repository.deleteRepair(repair.id)
                _uiState.update { state ->
                    val updatedRepairsState = when (val current = state.repairsState) {
                        is RepairsLoadState.Success ->
                            RepairsLoadState.Success(current.repairs.filterNot { it.id == repair.id })
                        else -> current
                    }
                    state.copy(
                        repairsState = updatedRepairsState,
                        deletingRepairId = null,
                        snackbarMessage = "Usunięto naprawę."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete repair ${repair.id}", e)
                _uiState.update {
                    it.copy(
                        deletingRepairId = null,
                        snackbarMessage = "Nie udało się usunąć naprawy. Spróbuj ponownie."
                    )
                }
            }
        }
    }

    fun deleteBike() {
        val currentBike = (_uiState.value.bikeState as? BikeLoadState.Success)?.bikeWithPhoto?.bike
            ?: return
        if (_uiState.value.isDeletingBike || _uiState.value.isExportingPdf) return

        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingBike = true) }
            try {
                repository.deleteBike(currentBike)
                _uiState.update {
                    it.copy(
                        isDeletingBike = false,
                        isBikeDeleted = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete bike ${currentBike.id}", e)
                _uiState.update {
                    it.copy(
                        isDeletingBike = false,
                        snackbarMessage = "Nie udało się usunąć roweru. Sprawdź połączenie i spróbuj ponownie."
                    )
                }
            }
        }
    }

    fun exportServiceBookPdf(context: Context) {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            _uiState.update {
                it.copy(
                    snackbarMessage = "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL i SUPABASE_ANON_KEY w local.properties."
                )
            }
            return
        }

        val currentBike = (_uiState.value.bikeState as? BikeLoadState.Success)?.bikeWithPhoto?.bike
            ?: return
        if (_uiState.value.isExportingPdf || _uiState.value.isDeletingBike) return

        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingPdf = true) }
            try {
                val result = pdfExporter.export(
                    context = appContext,
                    bike = currentBike
                )
                _uiState.update {
                    it.copy(
                        isExportingPdf = false,
                        pendingPdfExport = result
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: PdfExportException) {
                Log.e(TAG, "Failed to export service book PDF for bike ${currentBike.id}", e)
                _uiState.update {
                    it.copy(
                        isExportingPdf = false,
                        snackbarMessage = e.message
                            ?: "Nie udało się wygenerować książki serwisowej PDF."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting PDF for bike ${currentBike.id}", e)
                _uiState.update {
                    it.copy(
                        isExportingPdf = false,
                        snackbarMessage = "Nie udało się wygenerować książki serwisowej PDF. Sprawdź połączenie i spróbuj ponownie."
                    )
                }
            }
        }
    }

    fun dismissPendingPdfExport() {
        _uiState.update { it.copy(pendingPdfExport = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun onSnackbarShown() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        private const val TAG = "BikeDetailsViewModel"

        fun factory(bikeId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BikeDetailsViewModel(bikeId = bikeId) as T
                }
            }
    }
}
