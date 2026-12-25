package com.example.pocketbike.ui.addrepair

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pocketbike.BuildConfig
import com.example.pocketbike.data.BikeWithPhoto
import com.example.pocketbike.data.GarageRepository
import com.example.pocketbike.data.RepairInsert
import com.example.pocketbike.ui.common.DateFormatting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class AddRepairUiState(
    val bikeWithPhoto: BikeWithPhoto? = null,
    val isLoadingBike: Boolean = true,
    val serviceName: String = "",
    val selectedDate: LocalDate? = null,
    val description: String = "",
    val serviceNameError: String? = null,
    val dateError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
    val isSaved: Boolean = false
)

class AddRepairViewModel(
    private val bikeId: String,
    private val repository: GarageRepository = GarageRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddRepairUiState())
    val uiState: StateFlow<AddRepairUiState> = _uiState.asStateFlow()

    init {
        loadBikeSummary()
    }

    private fun loadBikeSummary() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            _uiState.update { it.copy(isLoadingBike = false) }
            return
        }

        viewModelScope.launch {
            try {
                val bike = repository.getBikeWithPhoto(bikeId)
                _uiState.update { it.copy(bikeWithPhoto = bike, isLoadingBike = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load bike summary for add repair screen", e)
                _uiState.update { it.copy(isLoadingBike = false) }
            }
        }
    }

    fun onServiceNameChange(value: String) {
        _uiState.update {
            it.copy(serviceName = value, serviceNameError = null, submitError = null)
        }
    }

    fun onDateSelected(date: LocalDate) {
        _uiState.update {
            it.copy(selectedDate = date, dateError = null, submitError = null)
        }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update {
            it.copy(description = value, submitError = null)
        }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSubmitting || current.isSaved) return

        val trimmedServiceName = current.serviceName.trim()
        val selectedDate = current.selectedDate

        val serviceNameError = if (trimmedServiceName.isBlank()) {
            "Podaj nazwę serwisu lub wykonanej czynności"
        } else {
            null
        }
        val dateError = if (selectedDate == null) {
            "Wybierz datę naprawy"
        } else {
            null
        }

        if (serviceNameError != null || dateError != null) {
            _uiState.update {
                it.copy(
                    serviceNameError = serviceNameError,
                    dateError = dateError,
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

        val repairInsert = RepairInsert(
            bikeId = bikeId,
            serviceName = trimmedServiceName,
            repairDate = DateFormatting.formatToIso(selectedDate!!),
            description = current.description.trim().ifBlank { null }
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, submitError = null) }
            try {
                repository.addRepair(repairInsert)
                _uiState.update { it.copy(isSubmitting = false, isSaved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save repair", e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = "Nie udało się zapisać naprawy. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "AddRepairViewModel"

        fun factory(bikeId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AddRepairViewModel(bikeId = bikeId) as T
                }
            }
    }
}
