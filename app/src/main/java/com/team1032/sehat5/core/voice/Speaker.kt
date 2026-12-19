package com.team1032.sehat5.core.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.team1032.sehat5.TAG
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

/**
 * Speaks a line aloud. Recorded Hindi prompts (res/raw) are the main path once recorded
 * (TECH_STACK §2); until then, and for any line without a recording, the phone's offline TTS
 * speaks it. Captions are always shown on screen too, so a missing voice never blocks a step.
 */
class Speaker(context: Context) {
    private var ready = false
    private var pending: Pair<String, Locale>? = null
    private var tts: TextToSpeech? = null

    private val waiting = ConcurrentHashMap<String, Continuation<Unit>>()

    /** null until the engine has started; then whether this phone can speak Hindi (else captions only). */
    val hindiVoice = kotlinx.coroutines.flow.MutableStateFlow<Boolean?>(null)
    private var seq = 0

    /** The last line spoken, for "hear again" during the check. */
    @Volatile private var last: Pair<String, Locale>? = null

    /** Says the last line again (the check's "फिर से सुनें"). Vosk ignores it via [VoiceGate]. */
    fun repeatLast() { last?.let { (t, l) -> say(t, l) } }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = VoiceGate.speaking(id)
                override fun onDone(id: String?) { VoiceGate.done(id); id?.let { waiting.remove(it)?.resume(Unit) } }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { VoiceGate.done(id); id?.let { waiting.remove(it)?.resume(Unit) } }
                override fun onStop(id: String?, interrupted: Boolean) { VoiceGate.done(id); id?.let { waiting.remove(it)?.resume(Unit) } }
            })
            if (!ready) Log.w(TAG, "voice: TTS unavailable ($status), captions only")
            hindiVoice.value = ready && tts?.isLanguageAvailable(Locale("hi", "IN"))?.let { it >= TextToSpeech.LANG_AVAILABLE } == true
            pending?.let { (t, l) -> say(t, l) }
            pending = null
        }
    }

    /** Speaks [text], interrupting anything already playing. */
    fun say(text: String, locale: Locale = currentLocale()) {
        last = text to locale
        val engine = tts ?: return
        if (!ready) { pending = text to locale; return }
        val res = engine.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "voice: no TTS voice for $locale, captions only")
            return
        }
        engine.setSpeechRate(0.85f)  // a little slower for older listeners
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "s${seq++}")
    }

    /**
     * Speaks [text] and returns when it has finished, so the mic opens only after the prompt
     * (otherwise Vosk would hear the app's own voice). Returns at once if there is no voice.
     */
    suspend fun sayAndWait(text: String, locale: Locale = currentLocale()) {
        last = text to locale
        pending = null
        // Opened from a reminder, the app starts cold and the engine needs a moment: wait, don't skip the line.
        if (!ready) withTimeoutOrNull(READY_MS) { hindiVoice.first { it != null } }
        val engine = tts
        if (engine == null || !ready || !voiceFor(engine, locale)) return
        val id = "w${seq++}"
        // Some engines never report the end of a line; the step must go on anyway.
        withTimeoutOrNull(5_000L + text.length * 200L) {
            suspendCancellableCoroutine { cont ->
                waiting[id] = cont
                cont.invokeOnCancellation { waiting.remove(id); engine.stop() }
                engine.setSpeechRate(0.85f)
                if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) waiting.remove(id)?.resume(Unit)
            }
        }
    }

    private fun voiceFor(engine: TextToSpeech, locale: Locale): Boolean {
        val res = engine.setLanguage(locale)
        return res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
    }

    fun stop() { tts?.stop(); VoiceGate.done(null) }

    fun shutdown() {
        tts?.shutdown(); tts = null; ready = false
        VoiceGate.done(null)  // no callback will come for a line that was cut off here
        waiting.keys.toList().forEach { waiting.remove(it)?.resume(Unit) }
    }

    private companion object { const val READY_MS = 4_000L }

    private fun currentLocale(): Locale {
        val tag = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return if (tag.startsWith("en")) Locale("en", "IN") else Locale("hi", "IN")
    }
}
