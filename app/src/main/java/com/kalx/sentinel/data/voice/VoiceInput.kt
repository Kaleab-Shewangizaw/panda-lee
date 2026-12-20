package com.kalx.sentinel.data.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ListenState { IDLE, LISTENING, PROCESSING }

/**
 * Speech to text with Android's SpeechRecognizer. Prefers the on-device
 * recognizer (Android 12+, audio never leaves the phone); if the phone has none,
 * or its language pack isn't installed, it falls back to the system recognizer,
 * which may use the speech provider's servers. [onDevice] says which is in use.
 * Must be used from the main thread.
 */
class VoiceInput(context: Context) {
    private val app = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var triedFallback = false

    private val _state = MutableStateFlow(ListenState.IDLE)
    val state: StateFlow<ListenState> = _state.asStateFlow()
    /** Input loudness, 0..1, for the animation. */
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()
    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial.asStateFlow()
    private val _onDevice = MutableStateFlow(false)
    val onDevice: StateFlow<Boolean> = _onDevice.asStateFlow()

    private var onResult: (String) -> Unit = {}
    private var onError: (String) -> Unit = {}

    private fun onDeviceAvailable() = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(app)

    fun isAvailable(): Boolean = onDeviceAvailable() || SpeechRecognizer.isRecognitionAvailable(app)

    fun start(onResult: (String) -> Unit, onError: (String) -> Unit) {
        this.onResult = onResult
        this.onError = onError
        triedFallback = false
        begin(preferOnDevice = true)
    }

    private fun begin(preferOnDevice: Boolean) {
        release()
        usingOnDevice = preferOnDevice && onDeviceAvailable()
        _onDevice.value = usingOnDevice
        val r = try {
            if (usingOnDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(app)
            else SpeechRecognizer.createSpeechRecognizer(app)
        } catch (e: Exception) {
            Log.w(TAG, "No recognizer", e)
            onError("Speech recognition isn't available on this phone.")
            return
        }
        recognizer = r
        r.setRecognitionListener(listener)
        _partial.value = ""
        _level.value = 0f
        _state.value = ListenState.LISTENING
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName),
        )
    }

    /** Stop listening and recognise what was said so far. */
    fun stop() {
        recognizer?.stopListening()
    }

    fun cancel() {
        recognizer?.cancel()
        release()
        _state.value = ListenState.IDLE
        _level.value = 0f
    }

    private fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) {
            // Typical range is about -2..10 dB.
            _level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            _state.value = ListenState.PROCESSING
            _level.value = 0f
        }
        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { _partial.value = it }
        }
        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            release()
            _state.value = ListenState.IDLE
            if (text.isBlank()) onError("I didn't hear anything.") else {
                _partial.value = text
                onResult(text)
            }
        }
        override fun onError(error: Int) {
            Log.i(TAG, "Recognizer error $error (onDevice=$usingOnDevice)")
            // On-device model missing for this language, or busy: try the system recognizer once.
            val retryable = error == 12 /* LANGUAGE_NOT_SUPPORTED */ || error == 13 /* LANGUAGE_UNAVAILABLE */ ||
                error == SpeechRecognizer.ERROR_SERVER || error == SpeechRecognizer.ERROR_CLIENT
            if (usingOnDevice && !triedFallback && retryable && SpeechRecognizer.isRecognitionAvailable(app)) {
                triedFallback = true
                begin(preferOnDevice = false)
                return
            }
            release()
            _state.value = ListenState.IDLE
            _level.value = 0f
            onError(
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that. Tap the orb and try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "SENTINEL needs microphone access to listen."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech recognition needs a connection on this phone. Install an offline speech pack in Android settings to use it offline."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech recognizer is busy. Try again in a moment."
                    else -> "Speech recognition failed (error $error). Try again."
                },
            )
        }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        const val TAG = "SentinelVoice"
    }
}
