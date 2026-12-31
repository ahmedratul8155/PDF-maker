package com.example.ui.screens

import android.graphics.PointF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.FolderEntity
import com.example.data.local.UserSettings
import com.example.data.model.PageMarginOption
import com.example.data.model.PageOrientation
import com.example.data.model.PageSizeOption
import com.example.data.model.PdfExportConfig
import com.example.data.model.QuadCorners
import com.example.data.model.ScanFilter
import com.example.data.model.ScannedPage
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmptyVaultState
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GradientPillButton
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.SoftPink
import java.io.File
import kotlin.math.hypot

@Composable
fun ScanReviewExportScreen(
    pages: List<ScannedPage>,
    folders: List<FolderEntity>,
    settings: UserSettings,
    onBack: () -> Unit,
    onAddCameraScan: () -> Unit,
    onAddGalleryPhotos: () -> Unit,
    onUpdatePage: (pageId: String, corners: QuadCorners?, rotationDelta: Int, filter: ScanFilter?) -> Unit,
    onApplyFilterToAll: (ScanFilter) -> Unit,
    onMovePage: (from: Int, to: Int) -> Unit,
    onDeletePage: (pageId: String) -> Unit,
    onExportPdf: (PdfExportConfig, shareAfterSave: Boolean) -> Unit
) {
    val ext = LocalPdflyColors.current
    var selectedIdx by remember(pages.size) { mutableIntStateOf(0.coerceAtMost((pages.size - 1).coerceAtLeast(0))) }
    var isCropMode by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    val currentPage = pages.getOrNull(selectedIdx)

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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Scan & Image Studio", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${pages.size} page(s) ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.neonBlue
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onAddCameraScan) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = "Scan another page", tint = ext.neonBlue)
                }
                IconButton(onClick = onAddGalleryPhotos) {
                    Icon(Icons.Default.Collections, contentDescription = "Add gallery photos", tint = ext.softPink)
                }
            }
        }

        if (currentPage == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EmptyVaultState(
                        title = "No Pages in Studio",
                        subtitle = "Capture pages with the camera or pick images from your gallery to assemble a PDF.",
                        actionLabel = "Open Camera Scanner",
                        onAction = onAddCameraScan
                    )
                    OutlinedButton(
                        onClick = onAddGalleryPhotos,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Collections, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Photos from Gallery / Files")
                    }
                }
            }
            return
        }

        // Main Preview / Manual Crop Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            if (isCropMode) {
                ManualCropEditor(
                    rawImagePath = currentPage.rawImagePath,
                    initialCorners = currentPage.corners,
                    onApplyCrop = { newCorners ->
                        onUpdatePage(currentPage.id, newCorners, 0, null)
                        isCropMode = false
                    },
                    onCancel = { isCropMode = false }
                )
            } else {
                AsyncImage(
                    model = File(currentPage.processedImagePath),
                    contentDescription = "Page ${selectedIdx + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Page ${selectedIdx + 1} / ${pages.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Page Strip & Reorder / Delete Controls
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                val isSelected = idx == selectedIdx
                Surface(
                    onClick = { selectedIdx = idx },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) ext.neonBlue else ext.glassBorder
                    ),
                    modifier = Modifier.size(64.dp, 82.dp)
                ) {
                    Box {
                        AsyncImage(
                            model = File(page.processedImagePath),
                            contentDescription = "Thumbnail ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = if (isSelected) ElectricPurple else Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(bottomEnd = 8.dp)
                        ) {
                            Text(
                                "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Filter Chips + Apply-to-All + Edit Action Row
        if (!isCropMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(ScanFilter.entries) { _, filter ->
                        val active = currentPage.filter == filter
                        FilterChip(
                            selected = active,
                            onClick = { onUpdatePage(currentPage.id, null, 0, filter) },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple.copy(alpha = 0.25f),
                                selectedLabelColor = ext.neonBlue
                            )
                        )
                    }
                }
                if (pages.size > 1) {
                    TextButton(onClick = { onApplyFilterToAll(currentPage.filter) }) {
                        Text("Apply All", style = MaterialTheme.typography.labelSmall, color = ext.neonBlue)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedIdx > 0) {
                            onMovePage(selectedIdx, selectedIdx - 1)
                            selectedIdx--
                        }
                    },
                    enabled = selectedIdx > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move page left")
                }
                IconButton(
                    onClick = {
                        if (selectedIdx < pages.lastIndex) {
                            onMovePage(selectedIdx, selectedIdx + 1)
                            selectedIdx++
                        }
                    },
                    enabled = selectedIdx < pages.lastIndex
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move page right")
                }
                IconButton(onClick = { isCropMode = true }) {
                    Icon(Icons.Default.Crop, contentDescription = "Manual Crop", tint = ext.neonBlue)
                }
                IconButton(onClick = { onUpdatePage(currentPage.id, null, 90, null) }) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate 90°")
                }
                IconButton(onClick = {
                    onDeletePage(currentPage.id)
                    if (selectedIdx >= pages.size - 1) {
                        selectedIdx = (pages.size - 2).coerceAtLeast(0)
                    }
                }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove page", tint = SoftPink)
                }
            }

            // Export CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GradientPillButton(
                    text = "Export PDF (${pages.size} pg)",
                    onClick = { showExportDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_pdf_open_dialog_button"),
                    leadingIcon = {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White)
                    }
                )
            }
        }
    }

    if (showExportDialog) {
        PdfExportDialog(
            defaultPageSize = settings.defaultPageSize,
            defaultQuality = settings.defaultQuality,
            folders = folders,
            onDismiss = { showExportDialog = false },
            onConfirmExport = { config, share ->
                showExportDialog = false
                onExportPdf(config, share)
            }
        )
    }
}

@Composable
private fun ManualCropEditor(
    rawImagePath: String,
    initialCorners: QuadCorners,
    onApplyCrop: (QuadCorners) -> Unit,
    onCancel: () -> Unit
) {
    var corners by remember(initialCorners) { mutableStateOf(initialCorners) }
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var activeHandle by remember { mutableIntStateOf(-1) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { boxSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val w = boxSize.width.toFloat().coerceAtLeast(1f)
                            val h = boxSize.height.toFloat().coerceAtLeast(1f)
                            val pts = corners.toOrderedList().map { Offset(it.x * w, it.y * h) }
                            var bestIdx = -1
                            var bestDist = Float.MAX_VALUE
                            pts.forEachIndexed { i, pt ->
                                val d = hypot(pt.x - start.x, pt.y - start.y)
                                if (d < 120f && d < bestDist) {
                                    bestDist = d
                                    bestIdx = i
                                }
                            }
                            activeHandle = bestIdx
                        },
                        onDragEnd = { activeHandle = -1 },
                        onDragCancel = { activeHandle = -1 },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val idx = activeHandle
                            if (idx !in 0..3) return@detectDragGestures
                            val w = boxSize.width.toFloat().coerceAtLeast(1f)
                            val h = boxSize.height.toFloat().coerceAtLeast(1f)
                            val dx = dragAmount.x / w
                            val dy = dragAmount.y / h
                            val list = corners.toOrderedList().toMutableList()
                            val cur = list[idx]
                            list[idx] = PointF(
                                (cur.x + dx).coerceIn(0.02f, 0.98f),
                                (cur.y + dy).coerceIn(0.02f, 0.98f)
                            )
                            corners = QuadCorners(list[0], list[1], list[2], list[3])
                        }
                    )
                }
        ) {
            AsyncImage(
                model = File(rawImagePath),
                contentDescription = "Crop raw image",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pts = corners.toOrderedList().map { Offset(it.x * w, it.y * h) }
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    lineTo(pts[1].x, pts[1].y)
                    lineTo(pts[2].x, pts[2].y)
                    lineTo(pts[3].x, pts[3].y)
                    close()
                }
                drawPath(path, color = NeonBlue.copy(alpha = 0.16f))
                drawPath(
                    path,
                    brush = Brush.linearGradient(listOf(ElectricViolet, NeonBlue)),
                    style = Stroke(width = 5f)
                )
                pts.forEach { pt ->
                    drawCircle(color = ElectricPurple, radius = 20f, center = pt)
                    drawCircle(color = Color.White, radius = 10f, center = pt)
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onCancel) {
                Text("Cancel", color = Color.White)
            }
            TextButton(onClick = {
                corners = QuadCorners(
                    PointF(0.02f, 0.02f),
                    PointF(0.98f, 0.02f),
                    PointF(0.98f, 0.98f),
                    PointF(0.02f, 0.98f)
                )
            }) {
                Text("Full Frame", color = NeonBlue)
            }
            GradientPillButton(
                text = "Apply Crop",
                onClick = { onApplyCrop(corners) },
                leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, tint = Color.White) }
            )
        }
    }
}

@Composable
fun PdfExportDialog(
    defaultPageSize: PageSizeOption,
    defaultQuality: Int,
    folders: List<FolderEntity>,
    onDismiss: () -> Unit,
    onConfirmExport: (PdfExportConfig, shareAfterSave: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("PDFLY_Scan_${System.currentTimeMillis() / 1000}") }
    var pageSize by remember { mutableStateOf(defaultPageSize) }
    var orientation by remember { mutableStateOf(PageOrientation.PORTRAIT) }
    var margin by remember { mutableStateOf(PageMarginOption.NARROW) }
    var quality by remember { mutableIntStateOf(defaultQuality) }
    var selectedFolder by remember { mutableStateOf(folders.firstOrNull()?.name ?: "General") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export PDF Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("PDF File Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Page Size", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageSizeOption.entries.forEach { opt ->
                        FilterChip(
                            selected = pageSize == opt,
                            onClick = { pageSize = opt },
                            label = { Text(opt.label) }
                        )
                    }
                }

                Text("Orientation", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageOrientation.entries.forEach { opt ->
                        FilterChip(
                            selected = orientation == opt,
                            onClick = { orientation = opt },
                            label = { Text(opt.label) }
                        )
                    }
                }

                Text("Margins", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(PageMarginOption.entries) { _, opt ->
                        FilterChip(
                            selected = margin == opt,
                            onClick = { margin = opt },
                            label = { Text(opt.label) }
                        )
                    }
                }

                Text("Image Quality: $quality%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = quality.toFloat(),
                    onValueChange = { quality = it.toInt() },
                    valueRange = 40f..100f,
                    colors = SliderDefaults.colors(thumbColor = NeonBlue, activeTrackColor = ElectricPurple)
                )

                Text("Save to Folder", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(folders) { _, f ->
                        FilterChip(
                            selected = selectedFolder == f.name,
                            onClick = { selectedFolder = f.name },
                            label = { Text(f.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    onConfirmExport(
                        PdfExportConfig(name, selectedFolder, pageSize, orientation, margin, quality),
                        true
                    )
                }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save & Share")
                }
                GradientPillButton(
                    text = "Save PDF",
                    onClick = {
                        onConfirmExport(
                            PdfExportConfig(name, selectedFolder, pageSize, orientation, margin, quality),
                            false
                        )
                    },
                    modifier = Modifier.testTag("confirm_save_pdf_button")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
