package com.team1032.sehat5.sensing.pose

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.team1032.sehat5.TAG
import java.io.File

/**
 * Debug builds only (TECH_STACK §7.1): saves every frame's landmarks of a chair-rise run as JSON, so real
 * runs become detector test fixtures. Landmarks only, never pixels. Pull with
 * `adb pull /sdcard/Android/data/com.team1032.sehat5/files/fixtures`.
 * Format: {"startMs":t|null,"result":{...},"frames":[{"t":ms,"w":px,"h":px,"lm":[x,y,vis,...]}]}.
 */
class FixtureRecorder(context: Context) {
    private val dir: File? = if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        context.getExternalFilesDir("fixtures") else null
    private val sb = StringBuilder()
    private var n = 0

    val enabled get() = dir != null

    /** Camera thread. */
    fun add(f: PoseFrame) {
        if (dir == null) return
        if (n++ > 0) sb.append(',')
        sb.append("{\"t\":").append(f.tMs).append(",\"w\":").append(f.width).append(",\"h\":").append(f.height).append(",\"lm\":[")
        f.landmarks.forEachIndexed { i, l ->
            if (i > 0) sb.append(',')
            sb.append(l.x).append(',').append(l.y).append(',').append(l.visibility)
        }
        sb.append("]}")
    }

    /** Camera thread, once, when the detector finishes. */
    fun save(startMs: Long?, r: StsResult) {
        val d = dir ?: return
        val res = "{\"rises\":${r.rises},\"tStand5S\":${r.tStand5S},\"tFull5S\":${r.tFull5S},\"completed\":${r.completed}," +
            "\"trackingLost\":${r.trackingLost}}"
        val f = File(d, "sts_${System.currentTimeMillis()}.json")
        runCatching { f.writeText("{\"startMs\":$startMs,\"result\":$res,\"frames\":[$sb]}") }
            .onSuccess { Log.i(TAG, "pose: fixture saved ${f.name} ($n frames)") }
            .onFailure { Log.w(TAG, "pose: fixture not saved", it) }
    }
}
