package com.team1032.sehat5.sensing.hearing

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.team1032.sehat5.TAG
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

/** Digits 1..9 as unit-RMS samples at one sample rate. */
class DigitBank(val rate: Int, val digits: Map<Int, FloatArray>)

/**
 * Renders the digits with the phone's offline TTS into the app cache (synthetic speech, not anyone's voice,
 * so nothing personal is stored). ponytail: TTS digits until the team's recorded 1..9 WAVs land
 * (TECH_STACK §8); then load res/raw instead. Returns null if no voice for [locale] is installed.
 */
suspend fun loadDigits(ctx: Context, locale: Locale, words: List<String>): DigitBank? = withContext(Dispatchers.IO) {
    val dir = File(ctx.cacheDir, "din_${locale.toLanguageTag()}").apply { mkdirs() }
    val files = (1..9).associateWith { File(dir, "d$it.wav") }
    // "complete" is written only after all nine: leaving the step mid-render must not keep half a digit for good.
    val complete = File(dir, "complete")
    if (!complete.exists() || files.values.any { !it.exists() || it.length() < 1000 }) {
        complete.delete()
        if (!synthesize(ctx, locale, words, files)) return@withContext null
        complete.createNewFile()
    }
    val parsed = files.mapValues { (_, f) -> Din.parseWav(f.readBytes()) ?: run { complete.delete(); return@withContext null } }
    val rate = parsed.values.first().first
    if (parsed.values.any { it.first != rate }) { complete.delete(); return@withContext null }
    DigitBank(rate, parsed.mapValues { Din.trimAndEqualise(it.value.second) })
}

private suspend fun synthesize(ctx: Context, locale: Locale, words: List<String>, files: Map<Int, File>): Boolean {
    val ready = CompletableDeferred<Boolean>()
    val tts = TextToSpeech(ctx.applicationContext) { ready.complete(it == TextToSpeech.SUCCESS) }
    try {
        // Long timeouts: the TTS engine is shared, so our digits queue behind the step's spoken intro (~12 s).
        if (withTimeoutOrNull(30_000) { ready.await() } != true) { Log.w(TAG, "hearing: TTS init failed"); return false }
        val lang = tts.setLanguage(locale)
        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "hearing: no TTS voice for $locale"); return false
        }
        tts.setSpeechRate(0.9f)
        for ((d, f) in files) {
            val done = CompletableDeferred<Boolean>()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) { done.complete(true) }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { done.complete(false) }
                override fun onError(id: String?, code: Int) { Log.w(TAG, "hearing: TTS error $code on $id"); done.complete(false) }
            })
            if (tts.synthesizeToFile(words[d - 1], null, f, "d$d") != TextToSpeech.SUCCESS) { Log.w(TAG, "hearing: synth $d refused"); return false }
            if (withTimeoutOrNull(30_000) { done.await() } != true) { Log.w(TAG, "hearing: synth $d timed out / failed"); return false }
        }
        Log.i(TAG, "hearing: digits rendered by TTS (${tts.voice?.name})")
        return true
    } finally {
        tts.shutdown()
    }
}

/** Wired, USB or Bluetooth headphones connected (PRD §5.3). */
fun hasEarphones(ctx: Context): Boolean {
    val am = ctx.getSystemService(AudioManager::class.java)
    val types = mutableSetOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    )
    if (Build.VERSION.SDK_INT >= 31) types += AudioDeviceInfo.TYPE_BLE_HEADSET
    return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in types }
}

/** Plays mono float samples and returns when done. Cancelling stops playback. */
suspend fun play(samples: FloatArray, rate: Int) {
    val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 4)
        .build()
    try {
        track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
        track.play()
        delay(samples.size * 1000L / rate + 100)
    } finally {
        runCatching { track.stop() }
        track.release()
    }
}
