package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import com.example.wordreview.data.local.SettingsDataStore
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.service.TtsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AudioControlsViewModel @Inject constructor(
    val tts: TtsService,
    private val settings: SettingsDataStore,
) : ViewModel() {
    private val _rate = MutableStateFlow(SettingsDataStore.DEFAULT_SPEECH_RATE)
    val rate: StateFlow<Float> = _rate.asStateFlow()

    init {
        viewModelScope.launch {
            settings.speechRate.collect { value -> _rate.value = value }
        }
    }

    fun speak(text: String) {
        viewModelScope.launch { tts.speak(text, _rate.value) }
    }

    fun stop() {
        tts.stop()
    }
}

@Composable
fun AudioControls(
    item: ReviewItem,
    viewModel: AudioControlsViewModel = hiltViewModel(),
) {
    val rate by viewModel.rate.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AssistChip(
            onClick = { viewModel.speak(item.word) },
            label = { Text("单词") },
            leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
            colors = AssistChipDefaults.assistChipColors(
                leadingIconContentColor = MaterialTheme.colorScheme.primary,
            ),
        )
        AssistChip(
            onClick = {
                if (item.sentence.isNotBlank()) viewModel.speak(item.sentence)
            },
            label = { Text("原句") },
            leadingIcon = { Icon(Icons.Filled.Campaign, contentDescription = null) },
            colors = AssistChipDefaults.assistChipColors(
                leadingIconContentColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}
