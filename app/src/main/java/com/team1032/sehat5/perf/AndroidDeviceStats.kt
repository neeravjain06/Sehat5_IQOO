package com.team1032.sehat5.perf

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager

/** Reads the phone for [PerfLogger]. Each value is null when the phone doesn't report it. */
fun androidDeviceStats(context: Context): () -> DeviceSnapshot {
    val app = context.applicationContext
    val battery = app.getSystemService(BatteryManager::class.java)
    val power = app.getSystemService(PowerManager::class.java)
    return {
        // Sticky broadcast: registering with a null receiver just reads the last battery state, no listener left behind.
        val sticky: Intent? = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenthsC = sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        DeviceSnapshot(
            batteryPct = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 },
            batteryTempC = if (tenthsC == Int.MIN_VALUE) null else tenthsC / 10.0,
            thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) power?.currentThermalStatus else null,
            pssMb = Debug.getPss() / 1024.0, // KB -> MB, this process
        )
    }
}
