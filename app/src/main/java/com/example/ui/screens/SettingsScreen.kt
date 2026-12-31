package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.UserSettings
import com.example.data.model.AppLanguage
import com.example.data.model.PageSizeOption
import com.example.data.model.StorageStats
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LavenderBg
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonBadge
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.formatBytes

@Composable
fun SettingsScreen(
    settings: UserSettings,
    storageStats: StorageStats,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onPrivacyBlurChange: (Boolean) -> Unit,
    onAutoCaptureChange: (Boolean) -> Unit,
    onDefaultPageSizeChange: (PageSizeOption) -> Unit,
    onDefaultQualityChange: (Int) -> Unit,
    onClearCache: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalPdflyColors.current
    var showFeedbackDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Theme Mode: Dark Mode & Normal Mode
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = ext.neonBlue)
                        Spacer(Modifier.width(10.dp))
                        Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ThemeModeOptionCard(
                            title = "Dark Mode",
                            subtitle = "Midnight Indigo",
                            icon = Icons.Default.DarkMode,
                            previewBg = MidnightBg,
                            previewAccent = NeonBlue,
                            selected = settings.themeMode == ThemeMode.DARK,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_dark"),
                            onClick = { onThemeModeChange(ThemeMode.DARK) }
                        )
                        ThemeModeOptionCard(
                            title = "Normal Mode",
                            subtitle = "Bright Studio",
                            icon = Icons.Default.LightMode,
                            previewBg = LavenderBg,
                            previewAccent = ElectricPurple,
                            selected = settings.themeMode == ThemeMode.LIGHT,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_light"),
                            onClick = { onThemeModeChange(ThemeMode.LIGHT) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Follow System Default",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = settings.themeMode == ThemeMode.SYSTEM,
                            onCheckedChange = { useSys ->
                                onThemeModeChange(if (useSys) ThemeMode.SYSTEM else ThemeMode.DARK)
                            }
                        )
                    }
                }
            }

            // Language
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = ext.softPink)
                        Spacer(Modifier.width(10.dp))
                        Text("App Language", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppLanguage.entries) { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = {
                                    onLanguageChange(lang)
                                    onShowMessage("Language preference saved: ${lang.displayName}")
                                },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }

            // Scan & Export Defaults
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Scanner & Export Defaults", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Edge Capture", style = MaterialTheme.typography.bodyLarge)
                            Text("Snap automatically when page stabilizes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.autoCaptureEnabled, onCheckedChange = onAutoCaptureChange)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Default Page Size", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PageSizeOption.entries.forEach { opt ->
                            FilterChip(
                                selected = settings.defaultPageSize == opt,
                                onClick = { onDefaultPageSizeChange(opt) },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Default PDF Quality: ${settings.defaultQuality}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.defaultQuality.toFloat(),
                        onValueChange = { onDefaultQualityChange(it.toInt()) },
                        valueRange = 40f..100f
                    )
                }
            }

            // Storage Management
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = ext.neonBlue)
                        Spacer(Modifier.width(10.dp))
                        Text("Storage Management", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Saved PDFs (${storageStats.documentCount}): ${formatBytes(storageStats.vaultUsedBytes)}")
                    Text("Temp Scan Cache: ${formatBytes(storageStats.cacheBytes)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Free Device Space: ${formatBytes(storageStats.deviceFreeBytes)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onClearCache) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Temp Cache")
                    }
                }
            }

            // Privacy Settings
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = MintSuccess)
                            Spacer(Modifier.width(10.dp))
                            Text("Privacy & Security", style = MaterialTheme.typography.titleMedium)
                        }
                        NeonBadge(text = "Local-First", color = MintSuccess)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Blur File Thumbnails", style = MaterialTheme.typography.bodyLarge)
                            Text("Hide document previews in Vault lists", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.privacyBlurThumbnails, onCheckedChange = onPrivacyBlurChange)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = ext.neonBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "No account required. Scanning, PDF merging, signing, OCR, and encryption run on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Feedback & About
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = ext.electricPurple)
                        Spacer(Modifier.width(10.dp))
                        Text("About PDFLY", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("PDFLY v1.0.0 — Scan it. Edit it. Own it.", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Engineered for crisp mobile scanning, vector PDF editing, AES-128 protection, and offline OCR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { showFeedbackDialog = true }) {
                        Icon(Icons.Default.Feedback, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Send Feedback")
                    }
                }
            }
        }
    }

    if (showFeedbackDialog) {
        var feedback by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            title = { Text("Send Feedback") },
            text = {
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Tell us what you'd love in PDFLY") },
                    minLines = 3
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "PDFLY App Feedback")
                        putExtra(Intent.EXTRA_TEXT, feedback)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Send Feedback"))
                    }
                    showFeedbackDialog = false
                    onShowMessage("Thanks for sharing feedback!")
                }) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { showFeedbackDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ThemeModeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    previewBg: Color,
    previewAccent: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) previewAccent else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(previewBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = previewAccent, modifier = Modifier.size(20.dp))
                }
                if (selected) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = previewAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
