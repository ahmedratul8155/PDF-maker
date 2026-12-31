package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.DocumentEntity
import com.example.data.model.ChatbotRole
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GradientPillButton
import com.example.ui.theme.LocalPdflyColors
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonBadge
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.SoftPink
import com.example.ui.viewmodel.AiStudioViewModel

@Composable
fun AiStudioScreen(
    aiViewModel: AiStudioViewModel,
    documents: List<DocumentEntity>,
    initialDoc: DocumentEntity? = null,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalPdflyColors.current
    val selectedDoc by aiViewModel.selectedDocument.collectAsStateWithLifecycle()
    val extractedText by aiViewModel.extractedText.collectAsStateWithLifecycle()
    val aiResult by aiViewModel.aiResult.collectAsStateWithLifecycle()
    val isBusy by aiViewModel.isBusy.collectAsStateWithLifecycle()
    val errorMsg by aiViewModel.errorMessage.collectAsStateWithLifecycle()
    val selectedRole by aiViewModel.selectedRole.collectAsStateWithLifecycle()
    val searchGrounding by aiViewModel.searchGroundingEnabled.collectAsStateWithLifecycle()
    val chatMessages by aiViewModel.chatMessages.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) }
    var showPdfPicker by remember { mutableStateOf(false) }
    var showTranslatePicker by remember { mutableStateOf(false) }
    var chatDraft by remember { mutableStateOf("") }

    val ocrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) aiViewModel.runOcrFromImageUri(uri)
    }

    androidx.compose.runtime.LaunchedEffect(initialDoc?.id) {
        if (initialDoc != null && selectedDoc?.id != initialDoc.id) {
            aiViewModel.attachAndExtractPdf(initialDoc)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("AI Document Studio", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "On-device OCR + AI Assistant",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.neonBlue
                    )
                }
            }
            OutlinedButton(onClick = { showPdfPicker = true }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = selectedDoc?.title?.take(12) ?: "Pick PDF",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Firebase AI Logic Notice Banner (when Firebase setup was declined)
        if (!aiViewModel.isLiveGeminiEnabled) {
            Surface(
                color = AmberGlow.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ai_notice_firebase),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = NeonBlue,
                trackColor = ElectricPurple.copy(alpha = 0.25f)
            )
        }

        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("AI & OCR Tools") }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Doc Chatbot") }
            )
        }

        errorMsg?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(err, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { aiViewModel.clearError() }) { Text("OK") }
                }
            }
        }

        if (activeTab == 0) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Local Extraction Tools
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassCard(
                            onClick = {
                                ocrImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_ocr_image_button"),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = ext.neonBlue)
                            Spacer(Modifier.height(8.dp))
                            Text("OCR Image", style = MaterialTheme.typography.titleSmall)
                            Text("Offline ML Kit", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                        }
                        GlassCard(
                            onClick = { showPdfPicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_extract_pdf_button"),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Icon(Icons.Default.TextSnippet, contentDescription = null, tint = ext.softPink)
                            Spacer(Modifier.height(8.dp))
                            Text("PDF Text", style = MaterialTheme.typography.titleSmall)
                            Text("Offline Extractor", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                        }
                    }
                }

                // Extracted / Editable Text Box
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Document Text Workspace", style = MaterialTheme.typography.titleSmall)
                            if (extractedText.isNotBlank()) {
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("PDFLY Text", extractedText))
                                    onNotify("Copied text to clipboard")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy text", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = extractedText,
                            onValueChange = { aiViewModel.updateExtractedText(it) },
                            placeholder = { Text("Run OCR on a photo, extract text from a PDF, or paste notes here...") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // AI Processing Actions
                item {
                    Text("Smart AI Actions", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            GradientPillButton(
                                text = "Summarize",
                                onClick = { aiViewModel.summarizeCurrentText() },
                                leadingIcon = { Icon(Icons.Default.Summarize, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            GradientPillButton(
                                text = "Translate",
                                onClick = { showTranslatePicker = true },
                                brush = Brush.horizontalGradient(listOf(ElectricPurple, SoftPink)),
                                leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            GradientPillButton(
                                text = "Smart Recognize",
                                onClick = { aiViewModel.smartRecognizeCurrentText() },
                                brush = Brush.horizontalGradient(listOf(NeonBlue, ElectricPurple)),
                                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                }

                // Result Card
                aiResult?.let { res ->
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentGradient = Brush.linearGradient(listOf(ElectricPurple, NeonBlue))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(res.title, style = MaterialTheme.typography.titleMedium)
                                NeonBadge(
                                    text = res.sourceLabel,
                                    color = if (res.isSamplePreview) AmberGlow else MintSuccess
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(res.content, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        } else {
            // Multi-Turn Doc Chatbot Tab
            Column(modifier = Modifier.weight(1f)) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(ChatbotRole.entries) { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { aiViewModel.selectRole(role) },
                            label = { Text(role.title) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Public, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Google Search Grounding", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = searchGrounding,
                        onCheckedChange = { aiViewModel.toggleSearchGrounding(it) }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(chatMessages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (msg.isUser) ElectricPurple else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (!msg.isUser) BorderStroke(1.dp, ext.glassBorder) else null,
                                modifier = Modifier.fillMaxWidth(0.86f)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    if (!msg.isUser && msg.roleTitle != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            NeonBadge(text = msg.roleTitle, color = NeonBlue)
                                            if (msg.isSamplePreview) {
                                                NeonBadge(text = "Sample Preview", color = AmberGlow)
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = chatDraft,
                        onValueChange = { chatDraft = it },
                        placeholder = { Text("Ask about this PDF...") },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input")
                    )
                    Surface(
                        onClick = {
                            if (chatDraft.isNotBlank()) {
                                aiViewModel.sendChatMessage(chatDraft)
                                chatDraft = ""
                            }
                        },
                        shape = CircleShape,
                        color = ElectricPurple,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("ai_chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showPdfPicker) {
        AlertDialog(
            onDismissRequest = { showPdfPicker = false },
            title = { Text("Select PDF for Text Extraction") },
            text = {
                if (documents.isEmpty()) {
                    Text("No PDFs in your vault yet. Scan or import a PDF first.")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(documents, key = { it.id }) { doc ->
                            Surface(
                                onClick = {
                                    showPdfPicker = false
                                    aiViewModel.attachAndExtractPdf(doc)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = NeonBlue)
                                    Spacer(Modifier.width(10.dp))
                                    Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showPdfPicker = false }) { Text("Close") } }
        )
    }

    if (showTranslatePicker) {
        AlertDialog(
            onDismissRequest = { showTranslatePicker = false },
            title = { Text("Translate Document To") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Spanish", "French", "German", "Japanese", "Hindi", "Portuguese").forEach { lang ->
                        Surface(
                            onClick = {
                                showTranslatePicker = false
                                aiViewModel.translateCurrentText(lang)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(lang, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showTranslatePicker = false }) { Text("Cancel") } }
        )
    }
}
