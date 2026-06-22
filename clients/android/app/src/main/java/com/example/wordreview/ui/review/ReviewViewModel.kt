package com.example.wordreview.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.repository.ReviewOutcome
import com.example.wordreview.data.repository.ReviewRepository
import com.example.wordreview.data.repository.ReviewSession
import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.scheduler.ReviewScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class LoadStatus { Idle, Loading, Ready, Error }

data class ReviewUiState(
    val status: LoadStatus = LoadStatus.Idle,
    val session: ReviewSession? = null,
    val queue: List<ReviewItem> = emptyList(),
    val currentIndex: Int = 0,
    val revealAnswer: Boolean = false,
    val errorMessage: String? = null,
    val submitting: Boolean = false,
) {
    val currentItem: ReviewItem?
        get() = queue.getOrNull(currentIndex)

    val finished: Boolean
        get() = queue.isNotEmpty() && currentIndex >= queue.size
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val repository: ReviewRepository,
    private val scheduler: ReviewScheduler,
) : ViewModel() {

    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()

    init {
        loadSession()
    }

    fun loadSession() {
        _state.update { it.copy(status = LoadStatus.Loading, errorMessage = null) }
        viewModelScope.launch {
            runCatching { repository.session(limit = 12) }
                .onSuccess { session -> applySession(session) }
                .onFailure { err ->
                    _state.update {
                        it.copy(status = LoadStatus.Error, errorMessage = err.message ?: "加载失败")
                    }
                }
        }
    }

    fun reveal() {
        _state.update { it.copy(revealAnswer = true) }
    }

    fun rate(rating: Rating) {
        val current = _state.value.currentItem ?: return
        val retryDone = current.progress.sameDayRetry
        _state.update { it.copy(submitting = true) }

        // Optimistic local prediction so the UI updates immediately.
        val optimistic = scheduler.applyRating(
            progress = current.progress,
            rating = rating,
            today = LocalDate.now(),
            retryDone = retryDone,
        )
        _state.update { ui ->
            ui.copy(
                queue = ui.queue.toMutableList().apply {
                    set(ui.currentIndex, current.copy(progress = optimistic))
                },
            )
        }

        viewModelScope.launch {
            val outcome: Result<ReviewOutcome> = runCatching {
                repository.submitReview(current.id, rating, retryDone)
            }
            outcome
                .onSuccess { result ->
                    _state.update { ui ->
                        ui.copy(
                            queue = ui.queue.toMutableList().apply {
                                set(ui.currentIndex, current.copy(progress = result.progress))
                            },
                            submitting = false,
                            revealAnswer = false,
                            currentIndex = ui.currentIndex + 1,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            submitting = false,
                            errorMessage = err.message ?: "提交失败",
                        )
                    }
                }
        }
    }

    fun skip() {
        _state.update { it.copy(revealAnswer = false, currentIndex = it.currentIndex + 1) }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun applySession(session: ReviewSession) {
        _state.update {
            it.copy(
                status = LoadStatus.Ready,
                session = session,
                queue = session.items,
                currentIndex = 0,
                revealAnswer = false,
            )
        }
    }
}
