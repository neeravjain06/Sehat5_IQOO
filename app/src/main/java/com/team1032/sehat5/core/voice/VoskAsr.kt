package com.team1032.sehat5.core.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.AsrResult
import com.team1032.sehat5.core.model.PerfSink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import kotlin.coroutines.resume

/**
 * Offline, grammar-limited Hindi speech (TECH_STACK §2, §7.6) with Vosk.
 * - The model is unpacked from assets once and loaded in the background at app start ([prepare]).
 * - Only words with confidence ≥ [MIN_CONF] are kept; the rest are dropped, so the caller sees
 *   either a confident answer or nothing (and the tap grid is always there).
 * - Audio is processed in memory and never stored (rule 2).
 * If the model or mic permission is missing, [listen] returns "nothing heard" and the app runs on taps.
 */
class VoskAsr(private val context: Context, private val perf: PerfSink? = null) : Asr {
    @Volatile private var model: Model? = null
    private val loadLock = Mutex()

    val ready: Boolean get() = model != null

    suspend fun prepare() = loadLock.withLock {
        if (model != null) return@withLock
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = unpack()
                if (dir == null) {
                    Log.w(TAG, "asr: no Vosk model in assets/$ASSET_DIR (run scripts/fetch_models.sh); taps only")
                } else {
                    val t0 = System.currentTimeMillis()
                    model = Model(dir.absolutePath)
                    Log.i(TAG, "asr: model loaded in ${System.currentTimeMillis() - t0} ms")
                }
            }.onFailure { Log.e(TAG, "asr: model load failed; taps only", it) }
        }
    }

    override suspend fun listen(grammar: List<String>, timeoutMs: Long): AsrResult {
        val m = model ?: return NOTHING
        // The bundled model is Hindi only; in English the app is tap-only (decision 12-18).
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en")) return NOTHING
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return NOTHING
        val t0 = System.currentTimeMillis()
        val rec = Recognizer(m, SAMPLE_RATE, Grammars.json(grammar)).apply { setWords(true) }
        val service = SpeechService(rec, SAMPLE_RATE)
        return try {
            suspendCancellableCoroutine { cont ->
                fun finish(r: AsrResult) {
                    if (!cont.isActive) return
                    service.stop()
                    val ms = System.currentTimeMillis() - t0
                    perf?.mark("asr", mapOf("asrMs" to ms))  // PerfLogger summary: mean ASR latency
                    Log.d(TAG, "asr: '${r.text}' conf=${r.confidence} in $ms ms")
                    cont.resume(r)
                }
                service.startListening(object : RecognitionListener {
                    override fun onPartialResult(hypothesis: String?) = Unit
                    override fun onResult(hypothesis: String?) { parse(hypothesis)?.let { finish(it) } }
                    override fun onFinalResult(hypothesis: String?) = finish(parse(hypothesis) ?: NOTHING)
                    override fun onError(e: Exception?) { Log.w(TAG, "asr: error", e); finish(NOTHING) }
                    override fun onTimeout() = finish(NOTHING)
                }, timeoutMs.toInt())
                cont.invokeOnCancellation { service.cancel() }  // user tapped instead: stop the mic now
            }
        } finally {
            service.shutdown()
            rec.close()
        }
    }

    /** Keeps confident, real words; returns null when nothing usable was heard yet, or while the app itself is talking. */
    private fun parse(hypothesis: String?): AsrResult? {
        if (!VoiceGate.open()) { Log.d(TAG, "asr: ignored while the app speaks"); return null }
        val words = runCatching { JSONObject(hypothesis ?: return null).optJSONArray("result") }.getOrNull() ?: return null
        val kept = (0 until words.length()).map { words.getJSONObject(it) }
            .filter { it.optString("word") != Grammars.UNK && it.optDouble("conf", 0.0) >= MIN_CONF }
        if (kept.isEmpty()) return null
        return AsrResult(kept.joinToString(" ") { it.getString("word") }, kept.map { it.getDouble("conf") }.average().toFloat())
    }

    /** Copies the model folder from assets to private storage once (a marker file records it). */
    private fun unpack(): File? {
        val names = context.assets.list(ASSET_DIR) ?: return null
        if (names.isEmpty()) return null
        val dest = File(context.noBackupFilesDir, "vosk-hi")
        val marker = File(dest, ".unpacked-" + ASSET_DIR.substringAfterLast('/'))
        if (marker.exists()) return dest
        dest.deleteRecursively()
        copyAssets(ASSET_DIR, dest)
        marker.createNewFile()
        return dest
    }

    private fun copyAssets(path: String, to: File) {
        val children = context.assets.list(path).orEmpty()
        if (children.isEmpty()) {
            to.parentFile?.mkdirs()
            context.assets.open(path).use { input -> to.outputStream().use { input.copyTo(it) } }
        } else {
            to.mkdirs()
            children.forEach { copyAssets("$path/$it", File(to, it)) }
        }
    }

    companion object {
        const val ASSET_DIR = "models/vosk-model-small-hi-0.22"
        const val SAMPLE_RATE = 16000f
        /** TECH_STACK §7.6: accept only confidence ≥ 0.6. */
        const val MIN_CONF = 0.6
        val NOTHING = AsrResult(null, 0f)
    }
}
