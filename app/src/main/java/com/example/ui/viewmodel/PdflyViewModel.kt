package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentEntity
import com.example.data.local.FolderEntity
import com.example.data.local.PdflyDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserSettings
import com.example.data.model.AppLanguage
import com.example.data.model.PageSizeOption
import com.example.data.model.PdfExportConfig
import com.example.data.model.QuadCorners
import com.example.data.model.ScanFilter
import com.example.data.model.ScannedPage
import com.example.data.model.SortOrder
import com.example.data.model.StorageStats
import com.example.data.repository.DocumentRepository
import com.example.services.FreehandStrokeSpec
import com.example.services.HighlightRectSpec
import com.example.services.ImageEnhancer
import com.example.services.PdfProcessor
import com.example.services.TextOverlaySpec
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PdflyViewModel(application: Application) : AndroidViewModel(application) {

    private val db = PdflyDatabase.getInstance(application)
    val pdfProcessor = PdfProcessor(application)
    val repository = DocumentRepository(
        context = application,
        documentDao = db.documentDao(),
        folderDao = db.folderDao(),
        pdfProcessor = pdfProcessor
    )
    val settingsDataStore = SettingsDataStore(application)

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val allDocuments: StateFlow<List<DocumentEntity>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentDocuments: StateFlow<List<DocumentEntity>> = repository.recentDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDocuments: StateFlow<List<DocumentEntity>> = repository.favoriteDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderEntity>> = repository.allFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder: StateFlow<String?> = _selectedFolder.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    val filteredDocuments: StateFlow<List<DocumentEntity>> = combine(
        allDocuments,
        _searchQuery,
        _selectedFolder,
        _sortOrder
    ) { docs, query, folder, sort ->
        val filtered = docs.filter { doc ->
            val matchesQuery = query.isBlank() || doc.title.contains(query, ignoreCase = true)
            val matchesFolder = folder == null || doc.folderName == folder
            matchesQuery && matchesFolder
        }
        when (sort) {
            SortOrder.DATE_DESC -> filtered.sortedByDescending { it.updatedAt }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _processingMessage = MutableStateFlow<String?>(null)
    val processingMessage: StateFlow<String?> = _processingMessage.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _scanDraftPages = MutableStateFlow<List<ScannedPage>>(emptyList())
    val scanDraftPages: StateFlow<List<ScannedPage>> = _scanDraftPages.asStateFlow()

    private val _lastExportedDocument = MutableStateFlow<DocumentEntity?>(null)
    val lastExportedDocument: StateFlow<DocumentEntity?> = _lastExportedDocument.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultFolders()
        }
        viewModelScope.launch {
            allDocuments.collect { docs ->
                _storageStats.value = repository.computeStorageStats(docs.size)
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearLastExportedDocument() {
        _lastExportedDocument.value = null
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setSelectedFolder(folder: String?) {
        _selectedFolder.value = folder
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    // --- Scanning & Gallery Import ---

    fun addCapturedScanFile(
        capturedFile: File,
        autoCorners: QuadCorners?,
        filter: ScanFilter = ScanFilter.COLOR_POP
    ) {
        viewModelScope.launch {
            _processingMessage.value = "Enhancing scanned page..."
            try {
                val id = UUID.randomUUID().toString()
                val rawFile = File(repository.scanTempDir, "raw_$id.jpg")
                val procFile = File(repository.scanTempDir, "proc_$id.jpg")
                var finalCorners = autoCorners ?: QuadCorners()
                withContext(Dispatchers.IO) {
                    val decoded = ImageEnhancer.decodeFileToBitmap(capturedFile, 2200)
                        ?: throw IllegalStateException("Could not decode captured photo.")
                    capturedFile.delete()
                    if (autoCorners == null) {
                        finalCorners = ImageEnhancer.detectDocumentQuad(decoded).corners
                    }
                    ImageEnhancer.saveBitmapToFile(decoded, rawFile, 95)
                    decoded.recycle()
                    ImageEnhancer.processPageFile(
                        rawPath = rawFile.absolutePath,
                        destPath = procFile.absolutePath,
                        corners = finalCorners,
                        rotationDegrees = 0,
                        filter = filter
                    )
                }
                val page = ScannedPage(
                    id = id,
                    rawImagePath = rawFile.absolutePath,
                    processedImagePath = procFile.absolutePath,
                    rotationDegrees = 0,
                    filter = filter,
                    corners = finalCorners
                )
                _scanDraftPages.value = _scanDraftPages.value + page
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to process captured scan."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun importImagesToDraft(
        uris: List<Uri>,
        clearExisting: Boolean = false,
        onImported: () -> Unit = {}
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _processingMessage.value = "Importing ${uris.size} photo(s)..."
            try {
                val added = mutableListOf<ScannedPage>()
                for (uri in uris) {
                    val bmp = ImageEnhancer.decodeUriToBitmap(getApplication(), uri, 2000) ?: continue
                    val id = UUID.randomUUID().toString()
                    val rawFile = File(repository.scanTempDir, "raw_$id.jpg")
                    val procFile = File(repository.scanTempDir, "proc_$id.jpg")
                    val fullCorners = QuadCorners(
                        topLeft = android.graphics.PointF(0f, 0f),
                        topRight = android.graphics.PointF(1f, 0f),
                        bottomRight = android.graphics.PointF(1f, 1f),
                        bottomLeft = android.graphics.PointF(0f, 1f)
                    )
                    withContext(Dispatchers.IO) {
                        ImageEnhancer.saveBitmapToFile(bmp, rawFile, 94)
                        ImageEnhancer.saveBitmapToFile(bmp, procFile, 92)
                    }
                    bmp.recycle()
                    added.add(
                        ScannedPage(
                            id = id,
                            rawImagePath = rawFile.absolutePath,
                            processedImagePath = procFile.absolutePath,
                            rotationDegrees = 0,
                            filter = ScanFilter.ORIGINAL,
                            corners = fullCorners
                        )
                    )
                }
                if (added.isEmpty()) {
                    _snackbarMessage.value = "Could not decode selected image(s). Try JPG, PNG, or WEBP."
                } else {
                    _scanDraftPages.value = if (clearExisting) added else (_scanDraftPages.value + added)
                    onImported()
                }
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to import images."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun applyFilterToAllDraftPages(filter: ScanFilter) {
        val currentPages = _scanDraftPages.value
        if (currentPages.isEmpty()) return
        viewModelScope.launch {
            _processingMessage.value = "Applying ${filter.label} to ${currentPages.size} page(s)..."
            try {
                val updatedList = currentPages.map { page ->
                    val nextProc = File(repository.scanTempDir, "proc_${page.id}_${System.nanoTime()}.jpg")
                    val ok = ImageEnhancer.processPageFile(
                        rawPath = page.rawImagePath,
                        destPath = nextProc.absolutePath,
                        corners = page.corners,
                        rotationDegrees = page.rotationDegrees,
                        filter = filter
                    )
                    if (ok) {
                        File(page.processedImagePath).delete()
                        page.copy(processedImagePath = nextProc.absolutePath, filter = filter)
                    } else {
                        page
                    }
                }
                _scanDraftPages.value = updatedList
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to enhance pages."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun updateDraftPage(
        pageId: String,
        corners: QuadCorners? = null,
        rotationDelta: Int = 0,
        newFilter: ScanFilter? = null
    ) {
        val current = _scanDraftPages.value.firstOrNull { it.id == pageId } ?: return
        viewModelScope.launch {
            _processingMessage.value = "Updating page..."
            try {
                val updated = current.copy(
                    corners = corners ?: current.corners,
                    rotationDegrees = ((current.rotationDegrees + rotationDelta) % 360 + 360) % 360,
                    filter = newFilter ?: current.filter
                )
                val nextProc = File(repository.scanTempDir, "proc_${pageId}_${System.currentTimeMillis()}.jpg")
                val ok = ImageEnhancer.processPageFile(
                    rawPath = updated.rawImagePath,
                    destPath = nextProc.absolutePath,
                    corners = updated.corners,
                    rotationDegrees = updated.rotationDegrees,
                    filter = updated.filter
                )
                if (ok) {
                    File(updated.processedImagePath).delete()
                    val finalPage = updated.copy(processedImagePath = nextProc.absolutePath)
                    _scanDraftPages.value = _scanDraftPages.value.map {
                        if (it.id == pageId) finalPage else it
                    }
                }
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to update page."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun moveDraftPage(fromIndex: Int, toIndex: Int) {
        val list = _scanDraftPages.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        _scanDraftPages.value = list
    }

    fun removeDraftPage(pageId: String) {
        val target = _scanDraftPages.value.firstOrNull { it.id == pageId }
        if (target != null) {
            File(target.rawImagePath).delete()
            File(target.processedImagePath).delete()
        }
        _scanDraftPages.value = _scanDraftPages.value.filterNot { it.id == pageId }
    }

    fun clearDraftPages() {
        _scanDraftPages.value.forEach {
            File(it.rawImagePath).delete()
            File(it.processedImagePath).delete()
        }
        _scanDraftPages.value = emptyList()
    }

    fun exportDraftToPdf(config: PdfExportConfig, onSuccess: (DocumentEntity) -> Unit = {}) {
        val pages = _scanDraftPages.value
        if (pages.isEmpty()) {
            _snackbarMessage.value = "Add at least one page before exporting."
            return
        }
        viewModelScope.launch {
            _processingMessage.value = "Building PDF (${pages.size} page${if (pages.size == 1) "" else "s"})..."
            try {
                val outFile = repository.createUniquePdfFile(config.fileName)
                val count = pdfProcessor.createPdfFromImages(
                    imagePaths = pages.map { it.processedImagePath },
                    outputFile = outFile,
                    pageSize = config.pageSize,
                    orientation = config.orientation,
                    margin = config.margin,
                    qualityPercent = config.qualityPercent
                )
                val doc = repository.registerPdfFile(
                    file = outFile,
                    title = outFile.nameWithoutExtension,
                    folderName = config.folderName,
                    sourceType = "SCAN",
                    isProtectedOverride = false,
                    knownPageCount = count
                )
                clearDraftPages()
                _lastExportedDocument.value = doc
                _snackbarMessage.value = "Saved ${doc.title}.pdf"
                onSuccess(doc)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "PDF export failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    // --- File Manager & Import ---

    fun importPdfFromUri(uri: Uri, onImported: (DocumentEntity) -> Unit = {}) {
        viewModelScope.launch {
            _processingMessage.value = "Importing PDF to vault..."
            val res = repository.importPdfFromUri(uri)
            _processingMessage.value = null
            res.onSuccess { doc ->
                _snackbarMessage.value = if (doc.isPasswordProtected) {
                    "Imported encrypted PDF: ${doc.title}"
                } else {
                    "Imported ${doc.title}.pdf"
                }
                onImported(doc)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Could not import PDF."
            }
        }
    }

    fun toggleFavorite(doc: DocumentEntity) {
        viewModelScope.launch { repository.toggleFavorite(doc) }
    }

    fun renameDocument(doc: DocumentEntity, newName: String) {
        viewModelScope.launch {
            repository.renameDocument(doc, newName)
            _snackbarMessage.value = "Renamed to $newName"
        }
    }

    fun moveDocumentToFolder(doc: DocumentEntity, folderName: String) {
        viewModelScope.launch {
            repository.moveToFolder(doc, folderName)
            _snackbarMessage.value = "Moved to $folderName"
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            repository.deleteDocument(doc)
            _snackbarMessage.value = "Deleted ${doc.title}"
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch { repository.createFolder(name) }
    }

    fun deleteFolder(name: String) {
        viewModelScope.launch { repository.deleteFolder(name) }
    }

    // --- 15 PDF Tools Execution ---

    fun mergeDocuments(docs: List<DocumentEntity>, outputName: String, onDone: (DocumentEntity) -> Unit) {
        if (docs.size < 2) {
            _snackbarMessage.value = "Pick at least 2 unlocked PDFs to merge."
            return
        }
        viewModelScope.launch {
            _processingMessage.value = "Merging ${docs.size} PDFs..."
            try {
                val outFile = repository.createUniquePdfFile(outputName)
                val pages = pdfProcessor.mergePdfs(docs.map { File(it.filePath) }, outFile)
                val saved = repository.registerPdfFile(outFile, outFile.nameWithoutExtension, "General", "MERGED", false, pages)
                _lastExportedDocument.value = saved
                _snackbarMessage.value = "Merged into ${saved.title}.pdf ($pages pages)"
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Merge failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun splitDocument(doc: DocumentEntity, splitAfterPage: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            _processingMessage.value = "Splitting PDF..."
            try {
                val f1 = repository.createUniquePdfFile("${doc.title}_part1")
                val f2 = repository.createUniquePdfFile("${doc.title}_part2")
                val (c1, c2) = pdfProcessor.splitPdf(File(doc.filePath), splitAfterPage, f1, f2)
                repository.registerPdfFile(f1, f1.nameWithoutExtension, doc.folderName, "SPLIT", false, c1)
                repository.registerPdfFile(f2, f2.nameWithoutExtension, doc.folderName, "SPLIT", false, c2)
                _snackbarMessage.value = "Split into 2 PDFs ($c1 + $c2 pages)"
                onDone()
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Split failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun compressDocument(doc: DocumentEntity, qualityPercent: Int, onDone: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            _processingMessage.value = "Compressing PDF..."
            try {
                val outFile = repository.createUniquePdfFile("${doc.title}_compressed")
                val pages = pdfProcessor.compressPdf(File(doc.filePath), outFile, qualityPercent)
                val saved = repository.registerPdfFile(outFile, outFile.nameWithoutExtension, doc.folderName, "COMPRESSED", false, pages)
                _lastExportedDocument.value = saved
                val ratio = if (doc.sizeBytes > 0) ((1.0 - saved.sizeBytes.toDouble() / doc.sizeBytes) * 100).toInt() else 0
                _snackbarMessage.value = if (ratio > 0) {
                    "Compressed ${doc.title} by $ratio%"
                } else {
                    "Saved optimized ${saved.title}.pdf"
                }
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Compression failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun rotateDocumentPages(doc: DocumentEntity, rotations: Map<Int, Int>, overwrite: Boolean, onDone: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            _processingMessage.value = "Rotating pages..."
            try {
                val src = File(doc.filePath)
                val target = if (overwrite) File(repository.pdfDir, "tmp_rot_${System.currentTimeMillis()}.pdf")
                else repository.createUniquePdfFile("${doc.title}_rotated")
                val count = pdfProcessor.rotatePdfPages(src, target, rotations)
                val saved = if (overwrite) {
                    target.copyTo(src, overwrite = true)
                    target.delete()
                    repository.refreshThumbnailAndStats(doc)
                    repository.getDocumentById(doc.id) ?: doc
                } else {
                    repository.registerPdfFile(target, target.nameWithoutExtension, doc.folderName, "EDITED", false, count)
                }
                _snackbarMessage.value = "Saved rotated PDF"
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Rotate failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun rebuildDocumentPages(
        doc: DocumentEntity,
        orderedZeroBasedIndices: List<Int>,
        suffix: String,
        onDone: (DocumentEntity) -> Unit
    ) {
        viewModelScope.launch {
            _processingMessage.value = "Updating page structure..."
            try {
                val outFile = repository.createUniquePdfFile("${doc.title}_$suffix")
                val pages = pdfProcessor.rebuildPdfWithPageOrder(File(doc.filePath), outFile, orderedZeroBasedIndices)
                val saved = repository.registerPdfFile(outFile, outFile.nameWithoutExtension, doc.folderName, "EDITED", false, pages)
                _lastExportedDocument.value = saved
                _snackbarMessage.value = "Saved ${saved.title}.pdf ($pages pages)"
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Page operation failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun annotateDocumentPage(
        doc: DocumentEntity,
        pageIndex: Int,
        textOverlays: List<TextOverlaySpec>,
        signatureBitmap: Bitmap?,
        signatureCenterNorm: Offset?,
        highlights: List<HighlightRectSpec>,
        strokes: List<FreehandStrokeSpec>,
        saveAsCopy: Boolean,
        onDone: (DocumentEntity) -> Unit
    ) {
        viewModelScope.launch {
            _processingMessage.value = "Applying annotations..."
            try {
                val src = File(doc.filePath)
                val target = if (saveAsCopy) {
                    repository.createUniquePdfFile("${doc.title}_annotated")
                } else {
                    File(repository.pdfDir, "tmp_ann_${System.currentTimeMillis()}.pdf")
                }
                val pages = pdfProcessor.annotatePdfPage(
                    inputFile = src,
                    outputFile = target,
                    pageIndex = pageIndex,
                    textOverlays = textOverlays,
                    signatureBitmap = signatureBitmap,
                    signatureCenterNorm = signatureCenterNorm,
                    highlights = highlights,
                    strokes = strokes
                )
                val saved = if (saveAsCopy) {
                    repository.registerPdfFile(target, target.nameWithoutExtension, doc.folderName, "EDITED", false, pages)
                } else {
                    target.copyTo(src, overwrite = true)
                    target.delete()
                    repository.refreshThumbnailAndStats(doc)
                    repository.getDocumentById(doc.id) ?: doc
                }
                _snackbarMessage.value = "Annotations saved to ${saved.title}.pdf"
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to save annotations."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun protectDocument(doc: DocumentEntity, password: String, onDone: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            _processingMessage.value = "Encrypting PDF with AES..."
            try {
                val outFile = repository.createUniquePdfFile("${doc.title}_locked")
                val pages = pdfProcessor.protectPdf(File(doc.filePath), outFile, password)
                val saved = repository.registerPdfFile(outFile, outFile.nameWithoutExtension, doc.folderName, "LOCKED", true, pages)
                _snackbarMessage.value = "Password-protected ${saved.title}.pdf created"
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Encryption failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun unlockDocument(doc: DocumentEntity, password: String, onDone: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            _processingMessage.value = "Unlocking PDF..."
            try {
                val outFile = repository.createUniquePdfFile("${doc.title}_unlocked")
                val pages = pdfProcessor.unlockPdf(File(doc.filePath), outFile, password)
                val saved = repository.registerPdfFile(outFile, outFile.nameWithoutExtension, doc.folderName, "UNLOCKED", false, pages)
                _snackbarMessage.value = "Unlocked copy saved as ${saved.title}.pdf"
                onDone(saved)
            } catch (e: Exception) {
                _snackbarMessage.value = "Incorrect password or unable to unlock PDF."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun exportPdfToImages(doc: DocumentEntity, asPng: Boolean, saveToGallery: Boolean, onDone: (List<File>) -> Unit) {
        viewModelScope.launch {
            _processingMessage.value = "Rendering pages to images..."
            try {
                val outSubDir = File(repository.exportDir, "${doc.title}_${System.currentTimeMillis()}")
                val files = pdfProcessor.pdfToImages(File(doc.filePath), outSubDir, doc.title, asPng)
                if (saveToGallery) {
                    val savedCount = repository.saveImageFilesToGallery(files)
                    _snackbarMessage.value = "Saved $savedCount image(s) to Pictures/PDFLY"
                } else {
                    _snackbarMessage.value = "Exported ${files.size} image(s)"
                }
                onDone(files)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "PDF to Images export failed."
            } finally {
                _processingMessage.value = null
            }
        }
    }

    // --- Settings Actions ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { settingsDataStore.setLanguage(lang) }
    }

    fun setDisplayName(name: String) {
        viewModelScope.launch { settingsDataStore.setDisplayName(name) }
    }

    fun setPrivacyBlur(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setPrivacyBlur(enabled) }
    }

    fun setAutoCapture(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAutoCapture(enabled) }
    }

    fun setDefaultPageSize(size: PageSizeOption) {
        viewModelScope.launch { settingsDataStore.setDefaultPageSize(size) }
    }

    fun setDefaultQuality(q: Int) {
        viewModelScope.launch { settingsDataStore.setDefaultQuality(q) }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = repository.clearCache()
            _storageStats.value = repository.computeStorageStats(allDocuments.value.size)
            _snackbarMessage.value = "Cleared ${formatBytes(freed)} of temp scan cache"
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}
