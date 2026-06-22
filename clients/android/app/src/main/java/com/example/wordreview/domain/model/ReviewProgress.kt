package com.example.wordreview.domain.model

import java.time.LocalDate

data class ReviewProgress(
    val box: Int,
    val step: Int,
    val streak: Int,
    val due: LocalDate,
    val lastReview: LocalDate?,
    val lastRating: Rating?,
    val lastIntervalDays: Int,
    val sameDayRetry: Boolean,
    val archived: Boolean,
    val reviews: List<ReviewRecord>,
)

data class ReviewRecord(
    val time: LocalDate,
    val rating: Rating,
    val retryDone: Boolean,
    val intervalDays: Int,
    val nextDue: LocalDate,
)
