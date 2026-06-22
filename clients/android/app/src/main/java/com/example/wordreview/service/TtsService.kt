package com.example.wordreview.service

import android.content.Context
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TtsService @Inject constructor(@ApplicationContext context: Context) {

    private var engine: TextToSpeech? = null
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                selectEnglishVoice()
                _ready.value = true
            }
        }
    }

    private fun selectEnglishVoice() {
        val tts = engine ?: return
        tts.language = Locale.US
        val voices = tts.voices ?: return
        val englishVoices = voices.filter {
            it.locale?.language?.equals("en", ignoreCase = true) == true
        }
        val preferred = englishVoices.firstOrNull {
            PREFERRED_VOICE_PATTERN.containsMatchIn(it.name)
        } ?: englishVoices.firstOrNull { it.locale == Locale.US }
            ?: englishVoices.firstOrNull()
        preferred?.let { tts.voice = it }
    }

    fun speak(text: String, rate: Float) {
        val tts = engine ?: return
        if (text.isBlank()) return
        tts.stop()
        tts.setSpeechRate(rate.coerceIn(0.4f, 1.6f))
        tts.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
        _ready.value = false
    }

    companion object {
        private val PREFERRED_VOICE_PATTERN =
            Regex(
                "samantha|victoria|alex|allison|kate|jenny|aria|guy|natural|premium|enhanced|neural",
                RegexOption.IGNORE_CASE,
            )
        private const val UTTERANCE_ID = "word-review-tts"
    }
}
