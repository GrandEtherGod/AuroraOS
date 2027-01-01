package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed interface VoiceReadoutState {
    data object Initializing : VoiceReadoutState
    data object Ready : VoiceReadoutState
    data class Speaking(val excerpt: String) : VoiceReadoutState
    data class Unavailable(val reason: String) : VoiceReadoutState
}

/**
 * On-device Android TextToSpeech controller mirroring written chronicles and status receipts.
 * Requires zero network permissions or external SDKs. Surfaces honest errors if TTS is missing.
 */
class VoiceReadoutController(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow<VoiceReadoutState>(VoiceReadoutState.Initializing)
    val state: StateFlow<VoiceReadoutState> = _state.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            _state.value = VoiceReadoutState.Unavailable(
                "On-device TTS initialization threw: ${e.localizedMessage ?: "engine missing"}"
            )
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _state.value = VoiceReadoutState.Unavailable(
                "No Android TextToSpeech voice engine available on this device/emulator."
            )
            return
        }
        val engine = tts
        if (engine == null) {
            _state.value = VoiceReadoutState.Unavailable("TextToSpeech engine handle was null.")
            return
        }
        val langResult = engine.setLanguage(Locale.US)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.value = VoiceReadoutState.Unavailable(
                "English TTS voice data is not installed on this device."
            )
            return
        }
        engine.setSpeechRate(0.98f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // State already set when speak() is called.
            }

            override fun onDone(utteranceId: String?) {
                _state.value = VoiceReadoutState.Ready
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _state.value = VoiceReadoutState.Unavailable(
                    "Spoken readout playback failed on this device."
                )
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _state.value = VoiceReadoutState.Unavailable(
                    "Spoken readout error (code $errorCode) — written transcript remains shown verbatim."
                )
            }
        })
        _state.value = VoiceReadoutState.Ready
    }

    fun speak(text: String): Boolean {
        val current = _state.value
        val engine = tts
        if (engine == null || current is VoiceReadoutState.Unavailable) {
            return false
        }
        if (current is VoiceReadoutState.Initializing) {
            _state.value = VoiceReadoutState.Unavailable("TTS engine is still initializing; retry shortly.")
            return false
        }
        val clean = text.trim()
        if (clean.isEmpty()) return false
        val id = "aurora-${UUID.randomUUID()}"
        val res = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id)
        return if (res == TextToSpeech.SUCCESS) {
            _state.value = VoiceReadoutState.Speaking(clean.take(72))
            true
        } else {
            _state.value = VoiceReadoutState.Unavailable("TTS speak() rejected request (code $res).")
            false
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        if (_state.value is VoiceReadoutState.Speaking) {
            _state.value = VoiceReadoutState.Ready
        }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
