package com.example.wordreview.data.repository

import com.example.wordreview.data.model.ContextLineDto
import com.example.wordreview.data.model.ItemDto
import com.example.wordreview.data.model.ItemProgressDto
import com.example.wordreview.data.model.ReviewRecordDto
import com.example.wordreview.data.model.ReviewResponseDto
import com.example.wordreview.data.model.SessionResponseDto
import com.example.wordreview.data.model.StateResponseDto
import com.example.wordreview.data.model.StatsDto
import com.example.wordreview.domain.model.ContextLine
import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.model.ReviewProgress
import com.example.wordreview.domain.model.ReviewRecord
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

internal fun parseDate(value: String?): LocalDate? {
    if (value.isNullOrBlank()) return null
    return try {
        LocalDate.parse(value.take(10))
    } catch (_: DateTimeParseException) {
        null
    }
}

internal fun parseDateTime(value: String?): LocalDate? {
    if (value.isNullOrBlank()) return null
    return try {
        LocalDateTime.parse(value).toLocalDate()
    } catch (_: DateTimeParseException) {
        try {
            LocalDate.parse(value.take(10))
        } catch (_: DateTimeParseException) {
            null
        }
    }
}

internal fun ContextLineDto.toDomain(): ContextLine = ContextLine(
    speaker = speaker,
    text = text,
)

internal fun ItemProgressDto.toDomain(): ReviewProgress = ReviewProgress(
    box = box,
    step = step,
    streak = streak,
    due = parseDate(due) ?: LocalDate.now(),
    lastReview = parseDateTime(lastReview),
    lastRating = lastRating?.let { Rating.fromWire(it) },
    lastIntervalDays = lastIntervalDays,
    sameDayRetry = sameDayRetry,
    archived = archived,
    reviews = reviews.map { it.toDomain() },
)

internal fun ReviewRecordDto.toDomain(): ReviewRecord = ReviewRecord(
    time = parseDateTime(time) ?: LocalDate.now(),
    rating = Rating.fromWire(rating),
    retryDone = retryDone,
    intervalDays = intervalDays,
    nextDue = parseDate(nextDue) ?: LocalDate.now(),
)

internal fun ItemDto.toDomain(): ReviewItem = ReviewItem(
    id = id,
    no = no,
    word = word,
    normalizedWord = normalizedWord.ifBlank { word.lowercase() },
    question = question,
    storyAnswer = storyAnswer,
    sceneHint = sceneHint,
    episode = episode,
    speaker = speaker,
    page = page,
    sentence = sentence,
    scriptPdf = scriptPdf,
    imagePath = imagePath,
    sourceVocabPdf = sourceVocabPdf,
    needsReview = needsReview,
    confidence = confidence,
    manual = manual,
    userEdited = userEdited,
    guide = guide,
    contextLines = contextLines.map { it.toDomain() },
    progress = progress.toDomain(),
)

internal fun StateResponseDto.toDomain(): ReviewState = ReviewState(
    today = parseDate(today) ?: LocalDate.now(),
    stats = stats.toDomain(),
    items = items.map { it.toDomain() },
)

internal fun SessionResponseDto.toDomain(): ReviewSession = ReviewSession(
    today = parseDate(today) ?: LocalDate.now(),
    limit = limit,
    items = items.map { it.toDomain() },
    stats = stats.toDomain(),
    remainingDue = remainingDue,
    nextDue = parseDate(nextDue),
)

internal fun ReviewResponseDto.toDomain(): ReviewOutcome = ReviewOutcome(
    itemId = itemId,
    rating = Rating.fromWire(rating),
    nextDue = parseDate(nextDue) ?: LocalDate.now(),
    intervalDays = intervalDays,
    progress = progress.toDomain(),
)

internal fun StatsDto.toDomain(): ReviewStats = ReviewStats(
    total = total,
    due = due,
    new = new,
    learned = learned,
    shaky = shaky,
    needsReview = needsReview,
    sources = sources,
    generatedAt = generatedAt,
)

data class ReviewState(
    val today: LocalDate,
    val stats: ReviewStats,
    val items: List<ReviewItem>,
)

data class ReviewSession(
    val today: LocalDate,
    val limit: Int,
    val items: List<ReviewItem>,
    val stats: ReviewStats,
    val remainingDue: Int,
    val nextDue: LocalDate?,
)

data class ReviewOutcome(
    val itemId: String,
    val rating: Rating,
    val nextDue: LocalDate,
    val intervalDays: Int,
    val progress: ReviewProgress,
)

data class ReviewStats(
    val total: Int,
    val due: Int,
    val new: Int,
    val learned: Int,
    val shaky: Int,
    val needsReview: Int,
    val sources: Map<String, Int>,
    val generatedAt: String?,
)
