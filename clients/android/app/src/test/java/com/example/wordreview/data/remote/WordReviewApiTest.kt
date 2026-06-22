package com.example.wordreview.data.remote

import com.example.wordreview.data.model.ReviewRequestDto
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import okhttp3.MediaType.Companion.toMediaType

class WordReviewApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: WordReviewApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = Json { ignoreUnknownKeys = true }
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(WordReviewApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun state_hitsApiStatePath() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "today": "2026-06-21",
                      "stats": {"total": 1, "due": 1, "new": 1, "learned": 0, "shaky": 0, "needs_review": 0},
                      "items": [
                        {"id": "a", "no": 1, "word": "rainbow", "confidence": "checked"}
                      ]
                    }
                    """.trimIndent()
                )
        )

        val response = api.state()
        val request = server.takeRequest()

        assertEquals("GET /api/state HTTP/1.1", request.requestLine)
        assertEquals(1, response.items.size)
        assertEquals("rainbow", response.items.first().word)
    }

    @Test
    fun session_passesLimitAsQuery() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "today": "2026-06-21", "limit": 5, "items": [],
                      "stats": {"total": 0, "due": 0, "new": 0, "learned": 0, "shaky": 0, "needs_review": 0},
                      "remaining_due": 0, "next_due": null
                    }
                    """.trimIndent()
                )
        )

        api.session(limit = 5)
        val request = server.takeRequest()
        assertTrue(request.path!!.startsWith("/api/session?"))
        assertTrue(request.path!!.contains("limit=5"))
    }

    @Test
    fun review_postsExpectedBody() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "item_id": "abc", "rating": "good",
                      "next_due": "2026-06-22", "interval_days": 1,
                      "progress": {"box": 1, "step": 1, "streak": 1, "due": "2026-06-22",
                                   "last_review": "2026-06-21T10:00:00", "last_rating": "good",
                                   "last_interval_days": 1, "same_day_retry": false, "reviews": []}
                    }
                    """.trimIndent()
                )
        )

        val response = api.review(ReviewRequestDto(itemId = "abc", rating = "good", retryDone = false))
        val request = server.takeRequest()

        assertEquals("POST /api/review HTTP/1.1", request.requestLine)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"item_id\":\"abc\""))
        assertTrue(body.contains("\"rating\":\"good\""))

        assertEquals("abc", response.itemId)
        assertEquals(1, response.intervalDays)
        assertEquals(1, response.progress.step)
    }

    @Test
    fun health_returnsOkVersion() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok": true, "version": 1, "today": "2026-06-21"}""")
        )
        val response = api.health()
        val request = server.takeRequest()
        assertEquals("GET /api/health HTTP/1.1", request.requestLine)
        assertTrue(response.ok)
        assertEquals(1, response.version)
    }
}
