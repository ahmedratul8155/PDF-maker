package com.example.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Offset
import com.example.data.model.PageMarginOption
import com.example.data.model.PageOrientation
import com.example.data.model.PageSizeOption
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

data class PdfInspectionResult(
    val pageCount: Int,
    val isPasswordProtected: Boolean,
    val isCorrupted: Boolean = false,
    val errorMessage: String? = null
)

data class TextOverlaySpec(
    val text: String,
    val normX: Float,
    val normY: Float,
    val fontSizeSp: Float = 16f,
    val colorInt: Int = Color.rgb(25, 20, 60)
)

data class HighlightRectSpec(
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val colorInt: Int = Color.argb(110, 250, 204, 21)
)

data class FreehandStrokeSpec(
    val pointsNorm: List<Offset>,
    val colorInt: Int = Color.rgb(124, 58, 237),
    val strokeWidthPx: Float = 4f
)

class PdfProcessor(private val context: Context) {

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    suspend fun inspectPdf(file: File, password: String? = null): PdfInspectionResult =
        withContext(Dispatchers.IO) {
            if (!file.exists() || file.length() == 0L) {
                return@withContext PdfInspectionResult(0, false, isCorrupted = true, errorMessage = "File not found or empty")
            }
            try {
                val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
                doc.use {
                    PdfInspectionResult(
                        pageCount = it.numberOfPages,
                        isPasswordProtected = it.isEncrypted
                    )
                }
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (msg.contains("password", ignoreCase = true) || msg.contains("decrypt", ignoreCase = true)) {
                    PdfInspectionResult(0, isPasswordProtected = true, errorMessage = "Password required")
                } else {
                    PdfInspectionResult(0, isPasswordProtected = false, isCorrupted = true, errorMessage = e.localizedMessage ?: "Invalid PDF")
                }
            }
        }

    suspend fun renderPdfPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = 1080,
        password: String? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        var tempUnlocked: File? = null
        try {
            val fileToRender = if (!password.isNullOrEmpty()) {
                val tmp = File(context.cacheDir, "tmp_render_${System.currentTimeMillis()}.pdf")
                PDDocument.load(file, password).use { doc ->
                    doc.isAllSecurityToBeRemoved = true
                    doc.save(tmp)
                }
                tempUnlocked = tmp
                tmp
            } else {
                file
            }

            ParcelFileDescriptor.open(fileToRender, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val w = targetWidthPx.coerceIn(240, 2200)
                        val h = (w * aspect).toInt().coerceIn(240, 3200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            tempUnlocked?.delete()
        }
    }

    suspend fun createPdfFromImages(
        imagePaths: List<String>,
        outputFile: File,
        pageSize: PageSizeOption,
        orientation: PageOrientation,
        margin: PageMarginOption,
        qualityPercent: Int
    ): Int = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        PDDocument().use { document ->
            val rawW = pageSize.widthPt
            val rawH = pageSize.heightPt
            val pageW = if (orientation == PageOrientation.PORTRAIT) rawW else rawH
            val pageH = if (orientation == PageOrientation.PORTRAIT) rawH else rawW
            val rect = PDRectangle(pageW, pageH)
            val m = margin.marginPt
            val quality = (qualityPercent.coerceIn(40, 100) / 100f)

            var count = 0
            for (path in imagePaths) {
                val bmp = BitmapFactory.decodeFile(path) ?: continue
                val page = PDPage(rect)
                document.addPage(page)

                val pdImage = JPEGFactory.createFromImage(document, bmp, quality)
                val availW = (pageW - 2f * m).coerceAtLeast(100f)
                val availH = (pageH - 2f * m).coerceAtLeast(100f)
                val scale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val drawX = m + (availW - drawW) / 2f
                val drawY = m + (availH - drawH) / 2f

                PDPageContentStream(document, page).use { cs ->
                    cs.drawImage(pdImage, drawX, drawY, drawW, drawH)
                }
                bmp.recycle()
                count++
            }
            if (count == 0) throw IllegalStateException("No valid images found to convert.")
            document.save(outputFile)
            count
        }
    }

    suspend fun mergePdfs(inputFiles: List<File>, outputFile: File): Int = withContext(Dispatchers.IO) {
        if (inputFiles.size < 2) throw IllegalArgumentException("Select at least 2 PDFs to merge.")
        outputFile.parentFile?.mkdirs()
        val merger = PDFMergerUtility()
        merger.destinationFileName = outputFile.absolutePath
        inputFiles.forEach { merger.addSource(it) }
        merger.mergeDocuments(null)
        PDDocument.load(outputFile).use { it.numberOfPages }
    }

    suspend fun splitPdf(
        inputFile: File,
        splitAfterOneBasedPage: Int,
        partOneFile: File,
        partTwoFile: File
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        PDDocument.load(inputFile).use { source ->
            val total = source.numberOfPages
            if (total < 2) throw IllegalArgumentException("PDF must have at least 2 pages to split.")
            val splitIndex = splitAfterOneBasedPage.coerceIn(1, total - 1)

            PDDocument().use { doc1 ->
                for (i in 0 until splitIndex) {
                    doc1.importPage(source.getPage(i))
                }
                doc1.save(partOneFile)
            }
            PDDocument().use { doc2 ->
                for (i in splitIndex until total) {
                    doc2.importPage(source.getPage(i))
                }
                doc2.save(partTwoFile)
            }
            Pair(splitIndex, total - splitIndex)
        }
    }

    suspend fun compressPdf(
        inputFile: File,
        outputFile: File,
        qualityPercent: Int
    ): Int = withContext(Dispatchers.IO) {
        val targetWidth = when {
            qualityPercent <= 45 -> 900
            qualityPercent <= 70 -> 1240
            else -> 1600
        }
        val jpegQuality = (qualityPercent.coerceIn(30, 95) / 100f)

        outputFile.parentFile?.mkdirs()
        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                PDDocument().use { outDoc ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                            val w = targetWidth
                            val h = (w * aspect).toInt().coerceAtLeast(200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val pageW = page.width.toFloat()
                            val pageH = page.height.toFloat()
                            val pdPage = PDPage(PDRectangle(pageW, pageH))
                            outDoc.addPage(pdPage)
                            val pdImg = JPEGFactory.createFromImage(outDoc, bmp, jpegQuality)
                            PDPageContentStream(outDoc, pdPage).use { cs ->
                                cs.drawImage(pdImg, 0f, 0f, pageW, pageH)
                            }
                            bmp.recycle()
                        }
                    }
                    outDoc.save(outputFile)
                    outDoc.numberOfPages
                }
            }
        }
    }

    suspend fun rotatePdfPages(
        inputFile: File,
        outputFile: File,
        extraRotationByPage: Map<Int, Int>
    ): Int = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        PDDocument.load(inputFile).use { doc ->
            for (i in 0 until doc.numberOfPages) {
                val delta = extraRotationByPage[i] ?: 0
                if (delta != 0) {
                    val page = doc.getPage(i)
                    val current = page.rotation
                    page.rotation = ((current + delta) % 360 + 360) % 360
                }
            }
            doc.save(outputFile)
            doc.numberOfPages
        }
    }

    suspend fun rebuildPdfWithPageOrder(
        inputFile: File,
        outputFile: File,
        orderedZeroBasedIndices: List<Int>
    ): Int = withContext(Dispatchers.IO) {
        if (orderedZeroBasedIndices.isEmpty()) {
            throw IllegalArgumentException("At least one page must remain.")
        }
        outputFile.parentFile?.mkdirs()
        PDDocument.load(inputFile).use { source ->
            PDDocument().use { target ->
                for (idx in orderedZeroBasedIndices) {
                    if (idx in 0 until source.numberOfPages) {
                        target.importPage(source.getPage(idx))
                    }
                }
                if (target.numberOfPages == 0) {
                    throw IllegalStateException("No valid pages selected.")
                }
                target.save(outputFile)
                target.numberOfPages
            }
        }
    }

    suspend fun annotatePdfPage(
        inputFile: File,
        outputFile: File,
        pageIndex: Int,
        textOverlays: List<TextOverlaySpec>,
        signatureBitmap: Bitmap?,
        signatureCenterNorm: Offset?,
        highlights: List<HighlightRectSpec>,
        strokes: List<FreehandStrokeSpec>
    ): Int = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        PDDocument.load(inputFile).use { doc ->
            if (pageIndex !in 0 until doc.numberOfPages) {
                throw IllegalArgumentException("Invalid page index")
            }
            val page = doc.getPage(pageIndex)
            val mediaBox = page.mediaBox
            val pageW = mediaBox.width
            val pageH = mediaBox.height

            // Draw ink/highlight/text via transparent overlay bitmap for unicode & alpha fidelity + direct PDF text
            if (highlights.isNotEmpty() || strokes.isNotEmpty()) {
                val overlayW = 1200
                val overlayH = (overlayW * (pageH / pageW)).toInt().coerceAtLeast(200)
                val overlayBmp = Bitmap.createBitmap(overlayW, overlayH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(overlayBmp)

                for (hl in highlights) {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = hl.colorInt
                        style = Paint.Style.FILL
                    }
                    canvas.drawRect(
                        hl.leftNorm * overlayW,
                        hl.topNorm * overlayH,
                        hl.rightNorm * overlayW,
                        hl.bottomNorm * overlayH,
                        p
                    )
                }
                for (st in strokes) {
                    if (st.pointsNorm.size >= 2) {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = st.colorInt
                            style = Paint.Style.STROKE
                            strokeWidth = st.strokeWidthPx * (overlayW / 360f)
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }
                        val path = Path()
                        st.pointsNorm.forEachIndexed { idx, pt ->
                            val px = pt.x * overlayW
                            val py = pt.y * overlayH
                            if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        canvas.drawPath(path, p)
                    }
                }
                val pdOverlay = LosslessFactory.createFromImage(doc, overlayBmp)
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.drawImage(pdOverlay, mediaBox.lowerLeftX, mediaBox.lowerLeftY, pageW, pageH)
                }
                overlayBmp.recycle()
            }

            if (signatureBitmap != null && signatureCenterNorm != null) {
                val pdSig = LosslessFactory.createFromImage(doc, signatureBitmap)
                val sigW = pageW * 0.34f
                val sigH = sigW * (signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1))
                val x = mediaBox.lowerLeftX + signatureCenterNorm.x * pageW - sigW / 2f
                val y = mediaBox.lowerLeftY + (1f - signatureCenterNorm.y) * pageH - sigH / 2f
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.drawImage(pdSig, x, y, sigW, sigH)
                }
            }

            if (textOverlays.isNotEmpty()) {
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    for (txt in textOverlays) {
                        val safeText = txt.text.replace(Regex("[^\\x20-\\x7E]"), " ")
                        if (safeText.isBlank()) continue
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA_BOLD, txt.fontSizeSp)
                        cs.setNonStrokingColor(
                            Color.red(txt.colorInt),
                            Color.green(txt.colorInt),
                            Color.blue(txt.colorInt)
                        )
                        val pdfX = mediaBox.lowerLeftX + txt.normX * pageW
                        val pdfY = mediaBox.lowerLeftY + (1f - txt.normY) * pageH
                        cs.newLineAtOffset(pdfX, pdfY)
                        cs.showText(safeText)
                        cs.endText()
                    }
                }
            }

            doc.save(outputFile)
            doc.numberOfPages
        }
    }

    suspend fun protectPdf(
        inputFile: File,
        outputFile: File,
        password: String
    ): Int = withContext(Dispatchers.IO) {
        if (password.isBlank()) throw IllegalArgumentException("Password cannot be empty.")
        outputFile.parentFile?.mkdirs()
        PDDocument.load(inputFile).use { doc ->
            val ap = AccessPermission()
            val policy = StandardProtectionPolicy(password, password, ap).apply {
                encryptionKeyLength = 128
            }
            doc.protect(policy)
            doc.save(outputFile)
            doc.numberOfPages
        }
    }

    suspend fun unlockPdf(
        inputFile: File,
        outputFile: File,
        password: String
    ): Int = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        PDDocument.load(inputFile, password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(outputFile)
            doc.numberOfPages
        }
    }

    suspend fun pdfToImages(
        inputFile: File,
        outputDir: File,
        prefix: String,
        asPng: Boolean = true
    ): List<File> = withContext(Dispatchers.IO) {
        outputDir.mkdirs()
        val outputs = mutableListOf<File>()
        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scaleW = 1440
                        val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val scaleH = (scaleW * aspect).toInt().coerceAtLeast(200)
                        val bmp = Bitmap.createBitmap(scaleW, scaleH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val ext = if (asPng) "png" else "jpg"
                        val outFile = File(outputDir, "${prefix}_page_${i + 1}.$ext")
                        FileOutputStream(outFile).use { out ->
                            val format = if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                            bmp.compress(format, 92, out)
                        }
                        bmp.recycle()
                        outputs.add(outFile)
                    }
                }
            }
        }
        outputs
    }

    suspend fun extractTextFromPdf(inputFile: File, password: String? = null): String =
        withContext(Dispatchers.IO) {
            val doc = if (password.isNullOrEmpty()) PDDocument.load(inputFile) else PDDocument.load(inputFile, password)
            doc.use {
                val stripper = PDFTextStripper()
                stripper.getText(it).trim()
            }
        }
}
