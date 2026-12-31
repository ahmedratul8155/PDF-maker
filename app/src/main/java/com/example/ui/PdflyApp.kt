package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.DocumentEntity
import com.example.data.model.IncomingSharePayload
import com.example.data.model.PdfToolType
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.CameraScannerScreen
import com.example.ui.screens.EditorMode
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyFilesScreen
import com.example.ui.screens.PdfToolWorkspaceDialog
import com.example.ui.screens.PdfViewerEditorScreen
import com.example.ui.screens.ScanReviewExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.PdflyTheme
import com.example.ui.theme.ProcessingOverlay
import com.example.ui.theme.SoftPink
import com.example.ui.viewmodel.AiStudioViewModel
import com.example.ui.viewmodel.PdflyViewModel
import java.io.File

object Routes {
    const val HOME = "home"
    const val SCAN_CAMERA = "scan_camera"
    const val SCAN_REVIEW = "scan_review"
    const val TOOLS = "tools"
    const val MY_FILES = "my_files"
    const val VIEWER = "viewer"
    const val AI_STUDIO = "ai_studio"
    const val SETTINGS = "settings"
}

@Composable
fun PdflyApp(
    incomingShare: IncomingSharePayload?,
    onConsumeIncomingShare: () -> Unit,
    pdflyViewModel: PdflyViewModel = viewModel(),
    aiStudioViewModel: AiStudioViewModel = viewModel()
) {
    val context = LocalContext.current
    val settings by pdflyViewModel.settings.collectAsStateWithLifecycle()
    val allDocs by pdflyViewModel.allDocuments.collectAsStateWithLifecycle()
    val recentDocs by pdflyViewModel.recentDocuments.collectAsStateWithLifecycle()
    val favoriteDocs by pdflyViewModel.favoriteDocuments.collectAsStateWithLifecycle()
    val filteredDocs by pdflyViewModel.filteredDocuments.collectAsStateWithLifecycle()
    val folders by pdflyViewModel.folders.collectAsStateWithLifecycle()
    val storageStats by pdflyViewModel.storageStats.collectAsStateWithLifecycle()
    val searchQuery by pdflyViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFolder by pdflyViewModel.selectedFolder.collectAsStateWithLifecycle()
    val sortOrder by pdflyViewModel.sortOrder.collectAsStateWithLifecycle()
    val draftPages by pdflyViewModel.scanDraftPages.collectAsStateWithLifecycle()
    val processingMsg by pdflyViewModel.processingMessage.collectAsStateWithLifecycle()
    val snackbarMsg by pdflyViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var viewerDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var viewerMode by remember { mutableStateOf(EditorMode.VIEW) }
    var aiInitialDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var activeToolDialog by remember { mutableStateOf<PdfToolType?>(null) }
    var showImageSourceChooser by remember { mutableStateOf(false) }

    val navigateToReviewIfNeeded: () -> Unit = {
        if (navController.currentDestination?.route != Routes.SCAN_REVIEW) {
            navController.navigate(Routes.SCAN_REVIEW)
        }
    }

    // 1. System Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pdflyViewModel.importImagesToDraft(uris, clearExisting = false) {
                navigateToReviewIfNeeded()
            }
        }
    }

    // 2. Storage Access Framework multi-image picker (reliable fallback for Downloads/Files/Emulators)
    val safImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pdflyViewModel.importImagesToDraft(uris, clearExisting = false) {
                navigateToReviewIfNeeded()
            }
        }
    }

    val pdfFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pdflyViewModel.importPdfFromUri(uri) { imported ->
                viewerDoc = imported
                viewerMode = EditorMode.VIEW
                navController.navigate(Routes.VIEWER)
            }
        }
    }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            pdflyViewModel.consumeSnackbar()
        }
    }

    // Handle shared PDFs or Images coming from external apps into PDFLY
    LaunchedEffect(incomingShare) {
        val payload = incomingShare ?: return@LaunchedEffect
        if (payload.pdfUris.isNotEmpty()) {
            pdflyViewModel.importPdfFromUri(payload.pdfUris.first()) { imported ->
                viewerDoc = imported
                viewerMode = EditorMode.VIEW
                navController.navigate(Routes.VIEWER)
            }
        } else if (payload.imageUris.isNotEmpty()) {
            pdflyViewModel.importImagesToDraft(payload.imageUris, clearExisting = true) {
                navigateToReviewIfNeeded()
            }
        }
        onConsumeIncomingShare()
    }

    fun launchShare(doc: DocumentEntity) {
        val intent = pdflyViewModel.repository.buildShareIntent(File(doc.filePath), "application/pdf", "Share ${doc.title}.pdf")
        context.startActivity(intent)
    }

    fun launchPhotoPickerWithFallback() {
        runCatching {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            runCatching {
                safImagePicker.launch(arrayOf("image/*"))
            }.onFailure {
                pdflyViewModel.showMessage("No photo picker available on this device.")
            }
        }
    }

    fun openGalleryChooser() {
        showImageSourceChooser = true
    }

    fun openPdfPicker() {
        runCatching {
            pdfFilePicker.launch(arrayOf("application/pdf"))
        }.onFailure {
            pdflyViewModel.showMessage("Unable to open Android file picker.")
        }
    }

    val showTopLevelNav = currentRoute in setOf(Routes.HOME, Routes.TOOLS, Routes.MY_FILES)

    PdflyTheme(themeMode = settings.themeMode) {
        val ext = LocalPdflyColors.current
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showTopLevelNav && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 6.dp
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.HOME,
                                onClick = {
                                    navController.navigate(Routes.HOME) { launchSingleTop = true }
                                },
                                icon = {
                                    Icon(
                                        if (currentRoute == Routes.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                        contentDescription = "Home"
                                    )
                                },
                                label = { Text("Home") },
                                modifier = Modifier.testTag("nav_home")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = { navController.navigate(Routes.SCAN_CAMERA) },
                                icon = {
                                    Icon(
                                        Icons.Outlined.DocumentScanner,
                                        contentDescription = "Scan",
                                        tint = ext.neonBlue
                                    )
                                },
                                label = { Text("Scan") },
                                modifier = Modifier.testTag("nav_scan")
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.TOOLS,
                                onClick = {
                                    navController.navigate(Routes.TOOLS) { launchSingleTop = true }
                                },
                                icon = {
                                    Icon(
                                        if (currentRoute == Routes.TOOLS) Icons.Filled.Build else Icons.Outlined.Build,
                                        contentDescription = "Tools"
                                    )
                                },
                                label = { Text("Tools") },
                                modifier = Modifier.testTag("nav_tools")
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.MY_FILES,
                                onClick = {
                                    navController.navigate(Routes.MY_FILES) { launchSingleTop = true }
                                },
                                icon = {
                                    Icon(
                                        if (currentRoute == Routes.MY_FILES) Icons.Filled.Folder else Icons.Outlined.Folder,
                                        contentDescription = "My Files"
                                    )
                                },
                                label = { Text("My Files") },
                                modifier = Modifier.testTag("nav_files")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showTopLevelNav && useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            NavigationRailItem(
                                selected = currentRoute == Routes.HOME,
                                onClick = { navController.navigate(Routes.HOME) { launchSingleTop = true } },
                                icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                                label = { Text("Home") }
                            )
                            NavigationRailItem(
                                selected = false,
                                onClick = { navController.navigate(Routes.SCAN_CAMERA) },
                                icon = { Icon(Icons.Filled.DocumentScanner, contentDescription = "Scan", tint = ext.neonBlue) },
                                label = { Text("Scan") }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.TOOLS,
                                onClick = { navController.navigate(Routes.TOOLS) { launchSingleTop = true } },
                                icon = { Icon(Icons.Filled.Build, contentDescription = "Tools") },
                                label = { Text("Tools") }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.MY_FILES,
                                onClick = { navController.navigate(Routes.MY_FILES) { launchSingleTop = true } },
                                icon = { Icon(Icons.Filled.Folder, contentDescription = "My Files") },
                                label = { Text("My Files") }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME
                        ) {
                            composable(Routes.HOME) {
                                HomeScreen(
                                    settings = settings,
                                    recentDocs = recentDocs,
                                    favoriteDocs = favoriteDocs,
                                    storageStats = storageStats,
                                    onScanClick = { navController.navigate(Routes.SCAN_CAMERA) },
                                    onImportGalleryClick = { openGalleryChooser() },
                                    onImportPdfClick = { openPdfPicker() },
                                    onOpenAiStudio = {
                                        aiInitialDoc = null
                                        navController.navigate(Routes.AI_STUDIO)
                                    },
                                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                    onUpdateDisplayName = { pdflyViewModel.setDisplayName(it) },
                                    onOpenTool = { tool ->
                                        if (tool == PdfToolType.IMAGE_TO_PDF) {
                                            openGalleryChooser()
                                        } else {
                                            activeToolDialog = tool
                                        }
                                    },
                                    onOpenDocument = { doc ->
                                        viewerDoc = doc
                                        viewerMode = EditorMode.VIEW
                                        navController.navigate(Routes.VIEWER)
                                    },
                                    onToggleFavorite = { pdflyViewModel.toggleFavorite(it) }
                                )
                            }

                            composable(Routes.SCAN_CAMERA) {
                                CameraScannerScreen(
                                    draftPages = draftPages,
                                    initialAutoCapture = settings.autoCaptureEnabled,
                                    onBack = { navController.popBackStack() },
                                    onCapturedFile = { file, corners, filter ->
                                        pdflyViewModel.addCapturedScanFile(file, corners, filter)
                                    },
                                    onRemovePage = { pageId -> pdflyViewModel.removeDraftPage(pageId) },
                                    onClearPages = { pdflyViewModel.clearDraftPages() },
                                    onImportGallery = { openGalleryChooser() },
                                    onProceedToReview = { navController.navigate(Routes.SCAN_REVIEW) }
                                )
                            }

                            composable(Routes.SCAN_REVIEW) {
                                ScanReviewExportScreen(
                                    pages = draftPages,
                                    folders = folders,
                                    settings = settings,
                                    onBack = { navController.popBackStack() },
                                    onAddCameraScan = { navController.navigate(Routes.SCAN_CAMERA) },
                                    onAddGalleryPhotos = { openGalleryChooser() },
                                    onUpdatePage = { id, corners, rot, filter ->
                                        pdflyViewModel.updateDraftPage(id, corners, rot, filter)
                                    },
                                    onApplyFilterToAll = { filter ->
                                        pdflyViewModel.applyFilterToAllDraftPages(filter)
                                    },
                                    onMovePage = { from, to -> pdflyViewModel.moveDraftPage(from, to) },
                                    onDeletePage = { pdflyViewModel.removeDraftPage(it) },
                                    onExportPdf = { config, share ->
                                        pdflyViewModel.exportDraftToPdf(config) { savedDoc ->
                                            if (share) launchShare(savedDoc)
                                            viewerDoc = savedDoc
                                            viewerMode = EditorMode.VIEW
                                            navController.navigate(Routes.VIEWER) {
                                                popUpTo(Routes.HOME)
                                            }
                                        }
                                    }
                                )
                            }

                            composable(Routes.TOOLS) {
                                ToolsHubScreen(
                                    onOpenAiStudio = {
                                        aiInitialDoc = null
                                        navController.navigate(Routes.AI_STUDIO)
                                    },
                                    onSelectTool = { tool ->
                                        if (tool == PdfToolType.IMAGE_TO_PDF) {
                                            openGalleryChooser()
                                        } else {
                                            activeToolDialog = tool
                                        }
                                    }
                                )
                            }

                            composable(Routes.MY_FILES) {
                                MyFilesScreen(
                                    documents = filteredDocs,
                                    folders = folders,
                                    searchQuery = searchQuery,
                                    selectedFolder = selectedFolder,
                                    sortOrder = sortOrder,
                                    blurThumbnails = settings.privacyBlurThumbnails,
                                    onSearchChange = { pdflyViewModel.setSearchQuery(it) },
                                    onSelectFolder = { pdflyViewModel.setSelectedFolder(it) },
                                    onSortChange = { pdflyViewModel.setSortOrder(it) },
                                    onCreateFolder = { pdflyViewModel.createFolder(it) },
                                    onOpenDocument = { doc ->
                                        viewerDoc = doc
                                        viewerMode = EditorMode.VIEW
                                        navController.navigate(Routes.VIEWER)
                                    },
                                    onToggleFavorite = { pdflyViewModel.toggleFavorite(it) },
                                    onRenameDocument = { doc, name -> pdflyViewModel.renameDocument(doc, name) },
                                    onMoveToFolder = { doc, folder -> pdflyViewModel.moveDocumentToFolder(doc, folder) },
                                    onDeleteDocument = { pdflyViewModel.deleteDocument(it) },
                                    onShareDocument = { launchShare(it) },
                                    onImportPdf = { openPdfPicker() },
                                    onScanDocument = { navController.navigate(Routes.SCAN_CAMERA) }
                                )
                            }

                            composable(Routes.VIEWER) {
                                val doc = viewerDoc
                                if (doc != null) {
                                    PdfViewerEditorScreen(
                                        document = doc,
                                        initialMode = viewerMode,
                                        pdfProcessor = pdflyViewModel.pdfProcessor,
                                        onBack = { navController.popBackStack() },
                                        onShare = { launchShare(it) },
                                        onSendToAi = { targetDoc, pass ->
                                            aiInitialDoc = targetDoc
                                            aiStudioViewModel.attachAndExtractPdf(targetDoc, pass)
                                            navController.navigate(Routes.AI_STUDIO)
                                        },
                                        onCommitAnnotations = { pageIdx, texts, sig, sigPos, hls, strokes, asCopy ->
                                            pdflyViewModel.annotateDocumentPage(
                                                doc = doc,
                                                pageIndex = pageIdx,
                                                textOverlays = texts,
                                                signatureBitmap = sig,
                                                signatureCenterNorm = sigPos,
                                                highlights = hls,
                                                strokes = strokes,
                                                saveAsCopy = asCopy
                                            ) { updated ->
                                                viewerDoc = updated
                                            }
                                        }
                                    )
                                }
                            }

                            composable(Routes.AI_STUDIO) {
                                AiStudioScreen(
                                    aiViewModel = aiStudioViewModel,
                                    documents = allDocs,
                                    initialDoc = aiInitialDoc,
                                    onBack = { navController.popBackStack() },
                                    onNotify = { pdflyViewModel.showMessage(it) }
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    storageStats = storageStats,
                                    onBack = { navController.popBackStack() },
                                    onThemeModeChange = { pdflyViewModel.setThemeMode(it) },
                                    onLanguageChange = { pdflyViewModel.setLanguage(it) },
                                    onPrivacyBlurChange = { pdflyViewModel.setPrivacyBlur(it) },
                                    onAutoCaptureChange = { pdflyViewModel.setAutoCapture(it) },
                                    onDefaultPageSizeChange = { pdflyViewModel.setDefaultPageSize(it) },
                                    onDefaultQualityChange = { pdflyViewModel.setDefaultQuality(it) },
                                    onClearCache = { pdflyViewModel.clearCache() },
                                    onShowMessage = { pdflyViewModel.showMessage(it) }
                                )
                            }
                        }
                    }
                }
            }

            if (showImageSourceChooser) {
                AlertDialog(
                    onDismissRequest = { showImageSourceChooser = false },
                    title = { Text("Import Images") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                onClick = {
                                    showImageSourceChooser = false
                                    launchPhotoPickerWithFallback()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Collections, contentDescription = null, tint = NeonBlue)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Photo Gallery", style = MaterialTheme.typography.titleSmall)
                                        Text("Select one or more photos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Surface(
                                onClick = {
                                    showImageSourceChooser = false
                                    runCatching { safImagePicker.launch(arrayOf("image/*")) }
                                        .onFailure { pdflyViewModel.showMessage("File browser unavailable.") }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = SoftPink)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Browse Files & Downloads", style = MaterialTheme.typography.titleSmall)
                                        Text("JPG, PNG, WEBP from any folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showImageSourceChooser = false }) { Text("Cancel") }
                    }
                )
            }

            activeToolDialog?.let { tool ->
                PdfToolWorkspaceDialog(
                    tool = tool,
                    documents = allDocs,
                    viewModel = pdflyViewModel,
                    onDismiss = { activeToolDialog = null },
                    onOpenEditor = { doc, mode ->
                        viewerDoc = doc
                        viewerMode = mode
                        navController.navigate(Routes.VIEWER)
                    },
                    onImportPdfFallback = { openPdfPicker() }
                )
            }

            ProcessingOverlay(
                visible = processingMsg != null,
                message = processingMsg.orEmpty()
            )
        }
    }
}
