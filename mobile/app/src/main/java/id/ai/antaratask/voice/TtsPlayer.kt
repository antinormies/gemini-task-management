package id.ai.antaratask.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

/**
 * Short spoken confirmations in UK English.
 *
 * The engine is pinned to Google's TTS package because vendor engines often
 * ship no en-GB voice; when Google TTS is absent the platform default engine is
 * used instead. If even that has no en-GB data we degrade to en-US rather than
 * going silent.
 */
class TtsPlayer(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var engine: TextToSpeech? = null
    private var requestedGoogle = true
    private var ready = false
    private var released = false

    var muted: Boolean = false
        set(value) {
            field = value
            if (value) engine?.stop()
        }

    init {
        engine = TextToSpeech(appContext, this, GOOGLE_TTS_ENGINE)
    }

    override fun onInit(status: Int) {
        // The callback can fire before the constructor returns, so defer until
        // `engine` is assigned.
        mainHandler.post { onEngineInit(status) }
    }

    private fun onEngineInit(status: Int) {
        if (released) return
        if (status != TextToSpeech.SUCCESS) {
            // Google TTS may be installed but disabled or missing data. Retry
            // once with the platform default engine.
            if (requestedGoogle) {
                requestedGoogle = false
                engine?.shutdown()
                engine = TextToSpeech(appContext, this)
            }
            return
        }
        val tts = engine ?: return
        applyUkEnglish(tts)
        ready = true
    }

    private fun applyUkEnglish(tts: TextToSpeech) {
        val uk = Locale.UK
        val result = runCatching { tts.setLanguage(uk) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (result < TextToSpeech.LANG_AVAILABLE) {
            runCatching { tts.language = Locale.US }
            return
        }
        // Pin an on-device en-GB voice when one is installed; a network voice
        // would break offline confirmations, so the engine default is better.
        runCatching { pickVoice(tts, uk)?.let { tts.voice = it } }
    }

    private fun pickVoice(tts: TextToSpeech, locale: Locale): Voice? =
        runCatching { tts.voices }.getOrNull()
            ?.filter {
                it.locale.language == locale.language &&
                    it.locale.country == locale.country &&
                    !it.isNetworkConnectionRequired
            }
            ?.minByOrNull { it.name }

    fun speak(text: String) {
        val tts = engine ?: return
        if (!ready || muted || text.isBlank()) return
        tts.speak(text.take(220), TextToSpeech.QUEUE_FLUSH, null, "gtm-confirm")
    }

    fun shutdown() {
        released = true
        ready = false
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    private companion object {
        /** Google's engine is the one that reliably carries an en-GB voice. */
        const val GOOGLE_TTS_ENGINE = "com.google.android.tts"
    }
}
