package com.team1032.sehat5.sensing.grip

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.team1032.sehat5.TAG
import kotlinx.coroutines.delay

/** Buzzes the phone and records the accelerometer for one hold. Samples stay in memory and are dropped after the RMS. */
class GripSensor(context: Context) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accel: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val motor: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)

    /** Needs a motor with a steady, settable strength and an accelerometer of at least 100 Hz. */
    val supported: Boolean
        get() = motor.hasVibrator() && motor.hasAmplitudeControl() && accel != null && accel.minDelay in 1..(1_000_000 / GripMath.MIN_HZ.toInt())

    /** Null if the recording could not be used. Cancelling (STOP, pause) stops the motor and the sensor at once. */
    suspend fun hold(ms: Long = HOLD_MS): GripHold? {
        val a = accel ?: return null
        val max = (ms * 2).toInt()  // room for 2 kHz; real phones give 200 to 500 Hz
        val t = LongArray(max); val x = FloatArray(max); val y = FloatArray(max); val z = FloatArray(max)
        var n = 0
        val thread = HandlerThread("grip").apply { start() }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (n < max) { t[n] = e.timestamp; x[n] = e.values[0]; y[n] = e.values[1]; z[n] = e.values[2]; n++ }
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
        }
        try {
            if (!sensors.registerListener(listener, a, SensorManager.SENSOR_DELAY_FASTEST, Handler(thread.looper))) return null
            buzz(ms + 200)
            delay(ms)
        } finally {
            sensors.unregisterListener(listener)
            motor.cancel()
            thread.quitSafely()
        }
        thread.join(200)  // every sample is in the arrays before they are read
        return GripMath.hold(t, x, y, z, n).also { Log.i(TAG, "grip: $n samples, ${it ?: "unusable"}") }
    }

    /** Sent as an alarm-type vibration: silent mode and "touch vibration off" would otherwise mute it. */
    private fun buzz(ms: Long) {
        val effect = VibrationEffect.createOneShot(ms, 255)
        if (Build.VERSION.SDK_INT >= 33) motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") motor.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
    }

    companion object { const val HOLD_MS = 2_200L }
}
