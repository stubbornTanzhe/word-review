package com.example.wordreview.data.remote

import com.example.wordreview.data.model.HealthResponseDto
import com.example.wordreview.data.model.ReviewRequestDto
import com.example.wordreview.data.model.ReviewResponseDto
import com.example.wordreview.data.model.SessionResponseDto
import com.example.wordreview.data.model.StateResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface WordReviewApi {
    @GET("api/state")
    suspend fun state(): StateResponseDto

    @GET("api/session")
    suspend fun session(@Query("limit") limit: Int = 12): SessionResponseDto

    @GET("api/health")
    suspend fun health(): HealthResponseDto

    @POST("api/review")
    suspend fun review(@Body body: ReviewRequestDto): ReviewResponseDto
}
