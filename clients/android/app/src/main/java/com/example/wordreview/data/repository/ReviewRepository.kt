package com.example.wordreview.data.repository

import com.example.wordreview.data.remote.WordReviewApi
import com.example.wordreview.domain.model.Rating
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewRepository @Inject constructor(
    private val api: WordReviewApi,
) {
    suspend fun state(): ReviewState = withContext(Dispatchers.IO) {
        api.state().toDomain()
    }

    suspend fun session(limit: Int = 12): ReviewSession = withContext(Dispatchers.IO) {
        api.session(limit).toDomain()
    }

    suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
        runCatching { api.health() }
            .getOrNull()
            ?.ok == true
    }

    suspend fun submitReview(itemId: String, rating: Rating, retryDone: Boolean): ReviewOutcome =
        withContext(Dispatchers.IO) {
            api.review(
                com.example.wordreview.data.model.ReviewRequestDto(
                    itemId = itemId,
                    rating = rating.wireName,
                    retryDone = retryDone,
                )
            ).toDomain()
        }
}
