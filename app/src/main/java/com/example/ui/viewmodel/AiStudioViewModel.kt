package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentEntity
import com.example.data.model.AiToolResponse
import com.example.data.model.ChatMessage
import com.example.data.model.ChatbotRole
import com.example.data.repository.AiRepository
import com.example.data.repository.PlaceholderAiRepository
import com.example.services.OcrService
import com.example.services.PdfProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class AiStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val ocrService = OcrService(application)
    private val pdfProcessor = PdfProcessor(application)
    private val aiRepository: AiRepository = PlaceholderAiRepository(ocrService, pdfProcessor)

    val isLiveGeminiEnabled: Boolean get() = aiRepository.isLiveGeminiEnabled

    private val _selectedDocument = MutableStateFlow<DocumentEntity?>(null)
    val selectedDocument: StateFlow<DocumentEntity?> = _selectedDocument.asStateFlow()

    private val _extractedText = MutableStateFlow("")
    val extractedText: StateFlow<String> = _extractedText.asStateFlow()

    private val _aiResult = MutableStateFlow<AiToolResponse?>(null)
    val aiResult: StateFlow<AiToolResponse?> = _aiResult.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _selectedRole = MutableStateFlow(ChatbotRole.DOCUMENT_ANALYST)
    val selectedRole: StateFlow<ChatbotRole> = _selectedRole.asStateFlow()

    private val _searchGroundingEnabled = MutableStateFlow(true)
    val searchGroundingEnabled: StateFlow<Boolean> = _searchGroundingEnabled.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                isUser = false,
                text = "Hey! Pick a document or run OCR above, choose my role, and ask anything about your PDFs.",
                roleTitle = ChatbotRole.DOCUMENT_ANALYST.title,
                isSamplePreview = true
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    fun clearError() {
        _errorMessage.value = null
    }

    fun selectRole(role: ChatbotRole) {
        _selectedRole.value = role
    }

    fun toggleSearchGrounding(enabled: Boolean) {
        _searchGroundingEnabled.value = enabled
    }

    fun updateExtractedText(text: String) {
        _extractedText.value = text
    }

    fun attachAndExtractPdf(doc: DocumentEntity, password: String? = null) {
        _selectedDocument.value = doc
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = aiRepository.extractTextFromPdf(File(doc.filePath), password)
            _isBusy.value = false
            res.onSuccess { text ->
                _extractedText.value = text
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to extract PDF text."
            }
        }
    }

    fun runOcrFromImageUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val res = aiRepository.runOcrOnImage(uri)
            _isBusy.value = false
            res.onSuccess { text ->
                _extractedText.value = text
                _aiResult.value = AiToolResponse(
                    title = "On-Device ML Kit OCR Result",
                    content = text,
                    isSamplePreview = false,
                    sourceLabel = "On-Device OCR (Offline)"
                )
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "OCR failed on selected image."
            }
        }
    }

    fun summarizeCurrentText() {
        val text = _extractedText.value
        if (text.isBlank()) {
            _errorMessage.value = "Extract text from a PDF or image first, or paste text below."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _aiResult.value = aiRepository.summarizeDocument(
                sourceText = text,
                documentTitle = _selectedDocument.value?.title ?: "Custom Text"
            )
            _isBusy.value = false
        }
    }

    fun translateCurrentText(targetLanguage: String) {
        val text = _extractedText.value
        if (text.isBlank()) {
            _errorMessage.value = "Extract or paste text first to translate."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _aiResult.value = aiRepository.translateDocument(text, targetLanguage)
            _isBusy.value = false
        }
    }

    fun smartRecognizeCurrentText() {
        val text = _extractedText.value
        if (text.isBlank()) {
            _errorMessage.value = "Select a PDF or run OCR first so PDFLY can classify it."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _aiResult.value = aiRepository.smartRecognizeDocument(
                sourceText = text,
                documentTitle = _selectedDocument.value?.title ?: "Scanned Document"
            )
            _isBusy.value = false
        }
    }

    fun sendChatMessage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        _chatMessages.value = _chatMessages.value + userMsg
        viewModelScope.launch {
            _isBusy.value = true
            val reply = aiRepository.sendChatTurn(
                role = _selectedRole.value,
                history = _chatMessages.value,
                userPrompt = trimmed,
                attachedDocText = _extractedText.value.ifBlank { null },
                attachedDocTitle = _selectedDocument.value?.title,
                useSearchGrounding = _searchGroundingEnabled.value
            )
            _chatMessages.value = _chatMessages.value + reply
            _isBusy.value = false
        }
    }
}
