package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class LiveVoicePhase {
    IDLE,
    SPEAKING,
    LISTENING,
    THINKING
}

/**
 * Clean Android TextToSpeech + SpeechRecognizer controller tuned for Uzbek (uz-UZ)
 * with graceful fallback when an Uzbek voice pack isn't installed on the device.
 */
class AlderVoiceAssistant(private val context: Context) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var onUtteranceDoneCallback: (() -> Unit)? = null
    private var onFinalSpeechResultCallback: ((String) -> Unit)? = null

    private val _ttsReady = MutableStateFlow(false)
    val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _phase = MutableStateFlow(LiveVoicePhase.IDLE)
    val phase: StateFlow<LiveVoicePhase> = _phase.asStateFlow()

    private val _partialUserText = MutableStateFlow("")
    val partialUserText: StateFlow<String> = _partialUserText.asStateFlow()

    private val _aiCaptionText = MutableStateFlow("")
    val aiCaptionText: StateFlow<String> = _aiCaptionText.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private var pendingIntroText: String? = null
    private var pendingIntroDone: (() -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (_: Exception) {
            _ttsReady.value = false
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _ttsReady.value = false
            return
        }
        val engine = tts ?: return
        configureBestLocale(engine)
        engine.setSpeechRate(0.98f)
        engine.setPitch(1.02f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId?.startsWith("live_") == true) {
                        _phase.value = LiveVoicePhase.SPEAKING
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId == _speakingMessageId.value) {
                        _speakingMessageId.value = null
                    }
                    val cb = onUtteranceDoneCallback
                    if (utteranceId?.startsWith("live_") == true) {
                        onUtteranceDoneCallback = null
                        cb?.invoke()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId == _speakingMessageId.value) {
                        _speakingMessageId.value = null
                    }
                    val cb = onUtteranceDoneCallback
                    if (utteranceId?.startsWith("live_") == true) {
                        onUtteranceDoneCallback = null
                        cb?.invoke()
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    if (utteranceId == _speakingMessageId.value) {
                        _speakingMessageId.value = null
                    }
                    val cb = onUtteranceDoneCallback
                    if (utteranceId?.startsWith("live_") == true) {
                        onUtteranceDoneCallback = null
                        cb?.invoke()
                    }
                }
            }
        })
        _ttsReady.value = true

        // Play queued intro if live overlay opened before TTS finished initializing
        val intro = pendingIntroText
        val introCb = pendingIntroDone
        pendingIntroText = null
        pendingIntroDone = null
        if (!intro.isNullOrBlank()) {
            speakLive(intro, introCb)
        }
    }

    private fun configureBestLocale(engine: TextToSpeech) {
        val candidates = listOf(
            Locale.forLanguageTag("uz-UZ"),
            Locale.forLanguageTag("uz"),
            Locale.forLanguageTag("tr-TR"),
            Locale.forLanguageTag("ru-RU"),
            Locale.getDefault()
        )
        for (locale in candidates) {
            val res = try {
                engine.isLanguageAvailable(locale)
            } catch (_: Exception) {
                TextToSpeech.LANG_NOT_SUPPORTED
            }
            if (res == TextToSpeech.LANG_AVAILABLE ||
                res == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                res == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
            ) {
                engine.language = locale
                return
            }
        }
    }

    fun cleanTextForSpeech(raw: String): String {
        return raw
            .replace(Regex("""```[\s\S]*?```"""), " kod bloki ")
            .replace(Regex("""<file[\s\S]*?</file>"""), " fayl tayyorlandi ")
            .replace(Regex("""<thinking>[\s\S]*?</thinking>"""), "")
            .replace(Regex("""<generate_image>[\s\S]*?</generate_image>"""), " rasm tayyorlanmoqda ")
            .replace(Regex("""[#*_`>~]"""), "")
            .replace(Regex("""\[(.*?)]\(.*?\)"""), "$1")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(1_600)
    }

    fun toggleReadMessage(messageId: String, rawText: String) {
        if (_speakingMessageId.value == messageId) {
            stopSpeaking()
            return
        }
        val clean = cleanTextForSpeech(rawText)
        if (clean.isBlank()) return
        val engine = tts
        if (!_ttsReady.value || engine == null) {
            _voiceError.value = "Ovozli o'qish (TTS) tizimi hali tayyor emas."
            return
        }
        stopListening()
        _speakingMessageId.value = messageId
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, messageId)
    }

    fun speakLive(text: String, onDone: (() -> Unit)? = null) {
        val clean = cleanTextForSpeech(text)
        _aiCaptionText.value = clean
        _voiceError.value = null
        _phase.value = LiveVoicePhase.SPEAKING
        stopListening()

        val engine = tts
        if (!_ttsReady.value || engine == null) {
            pendingIntroText = clean
            pendingIntroDone = onDone
            mainHandler.postDelayed({
                if (!_ttsReady.value && pendingIntroText == clean) {
                    pendingIntroText = null
                    pendingIntroDone = null
                    onDone?.invoke()
                }
            }, 3_200L)
            return
        }

        onUtteranceDoneCallback = onDone
        val utteranceId = "live_${UUID.randomUUID()}"
        val res = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (res == TextToSpeech.ERROR) {
            onUtteranceDoneCallback = null
            onDone?.invoke()
        }
    }

    fun setThinking(caption: String = "Alder o'ylamoqda...") {
        stopListening()
        _aiCaptionText.value = caption
        _phase.value = LiveVoicePhase.THINKING
        _rmsLevel.value = 0f
    }

    fun setIdle() {
        _phase.value = LiveVoicePhase.IDLE
        _rmsLevel.value = 0f
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun startListening(onFinalResult: (String) -> Unit) {
        mainHandler.post {
            _voiceError.value = null
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceError.value = "Qurilmada ovozni tanish xizmati topilmadi."
                _phase.value = LiveVoicePhase.IDLE
                return@post
            }
            stopSpeaking()
            onFinalSpeechResultCallback = onFinalResult
            _partialUserText.value = ""
            _phase.value = LiveVoicePhase.LISTENING

            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _phase.value = LiveVoicePhase.LISTENING
                            _voiceError.value = null
                        }

                        override fun onBeginningOfSpeech() {
                            _phase.value = LiveVoicePhase.LISTENING
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            _rmsLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() {
                            _rmsLevel.value = 0f
                        }

                        override fun onError(error: Int) {
                            _rmsLevel.value = 0f
                            val msg = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Mikrofon yozishda xatolik."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    "Ovozni tanish uchun internet aloqasi kerak."
                                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon ruxsati berilmagan."
                                else -> "Ovozni tushunib bo'lmadi. Yana bir bor gapiring."
                            }
                            if (msg != null) {
                                _voiceError.value = msg
                            }
                            _phase.value = LiveVoicePhase.IDLE
                        }

                        override fun onResults(results: Bundle?) {
                            _rmsLevel.value = 0f
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull()?.trim().orEmpty()
                            if (text.isNotBlank()) {
                                _partialUserText.value = text
                                val cb = onFinalSpeechResultCallback
                                onFinalSpeechResultCallback = null
                                cb?.invoke(text)
                            } else {
                                _phase.value = LiveVoicePhase.IDLE
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                ?.trim()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                _partialUserText.value = partial
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "uz-UZ")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {
                _voiceError.value = "Mikrofonni ishga tushirib bo'lmadi."
                _phase.value = LiveVoicePhase.IDLE
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            onFinalSpeechResultCallback = null
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            _rmsLevel.value = 0f
        }
    }

    fun stopSpeaking() {
        onUtteranceDoneCallback = null
        pendingIntroText = null
        pendingIntroDone = null
        _speakingMessageId.value = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun stopAll() {
        stopListening()
        stopSpeaking()
        _phase.value = LiveVoicePhase.IDLE
        _partialUserText.value = ""
        _aiCaptionText.value = ""
        _voiceError.value = null
    }

    fun release() {
        stopAll()
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }
}
