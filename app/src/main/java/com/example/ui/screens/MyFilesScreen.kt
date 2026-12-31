package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DocumentEntity
import com.example.data.local.FolderEntity
import com.example.data.model.SortOrder
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EmptyVaultState
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.NeonBadge
import com.example.ui.theme.SoftPink
import com.example.ui.viewmodel.formatBytes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MyFilesScreen(
    documents: List<DocumentEntity>,
    folders: List<FolderEntity>,
    searchQuery: String,
    selectedFolder: String?,
    sortOrder: SortOrder,
    blurThumbnails: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onCreateFolder: (String) -> Unit,
    onOpenDocument: (DocumentEntity) -> Unit,
    onToggleFavorite: (DocumentEntity) -> Unit,
    onRenameDocument: (DocumentEntity, String) -> Unit,
    onMoveToFolder: (DocumentEntity, String) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    onShareDocument: (DocumentEntity) -> Unit,
    onImportPdf: () -> Unit,
    onScanDocument: () -> Unit
) {
    val ext = LocalPdflyColors.current
    var activeTab by remember { mutableIntStateOf(0) } // 0: All PDFs, 1: Recent, 2: Favorites
    var showSortMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var docForRename by remember { mutableStateOf<DocumentEntity?>(null) }
    var docForMove by remember { mutableStateOf<DocumentEntity?>(null) }
    var docForDetails by remember { mutableStateOf<DocumentEntity?>(null) }
    var docForDelete by remember { mutableStateOf<DocumentEntity?>(null) }

    val displayedDocs = remember(documents, activeTab) {
        when (activeTab) {
            1 -> documents.sortedByDescending { it.updatedAt }.take(12)
            2 -> documents.filter { it.isFavorite }
            else -> documents
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        // Header + Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("My Files", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${displayedDocs.size} document(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.neonBlue
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { showNewFolderDialog = true },
                    modifier = Modifier.testTag("files_new_folder_button")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "Create folder", tint = ext.neonBlue)
                }
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.testTag("files_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort files")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (order == sortOrder) "✓ ${order.label}" else order.label)
                                },
                                onClick = {
                                    onSortChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                Surface(
                    onClick = onImportPdf,
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricPurple,
                    modifier = Modifier.testTag("files_import_pdf_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Import PDF", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search PDFs by name...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("files_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Filter Tabs: All / Recent / Favorites
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All PDFs", "Recent", "Favorites").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricPurple.copy(alpha = 0.25f),
                        selectedLabelColor = ext.neonBlue
                    )
                )
            }
        }

        // Folder Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedFolder == null,
                    onClick = { onSelectFolder(null) },
                    label = { Text("All Folders") }
                )
            }
            items(folders, key = { it.name }) { folder ->
                FilterChip(
                    selected = selectedFolder == folder.name,
                    onClick = {
                        onSelectFolder(if (selectedFolder == folder.name) null else folder.name)
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = Color(folder.accentHex),
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(folder.name) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (displayedDocs.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyVaultState(
                    title = if (activeTab == 2) "No Favorite PDFs Yet" else "No Documents Found",
                    subtitle = if (activeTab == 2) {
                        "Tap the heart on any PDF to pin it here for quick access."
                    } else {
                        "Scan a paper document or import a PDF from Android Files."
                    },
                    actionLabel = "Scan Document",
                    onAction = onScanDocument
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(displayedDocs, key = { it.id }) { doc ->
                    DocumentLibraryRow(
                        doc = doc,
                        blurThumbnail = blurThumbnails,
                        onOpen = { onOpenDocument(doc) },
                        onToggleFavorite = { onToggleFavorite(doc) },
                        onShare = { onShareDocument(doc) },
                        onRename = { docForRename = doc },
                        onMove = { docForMove = doc },
                        onDetails = { docForDetails = doc },
                        onDelete = { docForDelete = doc }
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (folderName.isNotBlank()) onCreateFolder(folderName)
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    docForRename?.let { doc ->
        var newName by remember(doc) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { docForRename = null },
            title = { Text("Rename PDF") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New File Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameDocument(doc, newName)
                    docForRename = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { docForRename = null }) { Text("Cancel") }
            }
        )
    }

    docForMove?.let { doc ->
        AlertDialog(
            onDismissRequest = { docForMove = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    folders.forEach { folder ->
                        Surface(
                            onClick = {
                                onMoveToFolder(doc, folder.name)
                                docForMove = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (doc.folderName == folder.name) BorderStroke(1.dp, ext.neonBlue) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = Color(folder.accentHex))
                                Spacer(Modifier.width(12.dp))
                                Text(folder.name, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { docForMove = null }) { Text("Close") }
            }
        )
    }

    docForDetails?.let { doc ->
        val fmt = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { docForDetails = null },
            title = { Text("Document Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${doc.title}.pdf", style = MaterialTheme.typography.bodyMedium)
                    Text("Folder: ${doc.folderName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Pages: ${doc.pageCount}", style = MaterialTheme.typography.bodyMedium)
                    Text("Size: ${formatBytes(doc.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Origin: ${doc.sourceType}", style = MaterialTheme.typography.bodyMedium)
                    Text("Encrypted: ${if (doc.isPasswordProtected) "Yes (Password Locked)" else "No"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Created: ${fmt.format(Date(doc.createdAt))}", style = MaterialTheme.typography.bodySmall)
                    Text("Updated: ${fmt.format(Date(doc.updatedAt))}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { docForDetails = null }) { Text("Done") }
            }
        )
    }

    docForDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { docForDelete = null },
            title = { Text("Delete PDF?") },
            text = { Text("Permanently remove \"${doc.title}.pdf\" from your local PDFLY vault?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDocument(doc)
                    docForDelete = null
                }) { Text("Delete", color = SoftPink) }
            },
            dismissButton = {
                TextButton(onClick = { docForDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DocumentLibraryRow(
    doc: DocumentEntity,
    blurThumbnail: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalPdflyColors.current
    var menuOpen by remember { mutableStateOf(false) }

    GlassCard(
        onClick = onOpen,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp, 72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!doc.isPasswordProtected && doc.thumbnailPath != null && File(doc.thumbnailPath).exists()) {
                    AsyncImage(
                        model = File(doc.thumbnailPath),
                        contentDescription = doc.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (blurThumbnail) Modifier.blur(10.dp) else Modifier)
                    )
                } else {
                    Icon(
                        imageVector = if (doc.isPasswordProtected) Icons.Default.Lock else Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = if (doc.isPasswordProtected) ext.softPink else ext.electricPurple
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeonBadge(text = doc.folderName, color = ext.neonBlue)
                    if (doc.isPasswordProtected) {
                        NeonBadge(text = "Locked", color = ext.softPink)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${doc.pageCount} pg • ${formatBytes(doc.sizeBytes)} • ${doc.sourceType}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (doc.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (doc.isFavorite) SoftPink else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        text = { Text("Share PDF") },
                        onClick = { menuOpen = false; onShare() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        text = { Text("Rename") },
                        onClick = { menuOpen = false; onRename() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                        text = { Text("Move to Folder") },
                        onClick = { menuOpen = false; onMove() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        text = { Text("Details") },
                        onClick = { menuOpen = false; onDetails() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = SoftPink) },
                        text = { Text("Delete", color = SoftPink) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}
