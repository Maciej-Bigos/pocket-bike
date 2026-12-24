package com.example.pocketbike.ui.addbike

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pocketbike.BuildConfig
import com.example.pocketbike.data.BikeInsert
import com.example.pocketbike.data.GarageRepository
import com.example.pocketbike.data.ImageCompressor
import com.example.pocketbike.data.InvalidImageException
import com.example.pocketbike.data.PhotoUploadException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Year

data class AddBikeUiState(
    val customName: String = "",
    val brand: String = "",
    val model: String = "",
    val productionYear: String = "",
    val frameSize: String = "",
    val wheelSize: String = "",
    val frameNumber: String = "",
    val selectedPhotoUri: Uri? = null,
    val customNameError: String? = null,
    val brandError: String? = null,
    val modelError: String? = null,
    val productionYearError: String? = null,
    val photoError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
    val isSaved: Boolean = false
)

class AddBikeViewModel(
    private val repository: GarageRepository = GarageRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddBikeUiState())
    val uiState: StateFlow<AddBikeUiState> = _uiState.asStateFlow()

    fun onCustomNameChange(value: String) {
        _uiState.update {
            it.copy(customName = value, customNameError = null, submitError = null)
        }
    }

    fun onBrandChange(value: String) {
        _uiState.update {
            it.copy(brand = value, brandError = null, submitError = null)
        }
    }

    fun onModelChange(value: String) {
        _uiState.update {
            it.copy(model = value, modelError = null, submitError = null)
        }
    }

    fun onProductionYearChange(value: String) {
        // Keep only digits and limit to 4 characters for clean numeric input
        val filtered = value.filter { it.isDigit() }.take(4)
        _uiState.update {
            it.copy(productionYear = filtered, productionYearError = null, submitError = null)
        }
    }

    fun onFrameSizeChange(value: String) {
        _uiState.update {
            it.copy(frameSize = value, submitError = null)
        }
    }

    fun onWheelSizeChange(value: String) {
        _uiState.update {
            it.copy(wheelSize = value, submitError = null)
        }
    }

    fun onFrameNumberChange(value: String) {
        _uiState.update {
            it.copy(frameNumber = value, submitError = null)
        }
    }

    fun onPhotoSelected(uri: Uri?) {
        _uiState.update {
            it.copy(selectedPhotoUri = uri, photoError = null, submitError = null)
        }
    }

    fun onPhotoError(message: String) {
        _uiState.update {
            it.copy(photoError = message)
        }
    }

    fun submit(context: Context) {
        val current = _uiState.value
        if (current.isSubmitting || current.isSaved) return

        val trimmedName = current.customName.trim()
        val trimmedBrand = current.brand.trim()
        val trimmedModel = current.model.trim()
        val trimmedYear = current.productionYear.trim()

        val nameError = if (trimmedName.isBlank()) "Podaj nazwę własną roweru" else null
        val brandError = if (trimmedBrand.isBlank()) "Podaj markę" else null
        val modelError = if (trimmedModel.isBlank()) "Podaj model" else null

        val maxAllowedYear = Year.now().value + 1
        var parsedYear: Int? = null
        val yearError: String? = if (trimmedYear.isNotEmpty()) {
            val yearInt = trimmedYear.toIntOrNull()
            when {
                yearInt == null -> "Wpisz poprawny rok"
                yearInt !in MIN_PRODUCTION_YEAR..maxAllowedYear ->
                    "Rok musi być z zakresu $MIN_PRODUCTION_YEAR–$maxAllowedYear"
                else -> {
                    parsedYear = yearInt
                    null
                }
            }
        } else {
            null
        }

        if (nameError != null || brandError != null || modelError != null || yearError != null) {
            _uiState.update {
                it.copy(
                    customNameError = nameError,
                    brandError = brandError,
                    modelError = modelError,
                    productionYearError = yearError,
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
        val photoUri = current.selectedPhotoUri
        val bikeInsert = BikeInsert(
            customName = trimmedName,
            brand = trimmedBrand,
            model = trimmedModel,
            productionYear = parsedYear,
            frameSize = current.frameSize.trim().ifBlank { null },
            wheelSize = current.wheelSize.trim().ifBlank { null },
            frameNumber = current.frameNumber.trim().ifBlank { null }
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, submitError = null, photoError = null)
            }

            try {
                val compressedPhotoBytes = if (photoUri != null) {
                    ImageCompressor.compressToJpeg(appContext, photoUri)
                } else {
                    null
                }

                repository.addBike(
                    bikeInsert = bikeInsert,
                    compressedPhotoBytes = compressedPhotoBytes
                )

                _uiState.update {
                    it.copy(isSubmitting = false, isSaved = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidImageException) {
                Log.w(TAG, "Invalid image selected", e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        photoError = e.message ?: "Wybrany plik nie jest prawidłowym zdjęciem."
                    )
                }
            } catch (e: PhotoUploadException) {
                Log.e(TAG, "Photo upload failed", e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = "Nie udało się przesłać zdjęcia roweru. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save bike", e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = "Nie udało się zapisać roweru. Sprawdź połączenie z internetem i spróbuj ponownie."
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "AddBikeViewModel"
        const val MIN_PRODUCTION_YEAR = 1900
    }
}
