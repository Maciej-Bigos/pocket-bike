package com.example.pocketbike.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.pocketbike.ui.common.DateFormatting
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt

class PdfExportException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class SkippedInvoice(
    val invoice: Invoice,
    val reason: String
)

data class BikePdfExportResult(
    val file: File,
    val fileUri: Uri,
    val includedInvoicesCount: Int,
    val totalInvoicesCount: Int,
    val skippedInvoices: List<SkippedInvoice>
)

private data class ValidatedInvoicePdf(
    val invoice: Invoice,
    val file: File,
    val pageCount: Int
)

private sealed interface InvoiceAttachmentStatus {
    data class Attached(val pageCount: Int) : InvoiceAttachmentStatus
    data class Skipped(val reason: String) : InvoiceAttachmentStatus
}

class BikePdfExporter(
    private val repository: GarageRepository = GarageRepository()
) {
    suspend fun export(
        context: Context,
        bike: Bike
    ): BikePdfExportResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensurePdfBoxInitialized(appContext)

        val repairs = try {
            repository.getRepairs(bike.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PdfExportException(
                "Nie udało się pobrać historii napraw do eksportu PDF. Sprawdź połączenie z internetem.",
                e
            )
        }

        val sortedInvoices = try {
            repository.getInvoices(bike.id)
                .sortedWith(
                    compareBy<Invoice> { it.issueDate }
                        .thenBy { it.createdAt.orEmpty() }
                        .thenBy { it.invoiceNumber }
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PdfExportException(
                "Nie udało się pobrać listy faktur do eksportu PDF. Sprawdź połączenie z internetem.",
                e
            )
        }

        val photoBitmap = bike.photoPath
            ?.takeIf { it.isNotBlank() }
            ?.let { path -> repository.downloadBikePhoto(path) }
            ?.let { bytes -> decodePhotoBitmap(bytes) }

        val exportsDir = File(appContext.cacheDir, EXPORTS_DIR).apply {
            if (!exists() && !mkdirs()) {
                photoBitmap?.recycle()
                throw PdfExportException("Nie udało się utworzyć katalogu tymczasowego dla eksportu PDF.")
            }
        }

        // Remove previous exports before creating a new file
        exportsDir.listFiles()?.forEach { existing ->
            runCatching { existing.deleteRecursively() }
        }

        val workDir = File(exportsDir, "work_${UUID.randomUUID()}").apply {
            mkdirs()
        }

        try {
            val validInvoices = mutableListOf<ValidatedInvoicePdf>()
            val skippedInvoices = mutableListOf<SkippedInvoice>()
            val invoiceStatuses = linkedMapOf<String, InvoiceAttachmentStatus>()

            sortedInvoices.forEachIndexed { index, invoice ->
                val statusKey = invoiceKey(invoice, index)
                val pdfBytes = try {
                    repository.downloadInvoicePdf(invoice.pdfPath)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val reason = "nie udało się pobrać pliku PDF"
                    skippedInvoices += SkippedInvoice(invoice, reason)
                    invoiceStatuses[statusKey] = InvoiceAttachmentStatus.Skipped(reason)
                    return@forEachIndexed
                }

                if (!hasPdfHeader(pdfBytes)) {
                    val reason = "plik jest uszkodzony lub nie jest dokumentem PDF"
                    skippedInvoices += SkippedInvoice(invoice, reason)
                    invoiceStatuses[statusKey] = InvoiceAttachmentStatus.Skipped(reason)
                    return@forEachIndexed
                }

                val tempInvoiceFile = File(workDir, "invoice_$index.pdf")
                tempInvoiceFile.writeBytes(pdfBytes)

                val validationResult = validateInvoicePdf(tempInvoiceFile)
                when (validationResult) {
                    is PdfValidationResult.Valid -> {
                        validInvoices += ValidatedInvoicePdf(
                            invoice = invoice,
                            file = tempInvoiceFile,
                            pageCount = validationResult.pageCount
                        )
                        invoiceStatuses[statusKey] =
                            InvoiceAttachmentStatus.Attached(validationResult.pageCount)
                    }

                    is PdfValidationResult.Invalid -> {
                        skippedInvoices += SkippedInvoice(invoice, validationResult.reason)
                        invoiceStatuses[statusKey] =
                            InvoiceAttachmentStatus.Skipped(validationResult.reason)
                        runCatching { tempInvoiceFile.delete() }
                    }
                }
            }

            val summaryFile = File(workDir, "summary.pdf")
            generateSummaryPdf(
                outputFile = summaryFile,
                bike = bike,
                photoBitmap = photoBitmap,
                repairs = repairs,
                invoices = sortedInvoices,
                invoiceStatuses = invoiceStatuses
            )

            val outputFileName = buildOutputFileName(bike)
            val finalFile = File(exportsDir, outputFileName)

            val includedCount = if (validInvoices.isEmpty()) {
                summaryFile.copyTo(finalFile, overwrite = true)
                0
            } else {
                mergeSummaryAndInvoices(
                    summaryFile = summaryFile,
                    validInvoices = validInvoices,
                    workDir = workDir,
                    finalFile = finalFile,
                    skippedInvoices = skippedInvoices
                )
            }

            val fileUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                finalFile
            )

            BikePdfExportResult(
                file = finalFile,
                fileUri = fileUri,
                includedInvoicesCount = includedCount,
                totalInvoicesCount = sortedInvoices.size,
                skippedInvoices = skippedInvoices.toList()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: PdfExportException) {
            throw e
        } catch (e: Exception) {
            throw PdfExportException("Nie udało się wygenerować pliku PDF książki serwisowej.", e)
        } finally {
            if (photoBitmap != null && !photoBitmap.isRecycled) {
                photoBitmap.recycle()
            }
            runCatching { workDir.deleteRecursively() }
        }
    }

    private fun mergeSummaryAndInvoices(
        summaryFile: File,
        validInvoices: List<ValidatedInvoicePdf>,
        workDir: File,
        finalFile: File,
        skippedInvoices: MutableList<SkippedInvoice>
    ): Int {
        // Fast path: merge all validated invoice PDFs in one pass
        val batchMergeSucceeded = runCatching {
            val merger = PDFMergerUtility().apply {
                destinationFileName = finalFile.absolutePath
                addSource(summaryFile)
                validInvoices.forEach { addSource(it.file) }
            }
            merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
        }.isSuccess

        if (batchMergeSucceeded && finalFile.exists() && finalFile.length() > 0L) {
            return validInvoices.size
        }

        // Resilient fallback: merge invoice-by-invoice so a single problematic PDF never aborts export
        runCatching { finalFile.delete() }
        var currentMerged = File(workDir, "merged_0.pdf")
        summaryFile.copyTo(currentMerged, overwrite = true)
        var included = 0

        validInvoices.forEachIndexed { index, validated ->
            val candidateOutput = File(workDir, "merged_${index + 1}.pdf")
            val mergedOne = runCatching {
                val merger = PDFMergerUtility().apply {
                    destinationFileName = candidateOutput.absolutePath
                    addSource(currentMerged)
                    addSource(validated.file)
                }
                merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
            }.isSuccess

            if (mergedOne && candidateOutput.exists() && candidateOutput.length() > 0L) {
                runCatching { currentMerged.delete() }
                currentMerged = candidateOutput
                included++
            } else {
                runCatching { candidateOutput.delete() }
                skippedInvoices += SkippedInvoice(
                    invoice = validated.invoice,
                    reason = "nie udało się scalić pliku PDF"
                )
            }
        }

        currentMerged.copyTo(finalFile, overwrite = true)
        return included
    }

    private sealed interface PdfValidationResult {
        data class Valid(val pageCount: Int) : PdfValidationResult
        data class Invalid(val reason: String) : PdfValidationResult
    }

    private fun validateInvoicePdf(file: File): PdfValidationResult {
        return try {
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                if (doc.isEncrypted) {
                    PdfValidationResult.Invalid("plik PDF jest zaszyfrowany")
                } else if (doc.numberOfPages <= 0) {
                    PdfValidationResult.Invalid("plik PDF nie zawiera stron")
                } else {
                    PdfValidationResult.Valid(doc.numberOfPages)
                }
            }
        } catch (_: InvalidPasswordException) {
            PdfValidationResult.Invalid("plik PDF jest zaszyfrowany hasłem")
        } catch (_: Exception) {
            PdfValidationResult.Invalid("plik PDF jest uszkodzony lub nieczytelny")
        }
    }

    private fun generateSummaryPdf(
        outputFile: File,
        bike: Bike,
        photoBitmap: Bitmap?,
        repairs: List<Repair>,
        invoices: List<Invoice>,
        invoiceStatuses: Map<String, InvoiceAttachmentStatus>
    ) {
        val document = PdfDocument()
        try {
            val writer = SummaryPageWriter(document, bike)
            writer.drawDocumentHeader()
            writer.drawBikeSpecsSection(photoBitmap)
            writer.drawRepairsSection(repairs)
            writer.drawInvoicesSection(invoices, invoiceStatuses)
            writer.finish()

            FileOutputStream(outputFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
        }
    }

    private inner class SummaryPageWriter(
        private val document: PdfDocument,
        private val bike: Bike
    ) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var cursorY = MARGIN_TOP

        private val redAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY_RED
            style = Paint.Style.FILL
        }
        private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BG
            style = Paint.Style.FILL
        }
        private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DIVIDER
            strokeWidth = 0.8f
        }
        private val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        private val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        private val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val itemTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        private val emptyStatePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }
        private val statusOkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STATUS_OK
            textSize = 8.8f
            typeface = Typeface.SANS_SERIF
        }
        private val statusWarnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_STATUS_WARN
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
        }

        init {
            startNewPage(isFirstPage = true)
        }

        private fun startNewPage(isFirstPage: Boolean) {
            currentPage?.let { page ->
                drawFooter(page.canvas, pageNumber)
                document.finishPage(page)
            }

            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas

            // White page background
            canvas.drawColor(Color.WHITE)

            // Top accent stripe
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 5f, redAccentPaint)

            if (isFirstPage) {
                cursorY = MARGIN_TOP
            } else {
                // Compact continuation header on subsequent summary pages
                val headerText = "Pocket Bike — Książka serwisowa (${bike.customName.displayOrDash()})"
                canvas.drawText(headerText, MARGIN_X, 28f, footerPaint)
                canvas.drawLine(MARGIN_X, 34f, PAGE_WIDTH - MARGIN_X, 34f, dividerPaint)
                cursorY = 48f
            }
        }

        private fun ensureSpace(requiredHeight: Float) {
            if (cursorY + requiredHeight > MAX_CONTENT_Y) {
                startNewPage(isFirstPage = false)
            }
        }

        fun drawDocumentHeader() {
            val titleLayout = buildLayout("KSIĄŻKA SERWISOWA ROWERU", titlePaint, CONTENT_WIDTH)
            drawLayout(titleLayout, MARGIN_X, cursorY)
            cursorY += titleLayout.height + 4f

            val brandModel = listOf(bike.brand, bike.model)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            val subtitle = listOf(bike.customName.displayOrDash(), brandModel)
                .filter { it.isNotEmpty() }
                .joinToString("  •  ")
            val subtitleLayout = buildLayout(subtitle, subtitlePaint, CONTENT_WIDTH)
            drawLayout(subtitleLayout, MARGIN_X, cursorY)
            cursorY += subtitleLayout.height + 4f

            val generatedDate = DateFormatting.formatIsoToPolishDisplay(
                DateFormatting.formatToIso(LocalDate.now())
            )
            val metaLayout = buildLayout("Wygenerowano: $generatedDate", metaPaint, CONTENT_WIDTH)
            drawLayout(metaLayout, MARGIN_X, cursorY)
            cursorY += metaLayout.height + 10f

            canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
            cursorY += 16f
        }

        fun drawBikeSpecsSection(photoBitmap: Bitmap?) {
            drawSectionHeader("Dane techniczne roweru")

            val specs = listOf(
                "Nazwa własna" to bike.customName.displayOrDash(),
                "Marka" to bike.brand.displayOrDash(),
                "Model" to bike.model.displayOrDash(),
                "Rok produkcji" to (bike.productionYear?.toString() ?: DASH),
                "Rozmiar ramy" to bike.frameSize.displayOrDash(),
                "Rozmiar kół" to bike.wheelSize.displayOrDash(),
                "Numer ramy" to bike.frameNumber.displayOrDash()
            )

            val activePhoto = photoBitmap?.takeIf { !it.isRecycled }
            val hasPhoto = activePhoto != null
            val photoBoxWidth = 176f
            val photoBoxHeight = 148f
            val gap = 16f

            val specsStartX = if (hasPhoto) MARGIN_X + photoBoxWidth + gap else MARGIN_X
            val specsWidth = if (hasPhoto) CONTENT_WIDTH - photoBoxWidth - gap else CONTENT_WIDTH
            val labelColWidth = if (hasPhoto) 94f else 140f
            val valueColWidth = (specsWidth - labelColWidth - 8f).coerceAtLeast(80f)

            val measuredRows = specs.map { (label, value) ->
                val labelLayout = buildLayout(label, labelPaint, labelColWidth)
                val valueLayout = buildLayout(value, valuePaint, valueColWidth)
                val rowHeight = max(labelLayout.height, valueLayout.height) + 8f
                Triple(labelLayout, valueLayout, rowHeight)
            }

            val totalSpecsHeight = measuredRows.sumOf { it.third.toDouble() }.toFloat() + 12f
            val blockHeight = if (hasPhoto) max(photoBoxHeight, totalSpecsHeight) else totalSpecsHeight

            ensureSpace(blockHeight + 16f)

            val blockTop = cursorY

            if (activePhoto != null) {
                val photoRect = RectF(
                    MARGIN_X,
                    blockTop,
                    MARGIN_X + photoBoxWidth,
                    blockTop + photoBoxHeight
                )
                drawCenterCroppedRoundedBitmap(activePhoto, photoRect, 10f)
                canvas.drawRoundRect(photoRect, 10f, 10f, cardBorderPaint)
            }

            val specsCardRect = RectF(
                specsStartX,
                blockTop,
                specsStartX + specsWidth,
                blockTop + totalSpecsHeight
            )
            canvas.drawRoundRect(specsCardRect, 8f, 8f, cardFillPaint)
            canvas.drawRoundRect(specsCardRect, 8f, 8f, cardBorderPaint)

            var rowY = blockTop + 8f
            measuredRows.forEachIndexed { index, (labelLayout, valueLayout, rowHeight) ->
                drawLayout(labelLayout, specsStartX + 10f, rowY)
                drawLayout(valueLayout, specsStartX + labelColWidth + 8f, rowY)
                rowY += rowHeight
                if (index < measuredRows.lastIndex) {
                    canvas.drawLine(
                        specsStartX + 10f,
                        rowY - 4f,
                        specsStartX + specsWidth - 10f,
                        rowY - 4f,
                        dividerPaint
                    )
                }
            }

            cursorY = blockTop + blockHeight + 20f
        }

        fun drawRepairsSection(repairs: List<Repair>) {
            ensureSpace(46f)
            drawSectionHeader("Historia napraw (${repairs.size})")

            if (repairs.isEmpty()) {
                ensureSpace(26f)
                val emptyLayout = buildLayout("Brak zapisanych napraw.", emptyStatePaint, CONTENT_WIDTH)
                drawLayout(emptyLayout, MARGIN_X, cursorY)
                cursorY += emptyLayout.height + 18f
                return
            }

            repairs.forEach { repair ->
                val dateText = DateFormatting.formatIsoToPolishDisplay(repair.repairDate)
                val dateWidth = metaPaint.measureText(dateText)
                val innerWidth = CONTENT_WIDTH - 24f
                val titleMaxWidth = (innerWidth - dateWidth - 12f).coerceAtLeast(120f)

                val titleLayout = buildLayout(repair.serviceName.displayOrDash(), itemTitlePaint, titleMaxWidth)
                val descriptionText = repair.description.displayOrDash()
                val descLayout = buildLayout(descriptionText, bodyPaint, innerWidth)

                val headerHeight = max(titleLayout.height.toFloat(), 14f)
                val cardHeight = 10f + headerHeight + 5f + descLayout.height + 10f

                if (cardHeight <= MAX_CONTENT_Y - MARGIN_TOP) {
                    ensureSpace(cardHeight + 8f)
                    val cardRect = RectF(
                        MARGIN_X,
                        cursorY,
                        MARGIN_X + CONTENT_WIDTH,
                        cursorY + cardHeight
                    )
                    canvas.drawRoundRect(cardRect, 8f, 8f, cardFillPaint)
                    canvas.drawRoundRect(cardRect, 8f, 8f, cardBorderPaint)

                    val contentTop = cursorY + 10f
                    drawLayout(titleLayout, MARGIN_X + 12f, contentTop)
                    canvas.drawText(
                        dateText,
                        MARGIN_X + CONTENT_WIDTH - 12f - dateWidth,
                        contentTop + 10f,
                        metaPaint
                    )
                    drawLayout(descLayout, MARGIN_X + 12f, contentTop + headerHeight + 5f)
                    cursorY += cardHeight + 8f
                } else {
                    // Extremely long repair description: paginate line by line
                    ensureSpace(headerHeight + 24f)
                    drawLayout(titleLayout, MARGIN_X, cursorY)
                    canvas.drawText(
                        dateText,
                        MARGIN_X + CONTENT_WIDTH - dateWidth,
                        cursorY + 10f,
                        metaPaint
                    )
                    cursorY += headerHeight + 6f
                    drawPaginatedLayout(descLayout, MARGIN_X)
                    cursorY += 10f
                    canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
                    cursorY += 10f
                }
            }

            cursorY += 12f
        }

        fun drawInvoicesSection(
            invoices: List<Invoice>,
            invoiceStatuses: Map<String, InvoiceAttachmentStatus>
        ) {
            ensureSpace(46f)
            drawSectionHeader("Spis dołączonych faktur (${invoices.size})")

            if (invoices.isEmpty()) {
                ensureSpace(26f)
                val emptyLayout = buildLayout("Brak zapisanych faktur.", emptyStatePaint, CONTENT_WIDTH)
                drawLayout(emptyLayout, MARGIN_X, cursorY)
                cursorY += emptyLayout.height + 12f
                return
            }

            invoices.forEachIndexed { index, invoice ->
                val innerWidth = CONTENT_WIDTH - 24f
                val heading = "${index + 1}. ${invoice.title.displayOrDash()}"
                val meta = "Nr faktury: ${invoice.invoiceNumber.displayOrDash()}   •   Data wystawienia: ${
                    DateFormatting.formatIsoToPolishDisplay(invoice.issueDate)
                }"
                val status = invoiceStatuses[invoiceKey(invoice, index)]
                val (statusText, statusPaint) = when (status) {
                    is InvoiceAttachmentStatus.Attached -> {
                        val pagesLabel = formatPolishPages(status.pageCount)
                        "Załączono na kolejnych stronach dokumentu ($pagesLabel)" to statusOkPaint
                    }

                    is InvoiceAttachmentStatus.Skipped -> {
                        "Pominięto załącznik PDF (${status.reason})" to statusWarnPaint
                    }

                    null -> "Brak informacji o załączniku" to metaPaint
                }

                val headingLayout = buildLayout(heading, itemTitlePaint, innerWidth)
                val metaLayout = buildLayout(meta, metaPaint, innerWidth)
                val statusLayout = buildLayout(statusText, statusPaint, innerWidth)

                val cardHeight = 9f + headingLayout.height + 3f + metaLayout.height + 3f + statusLayout.height + 9f
                ensureSpace(cardHeight + 8f)

                val cardRect = RectF(
                    MARGIN_X,
                    cursorY,
                    MARGIN_X + CONTENT_WIDTH,
                    cursorY + cardHeight
                )
                canvas.drawRoundRect(cardRect, 8f, 8f, cardFillPaint)
                canvas.drawRoundRect(cardRect, 8f, 8f, cardBorderPaint)

                var y = cursorY + 9f
                drawLayout(headingLayout, MARGIN_X + 12f, y)
                y += headingLayout.height + 3f
                drawLayout(metaLayout, MARGIN_X + 12f, y)
                y += metaLayout.height + 3f
                drawLayout(statusLayout, MARGIN_X + 12f, y)

                cursorY += cardHeight + 8f
            }
        }

        fun finish() {
            currentPage?.let { page ->
                drawFooter(page.canvas, pageNumber)
                document.finishPage(page)
            }
            currentPage = null
        }

        private fun drawSectionHeader(title: String) {
            ensureSpace(28f)
            val barRect = RectF(MARGIN_X, cursorY + 1f, MARGIN_X + 4f, cursorY + 15f)
            canvas.drawRoundRect(barRect, 2f, 2f, redAccentPaint)
            val layout = buildLayout(title, sectionTitlePaint, CONTENT_WIDTH - 12f)
            drawLayout(layout, MARGIN_X + 10f, cursorY)
            cursorY += layout.height + 10f
        }

        private fun drawFooter(pageCanvas: Canvas, number: Int) {
            val lineY = PAGE_HEIGHT - 34f
            pageCanvas.drawLine(MARGIN_X, lineY, PAGE_WIDTH - MARGIN_X, lineY, dividerPaint)
            pageCanvas.drawText("Pocket Bike — Książka serwisowa", MARGIN_X, PAGE_HEIGHT - 20f, footerPaint)
            val pageLabel = "Strona $number"
            val labelWidth = footerPaint.measureText(pageLabel)
            pageCanvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - labelWidth, PAGE_HEIGHT - 20f, footerPaint)
        }

        private fun drawCenterCroppedRoundedBitmap(
            bitmap: Bitmap,
            dstRect: RectF,
            cornerRadius: Float
        ) {
            val srcWidth = bitmap.width.toFloat()
            val srcHeight = bitmap.height.toFloat()
            if (srcWidth <= 0f || srcHeight <= 0f) return

            val dstAspect = dstRect.width() / dstRect.height()
            val srcAspect = srcWidth / srcHeight

            val srcRect = if (srcAspect > dstAspect) {
                val croppedWidth = (srcHeight * dstAspect).roundToInt().coerceIn(1, bitmap.width)
                val left = ((bitmap.width - croppedWidth) / 2).coerceAtLeast(0)
                Rect(left, 0, left + croppedWidth, bitmap.height)
            } else {
                val croppedHeight = (srcWidth / dstAspect).roundToInt().coerceIn(1, bitmap.height)
                val top = ((bitmap.height - croppedHeight) / 2).coerceAtLeast(0)
                Rect(0, top, bitmap.width, top + croppedHeight)
            }

            val clipPath = Path().apply {
                addRoundRect(dstRect, cornerRadius, cornerRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(bitmap, srcRect, dstRect, photoPaint)
            canvas.restore()
        }

        private fun buildLayout(text: String, paint: TextPaint, width: Float): StaticLayout {
            val safeWidth = width.roundToInt().coerceAtLeast(1)
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, safeWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1f)
                .setIncludePad(false)
                .build()
        }

        private fun drawLayout(layout: StaticLayout, x: Float, y: Float) {
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
        }

        private fun drawPaginatedLayout(layout: StaticLayout, x: Float) {
            val text = layout.text
            val paint = layout.paint
            for (lineIndex in 0 until layout.lineCount) {
                val lineHeight = (layout.getLineBottom(lineIndex) - layout.getLineTop(lineIndex)).toFloat()
                ensureSpace(lineHeight + 2f)
                val start = layout.getLineStart(lineIndex)
                val end = layout.getLineEnd(lineIndex)
                val lineText = text.subSequence(start, end).toString().trimEnd('\n')
                val baseline = cursorY + (layout.getLineBaseline(lineIndex) - layout.getLineTop(lineIndex))
                canvas.drawText(lineText, x, baseline, paint)
                cursorY += lineHeight
            }
        }
    }

    private fun decodePhotoBitmap(bytes: ByteArray): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val halfWidth = bounds.outWidth / 2
            val halfHeight = bounds.outHeight / 2
            while (halfWidth / sampleSize >= MAX_PHOTO_DECODE_PX ||
                halfHeight / sampleSize >= MAX_PHOTO_DECODE_PX
            ) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                ?: return null

            val rotation = readExifRotationDegrees(bytes)
            if (rotation == 0f) {
                decoded
            } else {
                val matrix = Matrix().apply { postRotate(rotation) }
                val rotated = Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true
                )
                if (rotated != decoded) {
                    decoded.recycle()
                }
                rotated
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotationDegrees(bytes: ByteArray): Float {
        return try {
            ByteArrayInputStream(bytes).use { stream ->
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
            }
        } catch (_: Exception) {
            0f
        }
    }

    private fun hasPdfHeader(bytes: ByteArray): Boolean {
        if (bytes.size < PDF_MAGIC_HEADER.size) return false
        return bytes.copyOfRange(0, PDF_MAGIC_HEADER.size).contentEquals(PDF_MAGIC_HEADER)
    }

    private fun buildOutputFileName(bike: Bike): String {
        val rawName = bike.customName.ifBlank { "${bike.brand}_${bike.model}" }
        val normalized = Normalizer.normalize(rawName, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('ł', 'l')
            .replace('Ł', 'L')
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "rower" }

        val dateSuffix = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        return "ksiazka_serwisowa_${normalized}_${dateSuffix}.pdf"
    }

    private fun invoiceKey(invoice: Invoice, index: Int): String =
        invoice.id.ifBlank { "${index}_${invoice.invoiceNumber}_${invoice.issueDate}" }

    private fun formatPolishPages(count: Int): String = when {
        count == 1 -> "1 strona"
        count % 10 in 2..4 && count % 100 !in 12..14 -> "$count strony"
        else -> "$count stron"
    }

    private fun String?.displayOrDash(): String =
        this?.trim()?.takeIf { it.isNotEmpty() } ?: DASH

    companion object {
        private const val EXPORTS_DIR = "exports"
        private const val PAGE_WIDTH = 595 // A4 width in PostScript points (72 dpi)
        private const val PAGE_HEIGHT = 842 // A4 height in PostScript points (72 dpi)
        private const val MARGIN_X = 40f
        private const val MARGIN_TOP = 38f
        private const val MAX_CONTENT_Y = PAGE_HEIGHT - 50f
        private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
        private const val MAX_PHOTO_DECODE_PX = 640
        private const val DASH = "—"

        private val PDF_MAGIC_HEADER = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D) // "%PDF-"
        private val pdfBoxInitialized = AtomicBoolean(false)

        private val COLOR_PRIMARY_RED = Color.rgb(214, 40, 40)
        private val COLOR_TEXT_PRIMARY = Color.rgb(22, 22, 24)
        private val COLOR_TEXT_SECONDARY = Color.rgb(66, 66, 72)
        private val COLOR_TEXT_MUTED = Color.rgb(112, 112, 120)
        private val COLOR_CARD_BG = Color.rgb(248, 248, 250)
        private val COLOR_BORDER = Color.rgb(224, 224, 230)
        private val COLOR_DIVIDER = Color.rgb(228, 228, 234)
        private val COLOR_STATUS_OK = Color.rgb(34, 120, 68)
        private val COLOR_STATUS_WARN = Color.rgb(180, 35, 35)

        fun ensurePdfBoxInitialized(context: Context) {
            if (pdfBoxInitialized.compareAndSet(false, true)) {
                PDFBoxResourceLoader.init(context.applicationContext)
            }
        }
    }
}
