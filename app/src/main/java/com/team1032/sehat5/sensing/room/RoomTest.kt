package com.team1032.sehat5.sensing.room

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.sqrt

/** The room level for this check. The hearing step lowers its quality when the room was noisy (PRD §5.1). */
object RoomNoise {
    /** Tune on the phone (TECH_STACK §7.3). */
    const val THRESHOLD_DBFS = -35.0
    const val FLOOR_DBFS = -100.0

    @Volatile var lastDbfs: Double? = null
    /** Set when the person chose to carry on in a noisy room. */
    @Volatile var penalised = false

    fun dbfs(pcm: ShortArray, n: Int = pcm.size): Double {
        if (n <= 0) return FLOOR_DBFS
        var sum = 0.0
        for (i in 0 until n) { val s = pcm[i] / 32768.0; sum += s * s }
        val rms = sqrt(sum / n)
        return if (rms <= 0) FLOOR_DBFS else (20 * log10(rms)).coerceAtLeast(FLOOR_DBFS)
    }
}

/** Step 1: 2 s of mic level (PRD §5.1). Audio stays in memory for the RMS and is never stored. */
class RoomTest : MeasurementTest {
    override val id = "room"

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        val ctx = LocalContext.current
        val speaker = LocalSpeaker.current
        var attempt by remember { mutableIntStateOf(0) }
        var level by remember { mutableStateOf<Double?>(null) }
        val listen = stringResource(R.string.room_listen)
        LaunchedEffect(attempt) {
            RoomNoise.lastDbfs = null; RoomNoise.penalised = false; level = null
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                onResult(emptyList()); return@LaunchedEffect  // no mic: nothing to check, the steps still run
            }
            speaker?.sayAndWait(listen)
            val db = withContext(Dispatchers.IO) { measure(ctx) }
            perf.mark("room", mapOf("dbfs" to (db ?: RoomNoise.FLOOR_DBFS)))
            RoomNoise.lastDbfs = db
            level = db ?: RoomNoise.FLOOR_DBFS
        }
        val db = level
        when {
            db == null -> com.team1032.sehat5.ui.components.ListeningPanel(listen)
            db <= RoomNoise.THRESHOLD_DBFS -> {
                val ok = stringResource(R.string.room_ok)
                LaunchedEffect(Unit) { speaker?.say(ok) }
                Para(ok)
                BigButton(stringResource(R.string.next), { onResult(emptyList()) })
            }
            else -> {
                val noisy = stringResource(R.string.room_noisy)
                LaunchedEffect(Unit) { speaker?.say(noisy) }
                com.team1032.sehat5.ui.components.NoteBox(null, noisy)
                BigButton(stringResource(R.string.room_again), { attempt++ })
                BigButton(stringResource(R.string.room_continue), { RoomNoise.penalised = true; onResult(emptyList()) }, outlined = true)
            }
        }
    }

    @SuppressLint("MissingPermission")  // checked by the caller
    private fun measure(ctx: Context): Double? {
        val rate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return null
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, rate))
        } catch (e: Exception) { Log.w(TAG, "room: no mic", e); return null }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return null }
        val pcm = ShortArray(rate * 2)
        return try {
            rec.startRecording()
            // Drop the first 0.2 s: the mic's start-up click would read as noise.
            val skip = ShortArray(rate / 5); var s = 0
            while (s < skip.size) { val r = rec.read(skip, s, skip.size - s); if (r <= 0) break; s += r }
            var n = 0
            while (n < pcm.size) { val r = rec.read(pcm, n, pcm.size - n); if (r <= 0) break; n += r }
            RoomNoise.dbfs(pcm, n).also { Log.i(TAG, "room: %.1f dBFS".format(it)) }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "room: mic busy", e); null  // another app holds it; the check goes on without a level
        } finally {
            runCatching { rec.stop() }; rec.release()
            pcm.fill(0)
        }
    }
}
