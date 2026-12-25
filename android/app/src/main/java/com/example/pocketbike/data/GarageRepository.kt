package com.example.pocketbike.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

class PhotoUploadException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class BikeWithPhoto(
    val bike: Bike,
    val photoUrl: String? = null
)

class GarageRepository(
    private val client: SupabaseClient = SupabaseModule.client
) {
    /**
     * Ensures there is an active Supabase session by performing a silent
     * anonymous sign-in only when no persisted session exists.
     */
    suspend fun ensureAnonymousSession() {
        val auth = client.auth
        auth.awaitInitialization()
        if (auth.currentSessionOrNull() == null) {
            auth.signInAnonymously()
        }
    }

    suspend fun getBikes(): List<Bike> {
        return client.postgrest
            .from(SupabaseModule.TABLE_BIKES)
            .select {
                order(column = "created_at", order = Order.DESCENDING)
            }
            .decodeList<Bike>()
    }

    suspend fun createSignedPhotoUrl(
        photoPath: String,
        expiresIn: Duration = 1.hours
    ): String? {
        if (photoPath.isBlank()) return null
        return try {
            client.storage
                .from(SupabaseModule.BUCKET_BIKE_PHOTOS)
                .createSignedUrl(path = photoPath, expiresIn = expiresIn)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getBikesWithPhotos(): List<BikeWithPhoto> = coroutineScope {
        ensureAnonymousSession()
        val bikes = getBikes()
        bikes.map { bike ->
            async {
                val signedUrl = bike.photoPath
                    ?.takeIf { it.isNotBlank() }
                    ?.let { createSignedPhotoUrl(it) }
                BikeWithPhoto(bike = bike, photoUrl = signedUrl)
            }
        }.awaitAll()
    }

    suspend fun getBikeWithPhoto(bikeId: String): BikeWithPhoto? {
        ensureAnonymousSession()
        val bike = client.postgrest
            .from(SupabaseModule.TABLE_BIKES)
            .select {
                filter {
                    eq("id", bikeId)
                }
            }
            .decodeSingleOrNull<Bike>() ?: return null

        val signedUrl = bike.photoPath
            ?.takeIf { it.isNotBlank() }
            ?.let { createSignedPhotoUrl(it) }

        return BikeWithPhoto(bike = bike, photoUrl = signedUrl)
    }

    suspend fun getRepairs(bikeId: String): List<Repair> {
        ensureAnonymousSession()
        return client.postgrest
            .from(SupabaseModule.TABLE_REPAIRS)
            .select {
                filter {
                    eq("bike_id", bikeId)
                }
                order(column = "repair_date", order = Order.DESCENDING)
                order(column = "created_at", order = Order.DESCENDING)
            }
            .decodeList<Repair>()
    }

    suspend fun addRepair(repairInsert: RepairInsert) {
        ensureAnonymousSession()
        client.postgrest
            .from(SupabaseModule.TABLE_REPAIRS)
            .insert(repairInsert)
    }

    suspend fun deleteRepair(repairId: String) {
        ensureAnonymousSession()
        client.postgrest
            .from(SupabaseModule.TABLE_REPAIRS)
            .delete {
                filter {
                    eq("id", repairId)
                }
            }
    }

    suspend fun deleteBike(bike: Bike) {
        ensureAnonymousSession()

        val invoicePdfPaths = client.postgrest
            .from(SupabaseModule.TABLE_INVOICES)
            .select {
                filter {
                    eq("bike_id", bike.id)
                }
            }
            .decodeList<Invoice>()
            .map { it.pdfPath }
            .filter { it.isNotBlank() }

        if (invoicePdfPaths.isNotEmpty()) {
            client.storage
                .from(SupabaseModule.BUCKET_INVOICES_PDF)
                .delete(invoicePdfPaths)
        }

        val photoPath = bike.photoPath?.takeIf { it.isNotBlank() }
        if (photoPath != null) {
            client.storage
                .from(SupabaseModule.BUCKET_BIKE_PHOTOS)
                .delete(photoPath)
        }

        client.postgrest
            .from(SupabaseModule.TABLE_BIKES)
            .delete {
                filter {
                    eq("id", bike.id)
                }
            }
    }

    suspend fun uploadBikePhoto(jpegBytes: ByteArray): String {
        ensureAnonymousSession()
        val userId = client.auth.currentUserOrNull()?.id
            ?: throw PhotoUploadException("Brak aktywnej sesji użytkownika. Spróbuj ponownie.")

        val photoPath = "$userId/${UUID.randomUUID()}.jpg"
        try {
            client.storage
                .from(SupabaseModule.BUCKET_BIKE_PHOTOS)
                .upload(path = photoPath, data = jpegBytes) {
                    contentType = ContentType.Image.JPEG
                    upsert = false
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PhotoUploadException("Nie udało się przesłać zdjęcia roweru.", e)
        }
        return photoPath
    }

    suspend fun addBike(
        bikeInsert: BikeInsert,
        compressedPhotoBytes: ByteArray? = null
    ) {
        ensureAnonymousSession()

        val uploadedPhotoPath = if (compressedPhotoBytes != null) {
            uploadBikePhoto(compressedPhotoBytes)
        } else {
            null
        }

        val payload = bikeInsert.copy(photoPath = uploadedPhotoPath)
        try {
            client.postgrest
                .from(SupabaseModule.TABLE_BIKES)
                .insert(payload)
        } catch (e: CancellationException) {
            if (uploadedPhotoPath != null) {
                deleteBikePhotoBestEffort(uploadedPhotoPath)
            }
            throw e
        } catch (e: Exception) {
            if (uploadedPhotoPath != null) {
                deleteBikePhotoBestEffort(uploadedPhotoPath)
            }
            throw e
        }
    }

    private suspend fun deleteBikePhotoBestEffort(photoPath: String) {
        try {
            client.storage
                .from(SupabaseModule.BUCKET_BIKE_PHOTOS)
                .delete(photoPath)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup of orphaned photo
        }
    }
}
