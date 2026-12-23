package com.example.pocketbike.ui.garage

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pocketbike.BuildConfig
import com.example.pocketbike.data.BikeWithPhoto
import com.example.pocketbike.data.GarageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface GarageUiState {
    data object Loading : GarageUiState
    data class Success(val bikes: List<BikeWithPhoto>) : GarageUiState
    data class Error(val message: String) : GarageUiState
}

class GarageViewModel(
    private val repository: GarageRepository = GarageRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<GarageUiState>(GarageUiState.Loading)
    val uiState: StateFlow<GarageUiState> = _uiState.asStateFlow()

    init {
        loadGarage()
    }

    fun loadGarage() {
        viewModelScope.launch {
            _uiState.value = GarageUiState.Loading

            if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
                _uiState.value = GarageUiState.Error(
                    "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL i SUPABASE_ANON_KEY w local.properties."
                )
                return@launch
            }

            try {
                val bikes = repository.getBikesWithPhotos()
                _uiState.value = GarageUiState.Success(bikes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load garage", e)
                _uiState.value = GarageUiState.Error(
                    "Nie udało się połączyć z serwerem. Sprawdź połączenie z internetem i spróbuj ponownie."
                )
            }
        }
    }

    private companion object {
        const val TAG = "GarageViewModel"
    }
}
