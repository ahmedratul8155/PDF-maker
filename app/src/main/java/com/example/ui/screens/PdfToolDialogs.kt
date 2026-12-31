package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DocumentEntity
import com.example.data.model.PdfToolType
import com.example.services.PdfProcessor
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GradientPillButton
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.SoftPink
import com.example.ui.viewmodel.PdflyViewModel
import com.example.ui.viewmodel.formatBytes
import java.io.File

@Composable
fun PdfToolWorkspaceDialog(
    tool: PdfToolType,
    documents: List<DocumentEntity>,
    viewModel: PdflyViewModel,
    onDismiss: () -> Unit,
    onOpenEditor: (DocumentEntity, EditorMode) -> Unit,
    onImportPdfFallback: () -> Unit
) {
    val unlockedDocs = remember(documents) { documents.filter { !it.isPasswordProtected } }
    val lockedDocs = remember(documents) { documents.filter { it.isPasswordProtected } }

    when (tool) {
        PdfToolType.MERGE -> MergeToolDialog(
            unlockedDocs = unlockedDocs,
            onDismiss = onDismiss,
            onImportMore = onImportPdfFallback,
            onConfirm = { chosen, name ->
                viewModel.mergeDocuments(chosen, name) { onDismiss() }
            }
        )

        PdfToolType.SPLIT -> SingleDocPickerStep(
            title = "Split PDF",
            emptyMessage = "You need an unlocked PDF with at least 2 pages to split.",
            docs = unlockedDocs.filter { it.pageCount >= 2 },
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            var splitAfter by remember { mutableIntStateOf((doc.pageCount / 2).coerceAtLeast(1)) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Split \"${doc.title}\" (${doc.pageCount} pages)", style = MaterialTheme.typography.titleSmall)
                Text("Part 1: Pages 1–$splitAfter  •  Part 2: Pages ${splitAfter + 1}–${doc.pageCount}")
                Slider(
                    value = splitAfter.toFloat(),
                    onValueChange = { splitAfter = it.toInt().coerceIn(1, doc.pageCount - 1) },
                    valueRange = 1f..(doc.pageCount - 1).toFloat(),
                    steps = (doc.pageCount - 3).coerceAtLeast(0),
                    colors = SliderDefaults.colors(thumbColor = NeonBlue, activeTrackColor = ElectricPurple)
                )
                GradientPillButton(
                    text = "Split Into 2 PDFs",
                    onClick = { viewModel.splitDocument(doc, splitAfter) { onDismiss() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        PdfToolType.COMPRESS -> SingleDocPickerStep(
            title = "Compress PDF",
            emptyMessage = "Add or scan an unlocked PDF first to compress it.",
            docs = unlockedDocs,
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            var quality by remember { mutableIntStateOf(65) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Original size: ${formatBytes(doc.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                Text("Target Quality: $quality% (${if (quality <= 50) "Max Compression" else "Balanced"})")
                Slider(
                    value = quality.toFloat(),
                    onValueChange = { quality = it.toInt() },
                    valueRange = 35f..85f,
                    colors = SliderDefaults.colors(thumbColor = NeonBlue, activeTrackColor = ElectricPurple)
                )
                GradientPillButton(
                    text = "Compress PDF",
                    onClick = { viewModel.compressDocument(doc, quality) { onDismiss() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        PdfToolType.ROTATE -> SingleDocPickerStep(
            title = "Rotate PDF",
            emptyMessage = "Add or scan an unlocked PDF first to rotate pages.",
            docs = unlockedDocs,
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            RotatePagesWorkspace(
                doc = doc,
                pdfProcessor = viewModel.pdfProcessor,
                onApply = { map -> viewModel.rotateDocumentPages(doc, map, overwrite = false) { onDismiss() } }
            )
        }

        PdfToolType.REORDER, PdfToolType.DELETE_PAGES, PdfToolType.EXTRACT_PAGES -> SingleDocPickerStep(
            title = tool.title,
            emptyMessage = "Add or scan an unlocked PDF first.",
            docs = unlockedDocs,
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            PageStructureWorkspace(
                tool = tool,
                doc = doc,
                pdfProcessor = viewModel.pdfProcessor,
                onApply = { indices, suffix ->
                    viewModel.rebuildDocumentPages(doc, indices, suffix) { onDismiss() }
                }
            )
        }

        PdfToolType.ADD_TEXT, PdfToolType.ADD_SIGNATURE, PdfToolType.HIGHLIGHT_TEXT, PdfToolType.DRAW_ANNOTATE -> {
            val targetMode = when (tool) {
                PdfToolType.ADD_TEXT -> EditorMode.ADD_TEXT
                PdfToolType.ADD_SIGNATURE -> EditorMode.SIGNATURE
                PdfToolType.HIGHLIGHT_TEXT -> EditorMode.HIGHLIGHT
                else -> EditorMode.DRAW
            }
            SingleDocPickerStep(
                title = tool.title,
                emptyMessage = "Add or scan an unlocked PDF first to annotate.",
                docs = unlockedDocs,
                onDismiss = onDismiss,
                onImportPdf = onImportPdfFallback
            ) { doc ->
                LaunchedEffect(doc) {
                    onDismiss()
                    onOpenEditor(doc, targetMode)
                }
            }
        }

        PdfToolType.PROTECT_PDF -> SingleDocPickerStep(
            title = "Password Protect PDF",
            emptyMessage = "Add or scan an unlocked PDF to encrypt it.",
            docs = unlockedDocs,
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            var pass by remember { mutableStateOf("") }
            var confirm by remember { mutableStateOf("") }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Encrypt \"${doc.title}.pdf\" with AES-128", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                GradientPillButton(
                    text = "Lock PDF",
                    enabled = pass.isNotBlank() && pass == confirm,
                    onClick = { viewModel.protectDocument(doc, pass) { onDismiss() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        PdfToolType.UNLOCK_PDF -> SingleDocPickerStep(
            title = "Unlock PDF",
            emptyMessage = "No password-locked PDFs in your vault. Import a locked PDF or lock one first.",
            docs = lockedDocs,
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            var pass by remember { mutableStateOf("") }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter the current password for \"${doc.title}.pdf\"", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Known Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                GradientPillButton(
                    text = "Create Unlocked Copy",
                    enabled = pass.isNotBlank(),
                    onClick = { viewModel.unlockDocument(doc, pass) { onDismiss() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        PdfToolType.PDF_TO_IMAGES -> SingleDocPickerStep(
            title = "PDF to Images",
            emptyMessage = "Add or scan an unlocked PDF first to export pages as images.",
            docs = unlockedDocs,
            onDismiss = onDismiss,
            onImportPdf = onImportPdfFallback
        ) { doc ->
            var asPng by remember { mutableStateOf(true) }
            var saveToGallery by remember { mutableStateOf(true) }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Export all ${doc.pageCount} page(s) of \"${doc.title}\"", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = asPng, onClick = { asPng = true }, label = { Text("PNG (Lossless)") })
                    FilterChip(selected = !asPng, onClick = { asPng = false }, label = { Text("JPG (Compact)") })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Save to Gallery (Pictures/PDFLY)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = saveToGallery, onCheckedChange = { saveToGallery = it })
                }
                GradientPillButton(
                    text = "Export ${doc.pageCount} Image(s)",
                    onClick = {
                        viewModel.exportPdfToImages(doc, asPng, saveToGallery) { onDismiss() }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        PdfToolType.IMAGE_TO_PDF -> Unit
    }
}

@Composable
private fun MergeToolDialog(
    unlockedDocs: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onImportMore: () -> Unit,
    onConfirm: (List<DocumentEntity>, String) -> Unit
) {
    val selected = remember { mutableStateListOf<DocumentEntity>() }
    var outName by remember { mutableStateOf("Merged_PDFLY_${System.currentTimeMillis() / 1000}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Merge PDFs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (unlockedDocs.size < 2) {
                    Text("You need at least 2 unlocked PDFs in your vault to merge.")
                    TextButton(onClick = { onDismiss(); onImportMore() }) { Text("Import PDF from Files") }
                } else {
                    OutlinedTextField(
                        value = outName,
                        onValueChange = { outName = it },
                        label = { Text("Merged Output Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Tap PDFs in merge order (${selected.size} selected):", style = MaterialTheme.typography.labelMedium)
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(unlockedDocs, key = { it.id }) { doc ->
                            val orderIdx = selected.indexOf(doc)
                            Surface(
                                onClick = {
                                    if (orderIdx >= 0) selected.remove(doc) else selected.add(doc)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (orderIdx >= 0) BorderStroke(1.5.dp, NeonBlue) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${doc.pageCount} pg • ${formatBytes(doc.sizeBytes)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (orderIdx >= 0) {
                                        Surface(shape = RoundedCornerShape(10.dp), color = ElectricPurple) {
                                            Text(
                                                "#${orderIdx + 1}",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else {
                                        Icon(Icons.Default.RadioButtonUnchecked, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (unlockedDocs.size >= 2) {
                GradientPillButton(
                    text = "Merge (${selected.size})",
                    enabled = selected.size >= 2,
                    onClick = { onConfirm(selected.toList(), outName) }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SingleDocPickerStep(
    title: String,
    emptyMessage: String,
    docs: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onImportPdf: () -> Unit,
    workspaceContent: @Composable (DocumentEntity) -> Unit
) {
    var chosenDoc by remember { mutableStateOf<DocumentEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (chosenDoc == null) {
                if (docs.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(emptyMessage, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onDismiss(); onImportPdf() }) {
                            Text("Import PDF from Android Files")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(docs, key = { it.id }) { doc ->
                            Surface(
                                onClick = { chosenDoc = doc },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (doc.isPasswordProtected) Icons.Default.Lock else Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (doc.isPasswordProtected) SoftPink else NeonBlue
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${doc.pageCount} pg • ${formatBytes(doc.sizeBytes)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                workspaceContent(chosenDoc!!)
            }
        },
        confirmButton = {},
        dismissButton = {
            Row {
                if (chosenDoc != null) {
                    TextButton(onClick = { chosenDoc = null }) { Text("Change PDF") }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun RotatePagesWorkspace(
    doc: DocumentEntity,
    pdfProcessor: PdfProcessor,
    onApply: (Map<Int, Int>) -> Unit
) {
    val rotations = remember { mutableStateMapOf<Int, Int>() }
    val thumbs = remember { mutableStateMapOf<Int, Bitmap>() }

    LaunchedEffect(doc.id) {
        val file = File(doc.filePath)
        for (i in 0 until doc.pageCount.coerceAtMost(24)) {
            pdfProcessor.renderPdfPageBitmap(file, i, 240)?.let { thumbs[i] = it }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = {
            for (i in 0 until doc.pageCount) {
                rotations[i] = ((rotations[i] ?: 0) + 90) % 360
            }
        }) {
            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Rotate All Pages +90°")
        }

        LazyColumn(
            modifier = Modifier.heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(doc.pageCount) { idx ->
                val deg = rotations[idx] ?: 0
                Surface(
                    onClick = { rotations[idx] = (deg + 90) % 360 },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val bmp = thumbs[idx]
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp, 48.dp).clip(RoundedCornerShape(6.dp))
                                )
                            } else {
                                Box(Modifier.size(36.dp, 48.dp).background(Color.Gray.copy(alpha = 0.2f)))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("Page ${idx + 1}", style = MaterialTheme.typography.titleSmall)
                        }
                        Text("+${deg}°", style = MaterialTheme.typography.labelMedium, color = NeonBlue)
                    }
                }
            }
        }

        GradientPillButton(
            text = "Save Rotated PDF",
            onClick = { onApply(rotations.toMap()) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PageStructureWorkspace(
    tool: PdfToolType,
    doc: DocumentEntity,
    pdfProcessor: PdfProcessor,
    onApply: (orderedIndices: List<Int>, suffix: String) -> Unit
) {
    val pageIndices = remember(doc.id) { mutableStateListOf<Int>().apply { addAll(0 until doc.pageCount) } }
    val selectedSet = remember { mutableStateListOf<Int>() }
    val thumbs = remember { mutableStateMapOf<Int, Bitmap>() }
    var loadingThumbs by remember { mutableStateOf(true) }

    LaunchedEffect(doc.id) {
        val file = File(doc.filePath)
        for (i in 0 until doc.pageCount.coerceAtMost(30)) {
            pdfProcessor.renderPdfPageBitmap(file, i, 220)?.let { thumbs[i] = it }
        }
        loadingThumbs = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (loadingThumbs) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Rendering page previews...", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(
            text = when (tool) {
                PdfToolType.REORDER -> "Use arrows to reorder pages:"
                PdfToolType.DELETE_PAGES -> "Check pages to DELETE:"
                else -> "Check pages to EXTRACT into new PDF:"
            },
            style = MaterialTheme.typography.labelMedium
        )
        LazyColumn(
            modifier = Modifier.heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(pageIndices) { listPos, origIdx ->
                val isChecked = origIdx in selectedSet
                Surface(
                    onClick = {
                        if (tool != PdfToolType.REORDER) {
                            if (isChecked) selectedSet.remove(origIdx) else selectedSet.add(origIdx)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val bmp = thumbs[origIdx]
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(34.dp, 46.dp).clip(RoundedCornerShape(6.dp))
                                )
                            } else {
                                Box(Modifier.size(34.dp, 46.dp).background(Color.Gray.copy(alpha = 0.2f)))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("Page ${origIdx + 1}", style = MaterialTheme.typography.titleSmall)
                        }

                        if (tool == PdfToolType.REORDER) {
                            Row {
                                IconButton(
                                    enabled = listPos > 0,
                                    onClick = {
                                        val item = pageIndices.removeAt(listPos)
                                        pageIndices.add(listPos - 1, item)
                                    }
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                IconButton(
                                    enabled = listPos < pageIndices.lastIndex,
                                    onClick = {
                                        val item = pageIndices.removeAt(listPos)
                                        pageIndices.add(listPos + 1, item)
                                    }
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                            }
                        } else {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) selectedSet.add(origIdx) else selectedSet.remove(origIdx)
                                }
                            )
                        }
                    }
                }
            }
        }

        val canApply = when (tool) {
            PdfToolType.REORDER -> true
            PdfToolType.DELETE_PAGES -> selectedSet.isNotEmpty() && selectedSet.size < doc.pageCount
            PdfToolType.EXTRACT_PAGES -> selectedSet.isNotEmpty()
            else -> false
        }

        GradientPillButton(
            text = when (tool) {
                PdfToolType.REORDER -> "Save Reordered PDF"
                PdfToolType.DELETE_PAGES -> "Delete ${selectedSet.size} Page(s)"
                else -> "Extract ${selectedSet.size} Page(s)"
            },
            enabled = canApply,
            onClick = {
                when (tool) {
                    PdfToolType.REORDER -> onApply(pageIndices.toList(), "reordered")
                    PdfToolType.DELETE_PAGES -> {
                        val remaining = (0 until doc.pageCount).filterNot { it in selectedSet }
                        onApply(remaining, "trimmed")
                    }
                    PdfToolType.EXTRACT_PAGES -> {
                        val extracted = selectedSet.sorted()
                        onApply(extracted, "extracted")
                    }
                    else -> Unit
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
