package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.QuadCorners
import com.example.data.model.ScanFilter
import com.example.data.model.ScannedPage
import com.example.services.ImageEnhancer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GradientPillButton
import com.example.ui.theme.NeonBadge
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.SoftPink
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class CameraScanPreset(val label: String, val defaultFilter: ScanFilter) {
    DOCUMENT("Document", ScanFilter.COLOR_POP),
    CRISP_BW("B&W Crisp", ScanFilter.BW_DOCUMENT),
    ORIGINAL("Photo", ScanFilter.ORIGINAL),
    GRAY("Grayscale", ScanFilter.GRAYSCALE)
}

@Composable
fun CameraScannerScreen(
    draftPages: List<ScannedPage>,
    initialAutoCapture: Boolean,
    onBack: () -> Unit,
    onCapturedFile: (File, QuadCorners?, ScanFilter) -> Unit,
    onRemovePage: (String) -> Unit,
    onClearPages: () -> Unit,
    onImportGallery: () -> Unit,
    onProceedToReview: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedBefore by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) permissionDeniedBefore = true
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasPermission) {
        CameraPermissionFallbackView(
            deniedBefore = permissionDeniedBefore,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            },
            onImportGallery = onImportGallery,
            onBack = onBack
        )
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    var flashOn by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var isZoom2x by remember { mutableStateOf(false) }
    var autoCapture by remember { mutableStateOf(false) }
    var preset by remember { mutableStateOf(CameraScanPreset.DOCUMENT) }
    var detectedCorners by remember { mutableStateOf<QuadCorners?>(null) }
    var edgeConfidence by remember { mutableFloatStateOf(0f) }
    var stableFrames by remember { mutableIntStateOf(0) }
    var isCapturing by remember { mutableStateOf(false) }
    var shutterFlashVisible by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var analysisAvailable by remember { mutableStateOf(true) }

    val shutterFlashAlpha by animateFloatAsState(
        targetValue = if (shutterFlashVisible) 0.55f else 0f,
        animationSpec = tween(140),
        label = "shutter_flash"
    )

    LaunchedEffect(shutterFlashVisible) {
        if (shutterFlashVisible) {
            delay(150)
            shutterFlashVisible = false
        }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(950)
            focusPoint = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProviderRef?.unbindAll() }
            cameraExecutor.shutdown()
        }
    }

    fun triggerCapture() {
        val cap = imageCapture ?: return
        if (isCapturing) return
        isCapturing = true
        shutterFlashVisible = true
        val cornersSnapshot = detectedCorners
        val activePreset = preset
        val tempFile = File(context.cacheDir, "cam_cap_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        cap.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        stableFrames = 0
                        onCapturedFile(tempFile, cornersSnapshot, activePreset.defaultFilter)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        cameraError = exception.localizedMessage ?: "Capture failed. Try again."
                    }
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        focusPoint = tap
                        val pv = previewViewRef ?: return@detectTapGestures
                        val cam = boundCamera ?: return@detectTapGestures
                        val factory = pv.meteringPointFactory
                        val point = factory.createPoint(tap.x, tap.y)
                        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                            .build()
                        cam.cameraControl.startFocusAndMetering(action)
                    }
                },
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                previewViewRef = previewView
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        cameraProviderRef = cameraProvider
                        val selector = when {
                            cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            else -> throw IllegalStateException("No camera lens found on this device.")
                        }

                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                            .build()
                        imageCapture = capture

                        val analysis = ImageAnalysis.Builder()
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        var lastAnalyzeMs = 0L
                        analysis.setAnalyzer(cameraExecutor) { proxy ->
                            try {
                                val now = System.currentTimeMillis()
                                if (now - lastAnalyzeMs > 280L) {
                                    lastAnalyzeMs = now
                                    val bmp = proxy.toBitmap()
                                    val detection = ImageEnhancer.detectDocumentQuad(bmp)
                                    bmp.recycle()
                                    ContextCompat.getMainExecutor(ctx).execute {
                                        detectedCorners = detection.corners
                                        edgeConfidence = detection.confidence
                                        if (autoCapture && !isCapturing && detection.confidence >= 0.70f) {
                                            stableFrames++
                                            if (stableFrames >= 5) {
                                                stableFrames = 0
                                                triggerCapture()
                                            }
                                        } else {
                                            stableFrames = 0
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                                // Ignore single-frame conversion hiccups
                            } finally {
                                proxy.close()
                            }
                        }

                        cameraProvider.unbindAll()
                        boundCamera = try {
                            analysisAvailable = true
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                capture,
                                analysis
                            )
                        } catch (_: IllegalArgumentException) {
                            // Some emulators/LIMITED devices support max 2 streams (Preview + ImageCapture)
                            analysisAvailable = false
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                capture
                            )
                        }
                        cameraError = null
                    } catch (e: Exception) {
                        cameraError = e.localizedMessage ?: "Camera unavailable on this device."
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        // Document Alignment Grid + Live Edge Quad + Tap-to-Focus Ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (showGrid) {
                val gridColor = Color.White.copy(alpha = 0.20f)
                drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 1.5f)
            }

            val quad = detectedCorners ?: QuadCorners()
            val tl = Offset(quad.topLeft.x * w, quad.topLeft.y * h)
            val tr = Offset(quad.topRight.x * w, quad.topRight.y * h)
            val br = Offset(quad.bottomRight.x * w, quad.bottomRight.y * h)
            val bl = Offset(quad.bottomLeft.x * w, quad.bottomLeft.y * h)

            val path = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            val activeColor = if (edgeConfidence >= 0.70f) NeonBlue else ElectricViolet
            drawPath(path, color = activeColor.copy(alpha = 0.12f))
            drawPath(
                path = path,
                brush = Brush.linearGradient(listOf(ElectricViolet, NeonBlue, SoftPink)),
                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            listOf(tl, tr, br, bl).forEach { pt ->
                drawCircle(color = NeonBlue, radius = 12f, center = pt)
                drawCircle(color = Color.White, radius = 5f, center = pt)
            }

            focusPoint?.let { fp ->
                drawCircle(
                    color = NeonBlue,
                    radius = 44f,
                    center = fp,
                    style = Stroke(width = 3.5f)
                )
            }
        }

        // Shutter Flash Feedback
        if (shutterFlashAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = shutterFlashAlpha))
            )
        }

        // Top Studio Control Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Auto/Manual Toggle
                if (analysisAvailable) {
                    Surface(
                        onClick = { autoCapture = !autoCapture },
                        shape = CircleShape,
                        color = if (autoCapture) ElectricPurple.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.58f),
                        border = BorderStroke(1.dp, if (autoCapture) NeonBlue else Color.White.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (autoCapture) "Auto" else "Manual",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                // 1x / 2x Zoom
                Surface(
                    onClick = {
                        isZoom2x = !isZoom2x
                        val cam = boundCamera
                        val maxZ = cam?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 2f
                        val target = if (isZoom2x) 2f.coerceAtMost(maxZ) else 1f
                        cam?.cameraControl?.setZoomRatio(target)
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isZoom2x) "2x" else "1x",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isZoom2x) NeonBlue else Color.White
                        )
                    }
                }

                // Alignment Grid Toggle
                Surface(
                    onClick = { showGrid = !showGrid },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                            contentDescription = "Toggle grid",
                            tint = if (showGrid) NeonBlue else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Flash Torch
                Surface(
                    onClick = {
                        flashOn = !flashOn
                        boundCamera?.cameraControl?.enableTorch(flashOn)
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (flashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle Flash",
                            tint = if (flashOn) NeonBlue else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Live Detection Status Badge
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val statusText = when {
                cameraError != null -> cameraError!!
                !analysisAvailable -> "Tap screen to focus • Ready to scan"
                edgeConfidence >= 0.70f && autoCapture -> "Document locked — hold steady ($stableFrames/5)"
                edgeConfidence >= 0.70f -> "Edges detected • Tap shutter"
                else -> "Frame document • Tap screen to focus"
            }
            NeonBadge(
                text = statusText,
                color = if (cameraError != null) SoftPink else NeonBlue
            )
        }

        // Bottom Camera Studio Deck
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Mini Filmstrip of Captured Pages with Remove / Clear
            AnimatedVisibility(visible = draftPages.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(draftPages, key = { _, p -> p.id }) { idx, page ->
                            Box(modifier = Modifier.size(54.dp, 68.dp)) {
                                Surface(
                                    onClick = onProceedToReview,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, NeonBlue),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = 4.dp, end = 4.dp)
                                ) {
                                    Box {
                                        AsyncImage(
                                            model = File(page.processedImagePath),
                                            contentDescription = "Scanned page ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Surface(color = ElectricPurple, shape = RoundedCornerShape(bottomEnd = 6.dp)) {
                                            Text(
                                                "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = { onRemovePage(page.id) },
                                    shape = CircleShape,
                                    color = Color(0xFFFB7185),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                        .testTag("camera_remove_page_${idx}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove page ${idx + 1}",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Surface(
                        onClick = onClearPages,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SoftPink.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("camera_remove_all_button")
                    ) {
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftPink,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Document Mode Preset Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(CameraScanPreset.entries) { _, item ->
                    val active = preset == item
                    Surface(
                        onClick = { preset = item },
                        shape = CircleShape,
                        color = if (active) ElectricPurple else Color.White.copy(alpha = 0.14f),
                        border = if (active) BorderStroke(1.dp, NeonBlue) else null
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Shutter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onImportGallery,
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("camera_gallery_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Collections, contentDescription = "Import from Gallery", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(4.dp, Brush.linearGradient(listOf(ElectricViolet, NeonBlue, SoftPink)), CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing) NeonBlue else Color.White)
                        .clickable(enabled = !isCapturing) { triggerCapture() }
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Capture Document",
                        tint = Color(0xFF140F2D),
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (draftPages.isNotEmpty()) {
                    Surface(
                        onClick = onProceedToReview,
                        shape = RoundedCornerShape(18.dp),
                        color = ElectricPurple,
                        border = BorderStroke(1.5.dp, NeonBlue),
                        modifier = Modifier.testTag("camera_review_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Done",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Proceed to Review",
                                tint = NeonBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(54.dp))
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionFallbackView(
    deniedBefore: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportGallery: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }
        GlassCard(modifier = Modifier.align(Alignment.Center).fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ElectricPurple.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = NeonBlue,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text("Camera Access Needed", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "PDFLY needs camera permission to scan paper documents with live edge detection. Everything stays locally on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                GradientPillButton(
                    text = "Enable Camera",
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth().testTag("grant_camera_button")
                )
                if (deniedBefore) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open App Settings")
                    }
                }
                Button(
                    onClick = onImportGallery,
                    colors = ButtonDefaults.textButtonColors(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Or Import Photos from Gallery")
                }
            }
        }
    }
}
