package com.example.wordreview.ui.bank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.repository.ReviewRepository
import com.example.wordreview.data.repository.ReviewStats
import com.example.wordreview.domain.model.ReviewItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BankUiState(
    val loading: Boolean = true,
    val items: List<ReviewItem> = emptyList(),
    val stats: ReviewStats? = null,
    val query: String = "",
    val errorMessage: String? = null,
) {
    val visible: List<ReviewItem>
        get() {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return items
            return items.filter {
                it.word.lowercase().contains(q) ||
                    it.episode.lowercase().contains(q) ||
                    it.sentence.lowercase().contains(q) ||
                    it.storyAnswer.lowercase().contains(q)
            }
        }
}

@HiltViewModel
class BankViewModel @Inject constructor(
    private val repository: ReviewRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BankUiState())
    val state: StateFlow<BankUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching { repository.state() }
                .onSuccess { result ->
                    _state.update {
                        it.copy(
                            loading = false,
                            items = result.items.sortedBy { item -> item.no },
                            stats = result.stats,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(loading = false, errorMessage = err.message ?: "加载失败")
                    }
                }
        }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
    }
}
