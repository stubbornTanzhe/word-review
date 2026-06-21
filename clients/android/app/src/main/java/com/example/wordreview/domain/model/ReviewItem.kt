package com.example.wordreview.domain.model

data class ReviewItem(
    val id: String,
    val no: Int,
    val word: String,
    val normalizedWord: String,
    val question: String,
    val storyAnswer: String,
    val sceneHint: String,
    val episode: String,
    val speaker: String,
    val page: Int?,
    val sentence: String,
    val scriptPdf: String,
    val imagePath: String?,
    val sourceVocabPdf: String,
    val needsReview: Boolean,
    val confidence: String,
    val manual: Boolean,
    val userEdited: Boolean,
    val guide: List<String>,
    val contextLines: List<ContextLine>,
    val progress: ReviewProgress,
)

data class ContextLine(
    val speaker: String,
    val text: String,
)
