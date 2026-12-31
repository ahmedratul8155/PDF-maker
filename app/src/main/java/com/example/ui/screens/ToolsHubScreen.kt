package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PdfToolType
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonBadge
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.SoftPink

@Composable
fun ToolsHubScreen(
    onOpenAiStudio: () -> Unit,
    onSelectTool: (PdfToolType) -> Unit
) {
    val ext = LocalPdflyColors.current
    val grouped = PdfToolType.entries.groupBy { it.category }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("PDF Toolkit", style = MaterialTheme.typography.headlineMedium)
            Text(
                "15 pro PDF utilities + AI Document Studio, processed locally on device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Featured AI Studio Card
        item {
            Surface(
                onClick = onOpenAiStudio,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .testTag("tools_ai_studio_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_studio),
                        contentDescription = "AI Document Studio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xE60B091A), Color(0x99161138))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NeonBadge(text = "AI + ON-DEVICE OCR", color = NeonBlue)
                            Text(
                                "AI Document Studio",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                "OCR, Text Extraction, Summarize, Translate & Chat",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6D0F5)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(ElectricPurple, SoftPink))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
                        }
                    }
                }
            }
        }

        grouped.forEach { (category, tools) ->
            item {
                Text(
                    text = category,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tools.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { tool ->
                                ToolTileCard(
                                    tool = tool,
                                    icon = toolIcon(tool),
                                    accent = toolAccent(tool, ext.neonBlue, ext.softPink),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_card_${tool.name.lowercase()}"),
                                    onClick = { onSelectTool(tool) }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTileCard(
    tool: PdfToolType,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = tool.title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = tool.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tool.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun toolIcon(tool: PdfToolType): ImageVector = when (tool) {
    PdfToolType.MERGE -> Icons.Default.MergeType
    PdfToolType.SPLIT -> Icons.AutoMirrored.Filled.CallSplit
    PdfToolType.COMPRESS -> Icons.Default.Compress
    PdfToolType.ROTATE -> Icons.AutoMirrored.Filled.RotateRight
    PdfToolType.REORDER -> Icons.Default.Reorder
    PdfToolType.DELETE_PAGES -> Icons.Default.DeleteSweep
    PdfToolType.EXTRACT_PAGES -> Icons.Default.ContentCut
    PdfToolType.ADD_TEXT -> Icons.Default.TextFields
    PdfToolType.ADD_SIGNATURE -> Icons.Default.Draw
    PdfToolType.HIGHLIGHT_TEXT -> Icons.Default.Highlight
    PdfToolType.DRAW_ANNOTATE -> Icons.Default.Brush
    PdfToolType.PROTECT_PDF -> Icons.Default.Lock
    PdfToolType.UNLOCK_PDF -> Icons.Default.LockOpen
    PdfToolType.IMAGE_TO_PDF -> Icons.Default.PictureAsPdf
    PdfToolType.PDF_TO_IMAGES -> Icons.Default.Collections
}

private fun toolAccent(tool: PdfToolType, neonBlue: Color, softPink: Color): Color = when (tool.category) {
    "Organize" -> ElectricViolet
    "Edit" -> softPink
    "Security" -> MintSuccess
    "Optimize" -> neonBlue
    else -> AmberGlow
}
