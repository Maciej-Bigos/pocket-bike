package com.example.pocketbike.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream

data class SelectedPdfFile(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long?
)

class InvalidPdfFileException(message: String) : Exception(message)

object PdfFileHelper {
    private const val MAX_PDF_SIZE_BYTES = 20L * 1024L * 1024L // 20 MB
    private val PDF_MAGIC_HEADER = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D) // "%PDF-"

    /**
     * Validates MIME type, filename extension, size and PDF header for a URI returned by OpenDocument.
     */
    fun inspectAndValidatePdf(context: Context, uri: Uri): SelectedPdfFile {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.lowercase()

        var displayName: String? = null
        var sizeBytes: Long? = null

        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }

        val resolvedName = displayName?.takeIf { it.isNotBlank() } ?: "faktura.pdf"
        val hasPdfExtension = resolvedName.lowercase().endsWith(".pdf")
        val hasValidMime = mimeType == "application/pdf" ||
            ((mimeType == null || mimeType == "application/octet-stream") && hasPdfExtension)

        if (!hasValidMime) {
            throw InvalidPdfFileException("Wybrany plik nie jest dokumentem PDF.")
        }

        if (sizeBytes != null && sizeBytes!! <= 0L) {
            throw InvalidPdfFileException("Wybrany plik PDF jest pusty.")
        }

        if (sizeBytes != null && sizeBytes!! > MAX_PDF_SIZE_BYTES) {
            throw InvalidPdfFileException("Plik PDF jest za duży (maksymalnie 20 MB).")
        }

        val header = ByteArray(PDF_MAGIC_HEADER.size)
        val bytesRead = resolver.openInputStream(uri)?.use { input ->
            input.read(header)
        } ?: throw InvalidPdfFileException("Nie udało się odczytać wybranego pliku.")

        if (bytesRead < PDF_MAGIC_HEADER.size || !header.contentEquals(PDF_MAGIC_HEADER)) {
            throw InvalidPdfFileException("Wybrany plik nie jest poprawnym dokumentem PDF.")
        }

        return SelectedPdfFile(
            uri = uri,
            displayName = resolvedName,
            sizeBytes = sizeBytes
        )
    }

    /**
     * Reads the full PDF bytes for upload, enforcing the size limit and PDF header.
     */
    fun readPdfBytes(context: Context, uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L

        resolver.openInputStream(uri)?.use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_PDF_SIZE_BYTES) {
                    throw InvalidPdfFileException("Plik PDF jest za duży (maksymalnie 20 MB).")
                }
                output.write(buffer, 0, count)
            }
        } ?: throw InvalidPdfFileException("Nie udało się odczytać wybranego pliku PDF.")

        val bytes = output.toByteArray()
        if (bytes.size < PDF_MAGIC_HEADER.size ||
            !bytes.copyOfRange(0, PDF_MAGIC_HEADER.size).contentEquals(PDF_MAGIC_HEADER)
        ) {
            throw InvalidPdfFileException("Wybrany plik nie jest poprawnym dokumentem PDF.")
        }
        return bytes
    }

    fun formatFileSize(sizeBytes: Long?): String? {
        if (sizeBytes == null || sizeBytes <= 0L) return null
        return when {
            sizeBytes < 1024L -> "$sizeBytes B"
            sizeBytes < 1024L * 1024L -> "${sizeBytes / 1024L} KB"
            else -> String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0))
        }
    }
}
