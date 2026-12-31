package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.local.DocumentDao
import com.example.data.local.DocumentEntity
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.model.StorageStats
import com.example.services.PdfProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class DocumentRepository(
    private val context: Context,
    private val documentDao: DocumentDao,
    private val folderDao: FolderDao,
    val pdfProcessor: PdfProcessor
) {
    val pdfDir: File = File(context.filesDir, "pdfs").apply { mkdirs() }
    val thumbDir: File = File(context.filesDir, "thumbs").apply { mkdirs() }
    val scanTempDir: File = File(context.cacheDir, "scans").apply { mkdirs() }
    val exportDir: File = File(context.filesDir, "exports").apply { mkdirs() }

    val allDocuments: Flow<List<DocumentEntity>> = documentDao.observeAllDocuments()
    val recentDocuments: Flow<List<DocumentEntity>> = documentDao.observeRecentDocuments()
    val favoriteDocuments: Flow<List<DocumentEntity>> = documentDao.observeFavoriteDocuments()
    val allFolders: Flow<List<FolderEntity>> = folderDao.observeFolders()

    suspend fun ensureDefaultFolders() {
        listOf(
            FolderEntity("General", 0xFF7C3AED),
            FolderEntity("Work", 0xFF38BDF8),
            FolderEntity("Receipts", 0xFFF472B6),
            FolderEntity("Study", 0xFF34D399)
        ).forEach { folderDao.insertFolder(it) }
    }

    suspend fun createFolder(name: String, accentHex: Long = 0xFF8B5CF6) {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            folderDao.insertFolder(FolderEntity(clean, accentHex))
        }
    }

    suspend fun deleteFolder(name: String) {
        if (name != "General") {
            documentDao.resetFolderToGeneral(name)
            folderDao.deleteFolder(name)
        }
    }

    suspend fun getDocumentById(id: Long): DocumentEntity? = documentDao.getDocumentById(id)

    suspend fun registerPdfFile(
        file: File,
        title: String,
        folderName: String = "General",
        sourceType: String = "SCAN",
        isProtectedOverride: Boolean? = null,
        knownPageCount: Int? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val inspection = if (knownPageCount == null || isProtectedOverride == null) {
            pdfProcessor.inspectPdf(file)
        } else null

        val isProtected = isProtectedOverride ?: (inspection?.isPasswordProtected == true)
        val pages = knownPageCount ?: (inspection?.pageCount ?: 1).coerceAtLeast(1)

        val thumbPath = if (!isProtected) {
            generateThumbnail(file, "thumb_${System.currentTimeMillis()}.jpg")
        } else null

        val entity = DocumentEntity(
            title = title.removeSuffix(".pdf").ifBlank { "PDFLY_Doc" },
            filePath = file.absolutePath,
            thumbnailPath = thumbPath,
            folderName = folderName,
            pageCount = pages,
            sizeBytes = file.length(),
            isPasswordProtected = isProtected,
            sourceType = sourceType
        )
        val newId = documentDao.insertDocument(entity)
        entity.copy(id = newId)
    }

    suspend fun importPdfFromUri(
        uri: Uri,
        folderName: String = "General"
    ): Result<DocumentEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri)
                ?.removeSuffix(".pdf")
                ?.ifBlank { "Imported_PDF" }
                ?: "Imported_${System.currentTimeMillis()}"
            val destFile = createUniquePdfFile(displayName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not open selected PDF.")

            val inspection = pdfProcessor.inspectPdf(destFile)
            if (inspection.isCorrupted && !inspection.isPasswordProtected) {
                destFile.delete()
                throw IllegalStateException(inspection.errorMessage ?: "Selected file is corrupted or not a valid PDF.")
            }

            registerPdfFile(
                file = destFile,
                title = displayName,
                folderName = folderName,
                sourceType = "IMPORT",
                isProtectedOverride = inspection.isPasswordProtected,
                knownPageCount = inspection.pageCount.coerceAtLeast(1)
            )
        }
    }

    suspend fun refreshThumbnailAndStats(doc: DocumentEntity) = withContext(Dispatchers.IO) {
        val file = File(doc.filePath)
        if (!file.exists()) return@withContext
        val inspection = pdfProcessor.inspectPdf(file)
        val newThumb = if (!inspection.isPasswordProtected) {
            generateThumbnail(file, "thumb_${doc.id}_${System.currentTimeMillis()}.jpg")
        } else null
        doc.thumbnailPath?.let { File(it).delete() }
        documentDao.updateDocument(
            doc.copy(
                pageCount = inspection.pageCount.coerceAtLeast(1),
                sizeBytes = file.length(),
                isPasswordProtected = inspection.isPasswordProtected,
                thumbnailPath = newThumb,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFavorite(doc: DocumentEntity) {
        documentDao.setFavorite(doc.id, !doc.isFavorite)
    }

    suspend fun renameDocument(doc: DocumentEntity, newName: String) {
        val clean = newName.trim().removeSuffix(".pdf")
        if (clean.isNotEmpty()) {
            documentDao.renameDocument(doc.id, clean)
        }
    }

    suspend fun moveToFolder(doc: DocumentEntity, folderName: String) {
        documentDao.moveToFolder(doc.id, folderName)
    }

    suspend fun deleteDocument(doc: DocumentEntity) = withContext(Dispatchers.IO) {
        File(doc.filePath).delete()
        doc.thumbnailPath?.let { File(it).delete() }
        documentDao.deleteDocumentById(doc.id)
    }

    fun createUniquePdfFile(baseTitle: String): File {
        val sanitized = baseTitle
            .replace(Regex("[^A-Za-z0-9_\\- ]"), "_")
            .trim()
            .ifBlank { "PDFLY_Doc" }
        var candidate = File(pdfDir, "$sanitized.pdf")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(pdfDir, "${sanitized}_$counter.pdf")
            counter++
        }
        return candidate
    }

    fun buildShareIntent(file: File, mimeType: String = "application/pdf", title: String = "Share PDF"): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.let { Intent.createChooser(it, title) }
    }

    suspend fun saveImageFilesToGallery(imageFiles: List<File>): Int = withContext(Dispatchers.IO) {
        var saved = 0
        for (img in imageFiles) {
            val isPng = img.extension.equals("png", ignoreCase = true)
            val mime = if (isPng) "image/png" else "image/jpeg"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, img.name)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PDFLY")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        img.inputStream().use { it.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    saved++
                }
            } else {
                saved++
            }
        }
        saved
    }

    suspend fun computeStorageStats(docCount: Int): StorageStats = withContext(Dispatchers.IO) {
        val vaultSize = dirSize(pdfDir) + dirSize(thumbDir) + dirSize(exportDir)
        val cacheSize = dirSize(context.cacheDir)
        val stat = StatFs(context.filesDir.absolutePath)
        StorageStats(
            vaultUsedBytes = vaultSize,
            cacheBytes = cacheSize,
            deviceFreeBytes = stat.availableBytes,
            documentCount = docCount
        )
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val before = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        scanTempDir.mkdirs()
        before
    }

    private suspend fun generateThumbnail(pdfFile: File, thumbName: String): String? {
        val bmp = pdfProcessor.renderPdfPageBitmap(pdfFile, 0, targetWidthPx = 420) ?: return null
        val dest = File(thumbDir, thumbName)
        FileOutputStream(dest).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        bmp.recycle()
        return dest.absolutePath
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
