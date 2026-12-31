package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.local.DocumentEntity
import com.example.services.FreehandStrokeSpec
import com.example.services.HighlightRectSpec
import com.example.services.PdfProcessor
import com.example.services.TextOverlaySpec
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GradientPillButton
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.SoftPink
import java.io.File
import kotlin.math.max
import kotlin.math.min

enum class EditorMode { VIEW, ADD_TEXT, SIGNATURE, HIGHLIGHT, DRAW }

@Composable
fun PdfViewerEditorScreen(
    document: DocumentEntity,
    initialMode: EditorMode = EditorMode.VIEW,
    pdfProcessor: PdfProcessor,
    onBack: () -> Unit,
    onShare: (DocumentEntity) -> Unit,
    onSendToAi: (DocumentEntity, String?) -> Unit,
    onCommitAnnotations: (
        pageIndex: Int,
        texts: List<TextOverlaySpec>,
        signatureBmp: Bitmap?,
        signatureCenterNorm: Offset?,
        highlights: List<HighlightRectSpec>,
        strokes: List<FreehandStrokeSpec>,
        saveAsCopy: Boolean
    ) -> Unit
) {
    val ext = LocalPdflyColors.current
    var currentPage by remember { mutableIntStateOf(0) }
    var totalPages by remember(document) { mutableIntStateOf(document.pageCount.coerceAtLeast(1)) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(initialMode) }

    var passwordInput by remember { mutableStateOf("") }
    var sessionPassword by remember(document) { mutableStateOf<String?>(null) }
    var needsPassword by remember(document) { mutableStateOf(document.isPasswordProtected) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    // Annotation buffers for current page
    val textOverlays = remember { mutableStateListOf<TextOverlaySpec>() }
    val highlights = remember { mutableStateListOf<HighlightRectSpec>() }
    val strokes = remember { mutableStateListOf<FreehandStrokeSpec>() }
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeHighlightStart by remember { mutableStateOf<Offset?>(null) }
    var activeHighlightEnd by remember { mutableStateOf<Offset?>(null) }
    var pendingTextTapNorm by remember { mutableStateOf<Offset?>(null) }
    var signatureBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var signatureCenterNorm by remember { mutableStateOf<Offset?>(null) }
    var showSignaturePad by remember { mutableStateOf(initialMode == EditorMode.SIGNATURE) }
    var showSaveDialog by remember { mutableStateOf(false) }

    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val hasPendingEdits = textOverlays.isNotEmpty() ||
        highlights.isNotEmpty() ||
        strokes.isNotEmpty() ||
        (signatureBitmap != null && signatureCenterNorm != null)

    LaunchedEffect(document.id, document.updatedAt, currentPage, sessionPassword) {
        if (document.isPasswordProtected && sessionPassword == null) {
            needsPassword = true
            return@LaunchedEffect
        }
        isRendering = true
        val file = File(document.filePath)
        val inspect = pdfProcessor.inspectPdf(file, sessionPassword)
        if (inspect.isPasswordProtected && sessionPassword == null) {
            needsPassword = true
            isRendering = false
            return@LaunchedEffect
        }
        totalPages = inspect.pageCount.coerceAtLeast(1)
        val bmp = pdfProcessor.renderPdfPageBitmap(file, currentPage, 1200, sessionPassword)
        if (bmp == null && document.isPasswordProtected) {
            passwordError = "Wrong password."
            needsPassword = true
            sessionPassword = null
        } else {
            needsPassword = false
            pageBitmap = bmp
        }
        isRendering = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(document.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        "Page ${currentPage + 1} of $totalPages",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.neonBlue
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { onSendToAi(document, sessionPassword) }) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Analyze with AI", tint = ext.neonBlue)
                }
                IconButton(onClick = { onShare(document) }) {
                    Icon(Icons.Default.Share, contentDescription = "Share PDF")
                }
                if (hasPendingEdits) {
                    Surface(
                        onClick = { showSaveDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = ElectricPurple
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Save Edits", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            }
        }

        // Mode Switcher Strip (if unlocked)
        if (!document.isPasswordProtected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorModeChip("View", mode == EditorMode.VIEW) { mode = EditorMode.VIEW }
                EditorModeChip("Text", mode == EditorMode.ADD_TEXT, Icons.Default.TextFields) {
                    mode = EditorMode.ADD_TEXT
                }
                EditorModeChip("Sign", mode == EditorMode.SIGNATURE, Icons.Default.Draw) {
                    mode = EditorMode.SIGNATURE
                    if (signatureBitmap == null) showSignaturePad = true
                }
                EditorModeChip("Highlight", mode == EditorMode.HIGHLIGHT, Icons.Default.Highlight) {
                    mode = EditorMode.HIGHLIGHT
                }
                EditorModeChip("Draw", mode == EditorMode.DRAW, Icons.Default.Brush) {
                    mode = EditorMode.DRAW
                }
            }
        }

        // Main PDF Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            if (needsPassword) {
                GlassCard(modifier = Modifier.padding(20.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = SoftPink, modifier = Modifier.size(36.dp))
                        Text("Password-Protected PDF", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it; passwordError = null },
                            label = { Text("Enter PDF Password") },
                            isError = passwordError != null,
                            singleLine = true
                        )
                        passwordError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        GradientPillButton(
                            text = "Open PDF",
                            onClick = { sessionPassword = passwordInput },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else if (isRendering) {
                CircularProgressIndicator(color = NeonBlue)
            } else if (pageBitmap != null) {
                val bmp = pageBitmap!!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                        .then(
                            when (mode) {
                                EditorMode.VIEW -> Modifier.pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextZoom = (zoomScale * zoom).coerceIn(1f, 3.5f)
                                        zoomScale = nextZoom
                                        panOffset = if (nextZoom > 1.05f) panOffset + pan else Offset.Zero
                                    }
                                }
                                EditorMode.ADD_TEXT -> Modifier.pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                        val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                        pendingTextTapNorm = Offset(
                                            (offset.x / w).coerceIn(0.05f, 0.85f),
                                            (offset.y / h).coerceIn(0.05f, 0.95f)
                                        )
                                    }
                                }
                                EditorMode.SIGNATURE -> Modifier.pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        if (signatureBitmap == null) {
                                            showSignaturePad = true
                                        } else {
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            signatureCenterNorm = Offset(
                                                (offset.x / w).coerceIn(0.15f, 0.85f),
                                                (offset.y / h).coerceIn(0.1f, 0.9f)
                                            )
                                        }
                                    }
                                }
                                EditorMode.HIGHLIGHT -> Modifier.pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            val norm = Offset((start.x / w).coerceIn(0f, 1f), (start.y / h).coerceIn(0f, 1f))
                                            activeHighlightStart = norm
                                            activeHighlightEnd = norm
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            activeHighlightEnd = Offset(
                                                (change.position.x / w).coerceIn(0f, 1f),
                                                (change.position.y / h).coerceIn(0f, 1f)
                                            )
                                        },
                                        onDragEnd = {
                                            val s = activeHighlightStart
                                            val e = activeHighlightEnd
                                            if (s != null && e != null) {
                                                highlights.add(
                                                    HighlightRectSpec(
                                                        leftNorm = min(s.x, e.x),
                                                        topNorm = min(s.y, e.y),
                                                        rightNorm = max(s.x, e.x),
                                                        bottomNorm = max(s.y, e.y)
                                                    )
                                                )
                                            }
                                            activeHighlightStart = null
                                            activeHighlightEnd = null
                                        }
                                    )
                                }
                                EditorMode.DRAW -> Modifier.pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            activeStrokePoints = listOf(
                                                Offset((start.x / w).coerceIn(0f, 1f), (start.y / h).coerceIn(0f, 1f))
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            activeStrokePoints = activeStrokePoints + Offset(
                                                (change.position.x / w).coerceIn(0f, 1f),
                                                (change.position.y / h).coerceIn(0f, 1f)
                                            )
                                        },
                                        onDragEnd = {
                                            if (activeStrokePoints.size >= 2) {
                                                strokes.add(FreehandStrokeSpec(activeStrokePoints))
                                            }
                                            activeStrokePoints = emptyList()
                                        }
                                    )
                                }
                            }
                        )
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${currentPage + 1}",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Live annotation preview overlay
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        highlights.forEach { hl ->
                            drawRect(
                                color = Color(hl.colorInt),
                                topLeft = Offset(hl.leftNorm * w, hl.topNorm * h),
                                size = Size((hl.rightNorm - hl.leftNorm) * w, (hl.bottomNorm - hl.topNorm) * h)
                            )
                        }
                        val hs = activeHighlightStart
                        val he = activeHighlightEnd
                        if (hs != null && he != null) {
                            drawRect(
                                color = Color(0x66FACC15),
                                topLeft = Offset(min(hs.x, he.x) * w, min(hs.y, he.y) * h),
                                size = Size(kotlin.math.abs(he.x - hs.x) * w, kotlin.math.abs(he.y - hs.y) * h)
                            )
                        }

                        (strokes + listOfNotNull(activeStrokePoints.takeIf { it.size >= 2 }?.let { FreehandStrokeSpec(it) })).forEach { st ->
                            val path = Path()
                            st.pointsNorm.forEachIndexed { i, pt ->
                                val px = pt.x * w
                                val py = pt.y * h
                                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            drawPath(
                                path,
                                color = Color(st.colorInt),
                                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    // Text preview markers
                    textOverlays.forEach { t ->
                        Text(
                            text = t.text,
                            color = Color(t.colorInt),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(
                                start = (t.normX * 260).dp,
                                top = (t.normY * 420).dp
                            )
                        )
                    }

                    // Signature placement preview
                    val sigBmp = signatureBitmap
                    val sigPos = signatureCenterNorm
                    if (sigBmp != null && sigPos != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                bitmap = sigBmp.asImageBitmap(),
                                contentDescription = "Signature preview",
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(
                                        start = ((sigPos.x - 0.16f).coerceAtLeast(0f) * 280).dp,
                                        top = ((sigPos.y - 0.06f).coerceAtLeast(0f) * 440).dp
                                    )
                                    .size(110.dp, 54.dp)
                            )
                        }
                    }
                }
            }

            if (mode != EditorMode.VIEW && !needsPassword) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    val hint = when (mode) {
                        EditorMode.ADD_TEXT -> "Tap anywhere on the page to place text"
                        EditorMode.SIGNATURE -> if (signatureBitmap == null) "Draw your signature" else "Tap page to place signature"
                        EditorMode.HIGHLIGHT -> "Drag diagonally to highlight a region"
                        EditorMode.DRAW -> "Draw freely with your finger"
                        EditorMode.VIEW -> ""
                    }
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonBlue,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Page Stepper + Undo Edits
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { if (currentPage > 0) currentPage-- },
                enabled = currentPage > 0 && !hasPendingEdits
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                Text("Prev")
            }

            if (hasPendingEdits) {
                TextButton(onClick = {
                    textOverlays.clear()
                    highlights.clear()
                    strokes.clear()
                    signatureCenterNorm = null
                }) {
                    Icon(Icons.Default.Clear, contentDescription = null, tint = SoftPink)
                    Spacer(Modifier.width(4.dp))
                    Text("Clear Edits", color = SoftPink)
                }
            } else {
                Text("${currentPage + 1} / $totalPages", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = { if (currentPage < totalPages - 1) currentPage++ },
                enabled = currentPage < totalPages - 1 && !hasPendingEdits
            ) {
                Text("Next")
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }

    // Add Text Dialog
    pendingTextTapNorm?.let { norm ->
        var textInput by remember { mutableStateOf("") }
        var colorChoice by remember { mutableIntStateOf(AndroidColor.rgb(25, 20, 60)) }
        AlertDialog(
            onDismissRequest = { pendingTextTapNorm = null },
            title = { Text("Add Text to PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        label = { Text("Text content") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Dark" to AndroidColor.rgb(25, 20, 60),
                            "Purple" to AndroidColor.rgb(124, 58, 237),
                            "Blue" to AndroidColor.rgb(2, 132, 199),
                            "Pink" to AndroidColor.rgb(219, 39, 119)
                        ).forEach { (label, col) ->
                            FilterChip(
                                selected = colorChoice == col,
                                onClick = { colorChoice = col },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (textInput.isNotBlank()) {
                        textOverlays.add(TextOverlaySpec(textInput.trim(), norm.x, norm.y, 16f, colorChoice))
                    }
                    pendingTextTapNorm = null
                }) { Text("Place Text") }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextTapNorm = null }) { Text("Cancel") }
            }
        )
    }

    // Handwritten Signature Pad Dialog
    if (showSignaturePad) {
        SignaturePadDialog(
            onDismiss = { showSignaturePad = false },
            onSaveSignature = { bmp ->
                signatureBitmap = bmp
                if (signatureCenterNorm == null) {
                    signatureCenterNorm = Offset(0.5f, 0.78f)
                }
                showSignaturePad = false
            }
        )
    }

    // Save Annotated PDF Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Annotated PDF") },
            text = { Text("Save annotations onto a new copy or overwrite the current PDF?") },
            confirmButton = {
                GradientPillButton(
                    text = "Save as Copy",
                    onClick = {
                        showSaveDialog = false
                        onCommitAnnotations(
                            currentPage,
                            textOverlays.toList(),
                            signatureBitmap,
                            signatureCenterNorm,
                            highlights.toList(),
                            strokes.toList(),
                            true
                        )
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    onCommitAnnotations(
                        currentPage,
                        textOverlays.toList(),
                        signatureBitmap,
                        signatureCenterNorm,
                        highlights.toList(),
                        strokes.toList(),
                        false
                    )
                }) { Text("Overwrite") }
            }
        )
    }
}

@Composable
private fun EditorModeChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val ext = LocalPdflyColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ElectricPurple else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(1.dp, ext.neonBlue) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onSaveSignature: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padSize by remember { mutableStateOf(IntSize(600, 300)) }
    var inkColor by remember { mutableStateOf(Color(0xFF140F2D)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Draw Handwritten Signature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Ink Black" to Color(0xFF140F2D),
                        "Royal Blue" to Color(0xFF1D4ED8),
                        "Violet" to Color(0xFF7C3AED)
                    ).forEach { (label, col) ->
                        FilterChip(
                            selected = inkColor == col,
                            onClick = { inkColor = col },
                            label = { Text(label) }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start -> currentStroke = listOf(start) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size >= 2) strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        (strokes + listOf(currentStroke)).forEach { pts ->
                            if (pts.size >= 2) {
                                val path = Path()
                                pts.forEachIndexed { idx, p ->
                                    if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                                }
                                drawPath(
                                    path,
                                    color = inkColor,
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                    if (strokes.isEmpty() && currentStroke.isEmpty()) {
                        Text(
                            "Sign inside this box",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    strokes.clear()
                    currentStroke = emptyList()
                }) { Text("Clear") }
                GradientPillButton(
                    text = "Use Signature",
                    enabled = strokes.isNotEmpty(),
                    onClick = {
                        val w = padSize.width.coerceAtLeast(400)
                        val h = padSize.height.coerceAtLeast(200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val c = AndroidCanvas(bmp)
                        val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            color = inkColor.toArgb()
                            style = AndroidPaint.Style.STROKE
                            strokeWidth = 8f
                            strokeCap = AndroidPaint.Cap.ROUND
                            strokeJoin = AndroidPaint.Join.ROUND
                        }
                        strokes.forEach { pts ->
                            if (pts.size >= 2) {
                                val path = AndroidPath()
                                pts.forEachIndexed { i, pt ->
                                    if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                                }
                                c.drawPath(path, p)
                            }
                        }
                        onSaveSignature(bmp)
                    },
                    modifier = Modifier.testTag("confirm_signature_button")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
