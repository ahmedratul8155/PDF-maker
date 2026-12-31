package com.example.data.model

import android.graphics.PointF
import android.net.Uri

enum class PageSizeOption(val label: String, val widthPt: Float, val heightPt: Float) {
    A4("A4", 595f, 842f),
    LETTER("Letter", 612f, 792f),
    LEGAL("Legal", 612f, 1008f)
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class PageMarginOption(val label: String, val marginPt: Float) {
    NONE("No Margin", 0f),
    NARROW("Narrow (16pt)", 16f),
    STANDARD("Standard (36pt)", 36f)
}

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    COLOR_POP("Color Pop"),
    GRAYSCALE("Grayscale"),
    BW_DOCUMENT("B&W Scan")
}

enum class SortOrder(val label: String) {
    DATE_DESC("Newest"),
    NAME_ASC("Name A-Z"),
    SIZE_DESC("Largest")
}

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    GERMAN("de", "Deutsch"),
    JAPANESE("ja", "日本語"),
    HINDI("hi", "हिन्दी")
}

enum class PdfToolType(
    val title: String,
    val subtitle: String,
    val category: String
) {
    MERGE("Merge PDF", "Combine multiple PDFs into one", "Organize"),
    SPLIT("Split PDF", "Split into two or custom parts", "Organize"),
    COMPRESS("Compress PDF", "Shrink file size cleanly", "Optimize"),
    ROTATE("Rotate PDF", "Rotate individual or all pages", "Organize"),
    REORDER("Reorder Pages", "Drag or move page sequence", "Organize"),
    DELETE_PAGES("Delete Pages", "Remove unwanted pages", "Organize"),
    EXTRACT_PAGES("Extract Pages", "Save selected pages as new PDF", "Organize"),
    ADD_TEXT("Add Text", "Stamp custom notes onto PDF", "Edit"),
    ADD_SIGNATURE("Add Signature", "Draw & place handwritten sign", "Edit"),
    HIGHLIGHT_TEXT("Highlight", "Add neon highlight overlays", "Edit"),
    DRAW_ANNOTATE("Draw & Annotate", "Freehand ink markup on pages", "Edit"),
    PROTECT_PDF("Password Protect", "Encrypt PDF with password", "Security"),
    UNLOCK_PDF("Unlock PDF", "Remove known password lock", "Security"),
    IMAGE_TO_PDF("Image to PDF", "Convert photos to crisp PDF", "Convert"),
    PDF_TO_IMAGES("PDF to Images", "Export pages as PNG / JPG", "Convert")
}

data class QuadCorners(
    val topLeft: PointF = PointF(0.08f, 0.08f),
    val topRight: PointF = PointF(0.92f, 0.08f),
    val bottomRight: PointF = PointF(0.92f, 0.92f),
    val bottomLeft: PointF = PointF(0.08f, 0.92f)
) {
    fun toOrderedList(): List<PointF> = listOf(topLeft, topRight, bottomRight, bottomLeft)
}

data class ScannedPage(
    val id: String,
    val rawImagePath: String,
    val processedImagePath: String,
    val rotationDegrees: Int = 0,
    val filter: ScanFilter = ScanFilter.COLOR_POP,
    val corners: QuadCorners = QuadCorners()
)

data class PdfExportConfig(
    val fileName: String,
    val folderName: String = "General",
    val pageSize: PageSizeOption = PageSizeOption.A4,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val margin: PageMarginOption = PageMarginOption.NARROW,
    val qualityPercent: Int = 85
)

data class StorageStats(
    val vaultUsedBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L,
    val documentCount: Int = 0
)

enum class ChatbotRole(val title: String, val systemInstruction: String) {
    DOCUMENT_ANALYST(
        "Doc Analyst",
        "You are PDFLY's crisp Document Analyst. Extract key facts, numbers, dates, and action items clearly."
    ),
    STUDY_TUTOR(
        "Study Tutor",
        "You are PDFLY's Gen Z Study Tutor. Explain PDF concepts simply with bullet takeaways and quiz questions."
    ),
    LEGAL_REVIEWER(
        "Contract Reviewer",
        "You are PDFLY's Contract Reviewer. Spot obligations, deadlines, risks, and renewal clauses concisely."
    ),
    TRANSLATOR_PRO(
        "Polyglot Pro",
        "You are PDFLY's Document Translator. Translate accurately while preserving formatting and tone."
    )
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val roleTitle: String? = null,
    val usedSearchGrounding: Boolean = false,
    val isSamplePreview: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class AiToolResponse(
    val title: String,
    val content: String,
    val isSamplePreview: Boolean,
    val sourceLabel: String
)

data class IncomingSharePayload(
    val pdfUris: List<Uri> = emptyList(),
    val imageUris: List<Uri> = emptyList()
)
