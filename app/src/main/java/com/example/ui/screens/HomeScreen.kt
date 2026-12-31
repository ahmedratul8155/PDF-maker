package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DocumentEntity
import com.example.data.local.UserSettings
import com.example.data.model.PdfToolType
import com.example.data.model.StorageStats
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmptyVaultState
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonBadge
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.PdflyLogoMark
import com.example.ui.theme.SoftPink
import com.example.ui.viewmodel.formatBytes
import java.io.File
import java.util.Calendar

@Composable
fun HomeScreen(
    settings: UserSettings,
    recentDocs: List<DocumentEntity>,
    favoriteDocs: List<DocumentEntity>,
    storageStats: StorageStats,
    onScanClick: () -> Unit,
    onImportGalleryClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenTool: (PdfToolType) -> Unit,
    onOpenDocument: (DocumentEntity) -> Unit,
    onToggleFavorite: (DocumentEntity) -> Unit
) {
    val ext = LocalPdflyColors.current
    var showProfileDialog by remember { mutableStateOf(false) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header: Logo, Greeting, Profile & Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PdflyLogoMark()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { showProfileDialog = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_profile_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Edit profile name",
                                tint = ext.neonBlue
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Open settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "$greeting, ${settings.displayName}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Turn paper, receipts & photos into crisp PDFs in seconds.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Animated Hero Scan Document Card
        item {
            AnimatedScanHeroCard(onScanClick = onScanClick)
        }

        // Import from Gallery, Import PDF, & AI Studio
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickImportCard(
                    title = "Import Photos",
                    subtitle = "JPG, PNG, WEBP",
                    icon = Icons.Default.Collections,
                    accent = ext.neonBlue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_import_gallery_button"),
                    onClick = onImportGalleryClick
                )
                QuickImportCard(
                    title = "Import PDF",
                    subtitle = "From Android Files",
                    icon = Icons.Default.FileOpen,
                    accent = ext.softPink,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_import_pdf_button"),
                    onClick = onImportPdfClick
                )
            }
        }

        // AI Document Studio Banner
        item {
            GlassCard(
                onClick = onOpenAiStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_studio_card"),
                accentGradient = Brush.horizontalGradient(listOf(ElectricViolet, NeonBlue, SoftPink))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(ElectricPurple, SoftPink))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Document Studio",
                                tint = Color.White
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "AI Document Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                NeonBadge(text = "OCR + Chat", color = ext.neonBlue)
                            }
                            Text(
                                text = "Extract text offline, summarize & ask Doc Assistant",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = ext.neonBlue
                    )
                }
            }
        }

        // Quick Tools Grid
        item {
            Text(
                text = "Quick Tools",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            val quickTools = listOf(
                Triple(PdfToolType.MERGE, Icons.Default.MergeType, ElectricViolet),
                Triple(PdfToolType.COMPRESS, Icons.Default.Compress, NeonBlue),
                Triple(PdfToolType.ADD_SIGNATURE, Icons.Default.Draw, SoftPink),
                Triple(PdfToolType.PROTECT_PDF, Icons.Default.Lock, MintSuccess),
                Triple(PdfToolType.IMAGE_TO_PDF, Icons.Default.PictureAsPdf, ElectricPurple),
                Triple(PdfToolType.PDF_TO_IMAGES, Icons.Default.Collections, Color(0xFFFBBF24))
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickTools.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (tool, icon, color) ->
                            GlassCard(
                                onClick = { onOpenTool(tool) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_tool_${tool.name.lowercase()}"),
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(color.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = tool.title, tint = color, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = tool.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Documents
        item {
            Text(
                text = "Recent Documents",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            if (recentDocs.isEmpty()) {
                EmptyVaultState(
                    title = "Your PDF Vault Is Fresh",
                    subtitle = "Scan a document with your camera or import photos and PDFs to get started.",
                    actionLabel = "Scan Your First Doc",
                    onAction = onScanClick
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentDocs, key = { it.id }) { doc ->
                        RecentDocumentCard(
                            doc = doc,
                            blurThumbnail = settings.privacyBlurThumbnails,
                            onClick = { onOpenDocument(doc) },
                            onToggleFavorite = { onToggleFavorite(doc) }
                        )
                    }
                }
            }
        }

        // Favorites Section
        if (favoriteDocs.isNotEmpty()) {
            item {
                Text(
                    text = "Favorites",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    favoriteDocs.take(4).forEach { doc ->
                        FavoriteCompactRow(
                            doc = doc,
                            onClick = { onOpenDocument(doc) },
                            onToggleFavorite = { onToggleFavorite(doc) }
                        )
                    }
                }
            }
        }

        // Storage Usage Indicator
        item {
            StorageUsageCard(stats = storageStats)
        }
    }

    if (showProfileDialog) {
        var nameInput by remember { mutableStateOf(settings.displayName) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Your PDFLY Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Personalize your local workspace greeting. No account or cloud login required.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateDisplayName(nameInput)
                    showProfileDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AnimatedScanHeroCard(onScanClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "scan_beam")
    val beamProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    Surface(
        onClick = onScanClick,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            1.5.dp,
            Brush.linearGradient(listOf(ElectricViolet, NeonBlue, SoftPink))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(186.dp)
            .testTag("home_scan_hero_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_scan_hero),
                contentDescription = "Scan Document Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xEE0D0A22),
                                Color(0xBB161138),
                                Color(0x661C1447)
                            )
                        )
                    )
            )
            // Animated scan laser line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (18 + beamProgress * 140).dp)
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, NeonBlue.copy(alpha = 0.85f), SoftPink.copy(alpha = 0.7f), Color.Transparent)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonBadge(text = "AUTO EDGE + PERSPECTIVE", color = NeonBlue)
                    NeonBadge(text = "HD", color = SoftPink)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scan Document",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Multi-page camera capture with smart filters",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD6D0F5)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(listOf(ElectricPurple, NeonBlue))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = "Launch Camera Scanner",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickImportCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentDocumentCard(
    doc: DocumentEntity,
    blurThumbnail: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val ext = LocalPdflyColors.current
    GlassCard(
        onClick = onClick,
        modifier = Modifier.width(172.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(14.dp))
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
                        .then(if (blurThumbnail) Modifier.blur(12.dp) else Modifier)
                )
            } else {
                Icon(
                    imageVector = if (doc.isPasswordProtected) Icons.Default.Lock else Icons.Default.PictureAsPdf,
                    contentDescription = doc.title,
                    tint = if (doc.isPasswordProtected) ext.softPink else ext.electricPurple,
                    modifier = Modifier.size(40.dp)
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(36.dp)
            ) {
                Icon(
                    imageVector = if (doc.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (doc.isFavorite) SoftPink else Color.White
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = doc.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${doc.pageCount} pg • ${formatBytes(doc.sizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FavoriteCompactRow(
    doc: DocumentEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val ext = LocalPdflyColors.current
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (doc.isPasswordProtected) Icons.Default.Lock else Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = ext.softPink
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${doc.folderName} • ${doc.pageCount} page(s) • ${formatBytes(doc.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(Icons.Default.Favorite, contentDescription = "Unfavorite", tint = SoftPink)
            }
        }
    }
}

@Composable
private fun StorageUsageCard(stats: StorageStats) {
    val ext = LocalPdflyColors.current
    val totalDenominator = (stats.vaultUsedBytes + stats.deviceFreeBytes).coerceAtLeast(1L)
    val fraction = (stats.vaultUsedBytes.toFloat() / totalDenominator.toFloat()).coerceIn(0.02f, 1f)

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, contentDescription = null, tint = ext.neonBlue)
                Spacer(Modifier.width(10.dp))
                Text("Local Vault Storage", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "${stats.documentCount} PDF(s)",
                style = MaterialTheme.typography.labelMedium,
                color = ext.softPink
            )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = ext.neonBlue,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PDFLY Vault: ${formatBytes(stats.vaultUsedBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Free on Device: ${formatBytes(stats.deviceFreeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
