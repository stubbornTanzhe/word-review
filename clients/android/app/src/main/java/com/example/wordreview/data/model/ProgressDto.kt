package com.example.wordreview.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ItemProgressDto(
    val box: Int = 0,
    val step: Int = 0,
    val streak: Int = 0,
    val due: String = "",
    @SerialName("last_review") val lastReview: String? = null,
    @SerialName("last_rating") val lastRating: String? = null,
    @SerialName("last_interval_days") val lastIntervalDays: Int = 0,
    @SerialName("same_day_retry") val sameDayRetry: Boolean = false,
    val archived: Boolean = false,
    val reviews: List<ReviewRecordDto> = emptyList(),
)

@Serializable
data class ReviewRecordDto(
    val time: String = "",
    val rating: String,
    @SerialName("retry_done") val retryDone: Boolean = false,
    @SerialName("interval_days") val intervalDays: Int = 0,
    @SerialName("next_due") val nextDue: String = "",
)

@Serializable
data class ReviewRequestDto(
    @SerialName("item_id") val itemId: String,
    val rating: String,
    @SerialName("retry_done") val retryDone: Boolean = false,
)

@Serializable
data class ReviewResponseDto(
    @SerialName("item_id") val itemId: String = "",
    val rating: String = "",
    @SerialName("next_due") val nextDue: String = "",
    @SerialName("interval_days") val intervalDays: Int = 0,
    val progress: ItemProgressDto = ItemProgressDto(),
)

@Serializable
data class StatsDto(
    val total: Int = 0,
    val due: Int = 0,
    val new: Int = 0,
    val learned: Int = 0,
    val shaky: Int = 0,
    @SerialName("needs_review") val needsReview: Int = 0,
    val sources: Map<String, Int> = emptyMap(),
    @SerialName("generated_at") val generatedAt: String? = null,
)

@Serializable
data class StateResponseDto(
    val today: String = "",
    val stats: StatsDto = StatsDto(),
    val items: List<ItemDto> = emptyList(),
)

@Serializable
data class SessionResponseDto(
    val today: String = "",
    val limit: Int = 12,
    val items: List<ItemDto> = emptyList(),
    val stats: StatsDto = StatsDto(),
    @SerialName("remaining_due") val remainingDue: Int = 0,
    @SerialName("next_due") val nextDue: String? = null,
)

@Serializable
data class HealthResponseDto(
    val ok: Boolean = false,
    val version: Int = 1,
    val today: String = "",
)
