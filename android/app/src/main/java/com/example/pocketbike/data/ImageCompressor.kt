package com.example.pocketbike.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class InvalidImageException(message: String) : Exception(message)

object ImageCompressor {
    private const val CAMERA_DIR = "camera"
    private const val MAX_DIMENSION_PX = 1280
    private const val INITIAL_JPEG_QUALITY = 82
    private const val MIN_JPEG_QUALITY = 50
    private const val MAX_OUTPUT_BYTES = 800 * 1024 // 800 KB

    fun createCameraPhotoUri(context: Context): Uri {
        val cameraDir = File(context.cacheDir, CAMERA_DIR).apply {
            if (!exists()) mkdirs()
        }
        // Clean up older temporary camera captures before creating a new one
        cameraDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
        val photoFile = File(cameraDir, "bike_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }

    suspend fun compressToJpeg(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        val mimeType = resolver.getType(uri)
        if (mimeType != null && !mimeType.startsWith("image/", ignoreCase = true)) {
            throw InvalidImageException("Wybrany plik nie jest obrazem. Wybierz zdjęcie w formacie JPG lub PNG.")
        }

        // Pass 1: read image dimensions without allocating pixel memory
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        val boundsStream = resolver.openInputStream(uri)
            ?: throw InvalidImageException("Nie udało się otworzyć wybranego zdjęcia.")
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }

        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            throw InvalidImageException("Wybrany plik jest uszkodzony lub nie jest prawidłowym zdjęciem.")
        }

        // Read EXIF orientation so portrait photos from camera/gallery stay upright
        val rotationDegrees = readExifRotationDegrees(context, uri)

        // Pass 2: decode downsampled bitmap
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimension = MAX_DIMENSION_PX
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw InvalidImageException("Nie udało się wczytać wybranego zdjęcia.")

        var currentBitmap = decoded
        try {
            if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(
                    currentBitmap,
                    0,
                    0,
                    currentBitmap.width,
                    currentBitmap.height,
                    matrix,
                    true
                )
                if (rotated != currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = rotated
                }
            }

            val longestSide = max(currentBitmap.width, currentBitmap.height)
            if (longestSide > MAX_DIMENSION_PX) {
                val scale = MAX_DIMENSION_PX.toFloat() / longestSide.toFloat()
                val targetWidth = (currentBitmap.width * scale).roundToInt().coerceAtLeast(1)
                val targetHeight = (currentBitmap.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(currentBitmap, targetWidth, targetHeight, true)
                if (scaled != currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = scaled
                }
            }

            var quality = INITIAL_JPEG_QUALITY
            val outputStream = ByteArrayOutputStream()
            do {
                outputStream.reset()
                val ok = currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                if (!ok) {
                    throw InvalidImageException("Nie udało się skompresować wybranego zdjęcia.")
                }
                quality -= 10
            } while (outputStream.size() > MAX_OUTPUT_BYTES && quality >= MIN_JPEG_QUALITY)

            outputStream.toByteArray()
        } finally {
            if (!currentBitmap.isRecycled) {
                currentBitmap.recycle()
            }
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (
                    exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        var halfWidth = width / 2
        var halfHeight = height / 2
        while (halfWidth / inSampleSize >= maxDimension || halfHeight / inSampleSize >= maxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
