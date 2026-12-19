package com.team1032.sehat5.core.data

/**
 * What Sehat5 holds and what it may do, for the "Your data" screen (COMPLIANCE §1: clear notice of
 * what is kept). Counts come straight from the encrypted database; permissions from the installed app.
 */
data class DataCounts(
    val people: Int = 0,
    val checks: Int = 0,
    val measurements: Int = 0,
    val medicines: Int = 0,
    val medicineTaps: Int = 0,
    val contacts: Int = 0,
    val messagesSent: Int = 0,
    val links: Int = 0,
)

/** One permission the app asks for, why, and whether it is granted right now. */
data class PermissionRow(val name: String, val reason: PermissionReason?, val granted: Boolean)

enum class PermissionReason { CAMERA, MIC, VIBRATE, SENSORS, NOTIFY, BOOT }

object DataInventory {
    const val INTERNET = "android.permission.INTERNET"

    /** True only if the installed app can open a network connection at all. */
    fun hasInternet(requested: Collection<String>): Boolean = INTERNET in requested

    /** Platform permissions only (the app's own signature-level receiver permission is not a user choice). */
    fun userPermissions(requested: Collection<String>): List<String> =
        requested.filter { it.startsWith("android.permission.") }.distinct()

    fun reason(permission: String): PermissionReason? = when (permission) {
        "android.permission.CAMERA" -> PermissionReason.CAMERA
        "android.permission.RECORD_AUDIO" -> PermissionReason.MIC
        "android.permission.VIBRATE" -> PermissionReason.VIBRATE
        "android.permission.HIGH_SAMPLING_RATE_SENSORS" -> PermissionReason.SENSORS
        "android.permission.POST_NOTIFICATIONS" -> PermissionReason.NOTIFY
        "android.permission.RECEIVE_BOOT_COMPLETED" -> PermissionReason.BOOT
        else -> null
    }

    fun rows(requested: Collection<String>, granted: (String) -> Boolean): List<PermissionRow> =
        userPermissions(requested).map { PermissionRow(it, reason(it), granted(it)) }

    /** "2.4 MB" style size, one decimal under 10 MB. */
    fun size(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 10L * 1024 * 1024 -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1048576.0)
        else -> "${bytes / 1048576} MB"
    }
}
