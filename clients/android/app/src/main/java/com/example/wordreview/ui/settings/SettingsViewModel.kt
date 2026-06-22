package com.example.wordreview.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.local.SettingsDataStore
import com.example.wordreview.data.repository.ReviewRepository
import com.example.wordreview.di.BaseUrlHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class SettingsUiState(
    val baseUrlInput: String = "",
    val baseUrlSaved: String = "",
    val speechRate: Float = SettingsDataStore.DEFAULT_SPEECH_RATE,
    val savedTick: Boolean = false,
    val pingInFlight: Boolean = false,
    val pingResult: PingResult? = null,
)

sealed class PingResult {
    data class Ok(val today: String) : PingResult()
    data class Failed(val message: String) : PingResult()
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsDataStore,
    private val baseUrlHolder: BaseUrlHolder,
    private val repository: ReviewRepository,
) : ViewModel() {

    private val baseUrlInput = MutableStateFlow("")
    private val savedTick = MutableStateFlow(false)
    private val pingInFlight = MutableStateFlow(false)
    private val pingResult = MutableStateFlow<PingResult?>(null)

    private val allState = combine(
        listOf(
            settings.baseUrl,
            settings.speechRate,
            baseUrlInput,
            savedTick,
            pingInFlight,
            pingResult,
        )
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SettingsUiState(
            baseUrlInput = (values[2] as String).ifBlank { values[0] as String },
            baseUrlSaved = values[0] as String,
            speechRate = values[1] as Float,
            savedTick = values[3] as Boolean,
            pingInFlight = values[4] as Boolean,
            pingResult = values[5] as PingResult?,
        )
    }

    val state: StateFlow<SettingsUiState> = allState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(baseUrlSaved = SettingsDataStore.DEFAULT_BASE_URL),
    )

    init {
        viewModelScope.launch {
            settings.baseUrl.collect { url -> baseUrlHolder.set(url) }
        }
    }

    fun editBaseUrl(value: String) {
        baseUrlInput.value = value
        savedTick.value = false
    }

    fun saveBaseUrl() {
        viewModelScope.launch {
            val trimmed = baseUrlInput.value.trim()
            settings.setBaseUrl(trimmed)
            baseUrlHolder.set(trimmed)
            savedTick.value = true
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settings.setSpeechRate(rate) }
    }

    fun ping() {
        viewModelScope.launch {
            pingInFlight.value = true
            val outcome = runCatching { repository.ping() }
            pingResult.value = outcome.fold(
                onSuccess = { ok ->
                    if (ok) PingResult.Ok(LocalDate.now().toString())
                    else PingResult.Failed("server 响应非 OK")
                },
                onFailure = { PingResult.Failed(it.message ?: "无法连接") },
            )
            pingInFlight.value = false
        }
    }
}
