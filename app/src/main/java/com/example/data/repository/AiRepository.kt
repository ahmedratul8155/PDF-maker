package com.example.data.repository

import android.net.Uri
import com.example.data.model.AiToolResponse
import com.example.data.model.ChatMessage
import com.example.data.model.ChatbotRole
import com.example.services.OcrService
import com.example.services.PdfProcessor
import kotlinx.coroutines.delay
import java.io.File

/**
 * Unified AI Document Intelligence interface.
 * Local OCR (ML Kit) and PDF text extraction (PDFBox) execute 100% on-device.
 * Generative Gemini features (summarization, translation, smart recognition, multi-turn chat,
 * and Search Grounding) require Firebase AI Logic when enabled.
 */
interface AiRepository {
    val isLiveGeminiEnabled: Boolean

    suspend fun runOcrOnImage(uri: Uri): Result<String>
    suspend fun extractTextFromPdf(file: File, password: String? = null): Result<String>
    suspend fun summarizeDocument(sourceText: String, documentTitle: String): AiToolResponse
    suspend fun translateDocument(sourceText: String, targetLanguage: String): AiToolResponse
    suspend fun smartRecognizeDocument(sourceText: String, documentTitle: String): AiToolResponse
    suspend fun sendChatTurn(
        role: ChatbotRole,
        history: List<ChatMessage>,
        userPrompt: String,
        attachedDocText: String?,
        attachedDocTitle: String?,
        useSearchGrounding: Boolean
    ): ChatMessage
}

/**
 * Fallback implementation used when Firebase AI Logic setup was declined.
 * Clearly labels sample generative responses while still running real local OCR and PDF text extraction.
 */
class PlaceholderAiRepository(
    private val ocrService: OcrService,
    private val pdfProcessor: PdfProcessor
) : AiRepository {

    override val isLiveGeminiEnabled: Boolean = false

    override suspend fun runOcrOnImage(uri: Uri): Result<String> = runCatching {
        val text = ocrService.recognizeTextFromUri(uri)
        if (text.isBlank()) "No readable text detected in this image." else text
    }

    override suspend fun extractTextFromPdf(file: File, password: String?): Result<String> = runCatching {
        val text = pdfProcessor.extractTextFromPdf(file, password)
        if (text.isBlank()) {
            "This PDF appears to be image-based (no embedded text layer). Use OCR Image-to-Text on exported pages to extract text."
        } else text
    }

    override suspend fun summarizeDocument(sourceText: String, documentTitle: String): AiToolResponse {
        delay(350)
        val previewSnippet = sourceText.trim().take(240).ifBlank { "No text provided." }
        val wordCount = sourceText.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val summary = buildString {
            appendLine("[Sample AI Preview — Enable Firebase AI Logic for live Gemini 3.8 Flash summarization]")
            appendLine()
            appendLine("Document: $documentTitle ($wordCount words analyzed)")
            appendLine()
            appendLine("• Key Focus: ${previewSnippet.replace("\n", " ")}")
            appendLine("• Structure: Organized locally into readable sections ready for quick review or export.")
            appendLine("• Next Step: Enable Firebase AI Logic in AI Studio to generate deep abstractive summaries.")
        }
        return AiToolResponse(
            title = "AI Summary Preview",
            content = summary.trim(),
            isSamplePreview = true,
            sourceLabel = "Sample Preview (Firebase Required)"
        )
    }

    override suspend fun translateDocument(sourceText: String, targetLanguage: String): AiToolResponse {
        delay(350)
        val snippet = sourceText.trim().take(260).ifBlank { "No text provided." }
        val content = buildString {
            appendLine("[Sample AI Preview — Enable Firebase AI Logic for live Gemini translation to $targetLanguage]")
            appendLine()
            appendLine("Target Language: $targetLanguage")
            appendLine("Source Excerpt:")
            appendLine("\"$snippet\"")
            appendLine()
            appendLine("Sample Output Note: Connect Firebase AI Logic to receive full context-aware translation preserving tone, tables, and legal/academic terminology.")
        }
        return AiToolResponse(
            title = "Translation Preview ($targetLanguage)",
            content = content.trim(),
            isSamplePreview = true,
            sourceLabel = "Sample Preview (Firebase Required)"
        )
    }

    override suspend fun smartRecognizeDocument(sourceText: String, documentTitle: String): AiToolResponse {
        delay(350)
        val lower = sourceText.lowercase()
        val inferredType = when {
            lower.contains("invoice") || lower.contains("total") || lower.contains("tax") -> "Receipt / Invoice"
            lower.contains("agreement") || lower.contains("clause") || lower.contains("party") -> "Contract / Legal Document"
            lower.contains("resume") || lower.contains("experience") || lower.contains("skills") -> "Resume / CV"
            lower.contains("chapter") || lower.contains("lecture") || lower.contains("study") -> "Study Notes / Textbook"
            else -> "General Document"
        }
        val content = buildString {
            appendLine("[Sample AI Preview — Enable Firebase AI Logic for multimodal Gemini Smart Recognition]")
            appendLine()
            appendLine("Detected Category: $inferredType")
            appendLine("Document Title: $documentTitle")
            appendLine("Suggested Folder: ${
                when (inferredType) {
                    "Receipt / Invoice" -> "Receipts"
                    "Study Notes / Textbook" -> "Study"
                    "Contract / Legal Document" -> "Work"
                    else -> "General"
                }
            }")
            appendLine("Recommended Actions: Compress for sharing, extract key dates, or password-protect sensitive pages.")
        }
        return AiToolResponse(
            title = "Smart Recognition Preview",
            content = content.trim(),
            isSamplePreview = true,
            sourceLabel = "Sample Preview (Firebase Required)"
        )
    }

    override suspend fun sendChatTurn(
        role: ChatbotRole,
        history: List<ChatMessage>,
        userPrompt: String,
        attachedDocText: String?,
        attachedDocTitle: String?,
        useSearchGrounding: Boolean
    ): ChatMessage {
        delay(400)
        val contextNote = if (!attachedDocTitle.isNullOrBlank()) {
            "Loaded local document \"$attachedDocTitle\" (${attachedDocText?.length ?: 0} chars)."
        } else {
            "No PDF attached yet — attach any document from your vault for context."
        }
        val groundingNote = if (useSearchGrounding) {
            "\nGoogle Search Grounding: Enabled in UI (requires Firebase AI Logic connection for live web citations)."
        } else ""

        val reply = buildString {
            appendLine("[Sample AI Preview • ${role.title}]")
            appendLine("Firebase AI Logic is not enabled yet, so this is a sample assistant response.")
            appendLine()
            appendLine("You asked: \"$userPrompt\"")
            appendLine(contextNote + groundingNote)
            if (!attachedDocText.isNullOrBlank()) {
                appendLine()
                appendLine("Local document snippet: \"${attachedDocText.take(180).replace("\n", " ")}...\"")
            }
        }
        return ChatMessage(
            id = "msg_${System.currentTimeMillis()}",
            isUser = false,
            text = reply.trim(),
            roleTitle = role.title,
            usedSearchGrounding = useSearchGrounding,
            isSamplePreview = true
        )
    }
}
