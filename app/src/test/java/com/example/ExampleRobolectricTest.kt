package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PageMarginOption
import com.example.data.model.PageOrientation
import com.example.data.model.PageSizeOption
import com.example.data.model.QuadCorners
import com.example.data.model.ScanFilter
import com.example.services.ImageEnhancer
import com.example.services.PdfProcessor
import com.example.services.TextOverlaySpec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name is PDFLY`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PDFLY", appName)
    }

    @Test
    fun `image enhancer warp and filters produce valid bitmaps`() {
        val src = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val warped = ImageEnhancer.warpPerspective(src, QuadCorners())
        assertTrue(warped.width >= 100 && warped.height >= 100)

        for (filter in ScanFilter.entries) {
            val out = ImageEnhancer.applyFilter(warped, filter)
            assertEquals(warped.width, out.width)
            assertEquals(warped.height, out.height)
            out.recycle()
        }
        warped.recycle()
        src.recycle()
    }

    @Test
    fun `pdf processor creates merges splits rotates protects unlocks and extracts text`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val processor = PdfProcessor(context)
        val tmpDir = File(context.cacheDir, "unit_pdf_test").apply {
            deleteRecursively()
            mkdirs()
        }

        // Create two sample images
        val img1 = File(tmpDir, "p1.jpg")
        val img2 = File(tmpDir, "p2.jpg")
        val bmp = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.LTGRAY) }
        ImageEnhancer.saveBitmapToFile(bmp, img1, 90)
        ImageEnhancer.saveBitmapToFile(bmp, img2, 90)
        bmp.recycle()

        // 1. Image -> PDF
        val pdfA = File(tmpDir, "doc_a.pdf")
        val countA = processor.createPdfFromImages(
            imagePaths = listOf(img1.absolutePath, img2.absolutePath),
            outputFile = pdfA,
            pageSize = PageSizeOption.A4,
            orientation = PageOrientation.PORTRAIT,
            margin = PageMarginOption.NARROW,
            qualityPercent = 85
        )
        assertEquals(2, countA)
        assertTrue(pdfA.exists() && pdfA.length() > 0)

        // 2. Annotate text -> Extract text
        val annotated = File(tmpDir, "annotated.pdf")
        processor.annotatePdfPage(
            inputFile = pdfA,
            outputFile = annotated,
            pageIndex = 0,
            textOverlays = listOf(TextOverlaySpec("PDFLY Verified", 0.1f, 0.2f)),
            signatureBitmap = null,
            signatureCenterNorm = null,
            highlights = emptyList(),
            strokes = emptyList()
        )
        val extracted = processor.extractTextFromPdf(annotated)
        assertTrue("Expected extracted text to contain PDFLY Verified, got: $extracted", extracted.contains("PDFLY Verified"))

        // 3. Merge PDFs
        val merged = File(tmpDir, "merged.pdf")
        val mergedCount = processor.mergePdfs(listOf(pdfA, annotated), merged)
        assertEquals(4, mergedCount)

        // 4. Split PDF
        val part1 = File(tmpDir, "part1.pdf")
        val part2 = File(tmpDir, "part2.pdf")
        val (c1, c2) = processor.splitPdf(merged, 1, part1, part2)
        assertEquals(1, c1)
        assertEquals(3, c2)

        // 5. Rotate & Reorder
        val rotated = File(tmpDir, "rotated.pdf")
        assertEquals(3, processor.rotatePdfPages(part2, rotated, mapOf(0 to 90)))
        val reordered = File(tmpDir, "reordered.pdf")
        assertEquals(2, processor.rebuildPdfWithPageOrder(rotated, reordered, listOf(2, 0)))

        // 6. Password Protect & Unlock
        val locked = File(tmpDir, "locked.pdf")
        processor.protectPdf(reordered, locked, "secret123")
        val inspectLocked = processor.inspectPdf(locked)
        assertTrue(inspectLocked.isPasswordProtected)

        val unlocked = File(tmpDir, "unlocked.pdf")
        processor.unlockPdf(locked, unlocked, "secret123")
        val inspectUnlocked = processor.inspectPdf(unlocked)
        assertFalse(inspectUnlocked.isPasswordProtected)
        assertEquals(2, inspectUnlocked.pageCount)

        tmpDir.deleteRecursively()
    }
}
