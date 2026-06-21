package com.example.wordreview.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.local.SettingsDataStore
import com.example.wordreview.di.BaseUrlHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val baseUrlInput: String = "",
    val baseUrlSaved: String = "",
    val speechRate: Float = SettingsDataStore.DEFAULT_SPEECH_RATE,
    val savedTick: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsDataStore,
    private val baseUrlHolder: BaseUrlHolder,
) : ViewModel() {

    private val baseUrlInput = MutableStateFlow("")
    private val savedTick = MutableStateFlow(false)

    val state: StateFlow<SettingsUiState> = combine(
        settings.baseUrl,
        settings.speechRate,
        baseUrlInput,
        savedTick,
    ) { savedUrl, rate, draft, tick ->
        SettingsUiState(
            baseUrlInput = draft.ifBlank { savedUrl },
            baseUrlSaved = savedUrl,
            speechRate = rate,
            savedTick = tick,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(baseUrlSaved = BaseUrlHolder.DEFAULT),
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
            settings.setBaseUrl(baseUrlInput.value.trim())
            baseUrlHolder.set(baseUrlInput.value.trim())
            savedTick.value = true
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settings.setSpeechRate(rate) }
    }
}
