package com.example.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.example.data.model.QuadCorners
import com.example.data.model.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class EdgeDetectionResult(
    val corners: QuadCorners,
    val confidence: Float
)

object ImageEnhancer {

    /**
     * Copies a content:// URI once into a temporary file so Photo Picker / virtual streams
     * never fail on multiple openInputStream() calls, then decodes safely with EXIF rotation.
     */
    suspend fun decodeUriToBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2000
    ): Bitmap? = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "import_tmp_${System.nanoTime()}.img")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false
            if (!copied || tempFile.length() == 0L) return@withContext null

            decodeFileToBitmap(tempFile, maxDimension)
        } catch (_: Exception) {
            null
        } finally {
            tempFile.delete()
        }
    }

    fun decodeFileToBitmap(file: File, maxDimension: Int = 2200): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxDimension) {
                        val ratio = maxDimension.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).toInt().coerceAtLeast(1),
                            (h * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                var sampleSize = 1
                val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while (longest / sampleSize > maxDimension) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
                val exifRotation = readExifRotation(file.absolutePath)
                if (exifRotation != 0) {
                    val rotated = rotateBitmap(raw, exifRotation)
                    raw.recycle()
                    rotated
                } else {
                    raw
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotation(path: String): Int {
        return runCatching {
            val exif = ExifInterface(path)
            when (exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    fun detectDocumentQuad(bitmap: Bitmap): EdgeDetectionResult {
        val targetW = 96
        val targetH = 128
        val small = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        small.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        if (small != bitmap) small.recycle()

        val lum = FloatArray(targetW * targetH)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            lum[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        val rowEnergy = FloatArray(targetH)
        val colEnergy = FloatArray(targetW)
        var totalEnergy = 0f

        for (y in 2 until targetH - 2) {
            for (x in 2 until targetW - 2) {
                val idx = y * targetW + x
                val gx = abs(lum[idx + 1] - lum[idx - 1])
                val gy = abs(lum[idx + targetW] - lum[idx - targetW])
                val e = gx + gy
                if (e > 26f) {
                    rowEnergy[y] += e
                    colEnergy[x] += e
                    totalEnergy += e
                }
            }
        }

        if (totalEnergy < 1200f) {
            return EdgeDetectionResult(QuadCorners(), confidence = 0.25f)
        }

        var topY = 8
        var bottomY = targetH - 9
        var leftX = 8
        var rightX = targetW - 9

        val rowThresh = (rowEnergy.maxOrNull() ?: 0f) * 0.28f
        val colThresh = (colEnergy.maxOrNull() ?: 0f) * 0.28f

        for (y in 4 until targetH / 2) {
            if (rowEnergy[y] >= rowThresh) {
                topY = y; break
            }
        }
        for (y in targetH - 5 downTo targetH / 2) {
            if (rowEnergy[y] >= rowThresh) {
                bottomY = y; break
            }
        }
        for (x in 4 until targetW / 2) {
            if (colEnergy[x] >= colThresh) {
                leftX = x; break
            }
        }
        for (x in targetW - 5 downTo targetW / 2) {
            if (colEnergy[x] >= colThresh) {
                rightX = x; break
            }
        }

        val widthFrac = (rightX - leftX).toFloat() / targetW
        val heightFrac = (bottomY - topY).toFloat() / targetH
        val validBox = widthFrac in 0.30f..0.95f && heightFrac in 0.30f..0.95f

        val l = (leftX.toFloat() / targetW).coerceIn(0.05f, 0.35f)
        val r = (rightX.toFloat() / targetW).coerceIn(0.65f, 0.95f)
        val t = (topY.toFloat() / targetH).coerceIn(0.05f, 0.35f)
        val b = (bottomY.toFloat() / targetH).coerceIn(0.65f, 0.95f)

        val confidence = if (validBox) {
            ((totalEnergy / 42000f).coerceIn(0.35f, 0.98f))
        } else 0.35f

        return EdgeDetectionResult(
            corners = QuadCorners(
                topLeft = PointF(l, t),
                topRight = PointF(r, t),
                bottomRight = PointF(r, b),
                bottomLeft = PointF(l, b)
            ),
            confidence = confidence
        )
    }

    fun warpPerspective(source: Bitmap, corners: QuadCorners): Bitmap {
        val w = source.width.toFloat()
        val h = source.height.toFloat()
        val tl = PointF(corners.topLeft.x * w, corners.topLeft.y * h)
        val tr = PointF(corners.topRight.x * w, corners.topRight.y * h)
        val br = PointF(corners.bottomRight.x * w, corners.bottomRight.y * h)
        val bl = PointF(corners.bottomLeft.x * w, corners.bottomLeft.y * h)

        val topWidth = hypot(tr.x - tl.x, tr.y - tl.y)
        val bottomWidth = hypot(br.x - bl.x, br.y - bl.y)
        val leftHeight = hypot(bl.x - tl.x, bl.y - tl.y)
        val rightHeight = hypot(br.x - tr.x, br.y - tr.y)

        val outW = max(200, max(topWidth, bottomWidth).toInt()).coerceAtMost(2400)
        val outH = max(200, max(leftHeight, rightHeight).toInt()).coerceAtMost(3200)

        val srcPts = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
        val dstPts = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())

        val matrix = Matrix()
        matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0) return source.copy(Bitmap.Config.ARGB_8888, false)
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun applyFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val cm = ColorMatrix()
        when (filter) {
            ScanFilter.COLOR_POP -> {
                val contrast = 1.28f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 10f
                cm.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                val sat = ColorMatrix().apply { setSaturation(1.22f) }
                cm.postConcat(sat)
            }
            ScanFilter.GRAYSCALE -> {
                cm.setSaturation(0f)
                val contrast = 1.2f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 8f
                val cMat = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(cMat)
            }
            ScanFilter.BW_DOCUMENT -> {
                cm.setSaturation(0f)
                val contrast = 2.6f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 18f
                val cMat = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(cMat)
            }
            ScanFilter.ORIGINAL -> Unit
        }
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    suspend fun saveBitmapToFile(
        bitmap: Bitmap,
        destFile: File,
        quality: Int = 92
    ): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 100), out)
        }
        destFile
    }

    suspend fun processPageFile(
        rawPath: String,
        destPath: String,
        corners: QuadCorners,
        rotationDegrees: Int,
        filter: ScanFilter
    ): Boolean = withContext(Dispatchers.IO) {
        val raw = decodeFileToBitmap(File(rawPath), 2200) ?: return@withContext false
        val warped = warpPerspective(raw, corners)
        raw.recycle()
        val rotated = rotateBitmap(warped, rotationDegrees)
        warped.recycle()
        val filtered = applyFilter(rotated, filter)
        rotated.recycle()
        saveBitmapToFile(filtered, File(destPath), 92)
        filtered.recycle()
        true
    }
}
