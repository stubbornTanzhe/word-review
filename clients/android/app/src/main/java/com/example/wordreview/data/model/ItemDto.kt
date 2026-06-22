package com.example.wordreview.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ItemDto(
    val id: String,
    val no: Int = 0,
    val word: String,
    @SerialName("normalized_word") val normalizedWord: String = "",
    val question: String = "",
    @SerialName("story_answer") val storyAnswer: String = "",
    @SerialName("scene_hint") val sceneHint: String = "",
    @SerialName("needs_review") val needsReview: Boolean = false,
    val confidence: String = "",
    @SerialName("source_vocab_pdf") val sourceVocabPdf: String = "",
    @SerialName("source_vocab_pdfs") val sourceVocabPdfs: List<String> = emptyList(),
    @SerialName("original_fragment") val originalFragment: String = "",
    @SerialName("original_fragments") val originalFragments: List<String> = emptyList(),
    val episode: String = "",
    val speaker: String = "",
    val page: Int? = null,
    val sentence: String = "",
    @SerialName("script_pdf") val scriptPdf: String = "",
    @SerialName("image_path") val imagePath: String? = null,
    val contexts: List<ContextDto> = emptyList(),
    @SerialName("context_lines") val contextLines: List<ContextLineDto> = emptyList(),
    val guide: List<String> = emptyList(),
    val manual: Boolean = false,
    @SerialName("user_edited") val userEdited: Boolean = false,
    val progress: ItemProgressDto = ItemProgressDto(),
)

@Serializable
data class ContextDto(
    val episode: String = "",
    @SerialName("book_no") val bookNo: Int? = null,
    val speaker: String = "",
    val page: Int? = null,
    val sentence: String = "",
    @SerialName("script_pdf") val scriptPdf: String = "",
    @SerialName("script_pdf_path") val scriptPdfPath: String = "",
    @SerialName("context_lines") val contextLines: List<ContextLineDto> = emptyList(),
)

@Serializable
data class ContextLineDto(
    val speaker: String = "",
    val text: String = "",
)
