package com.team1032.sehat5

import com.team1032.sehat5.core.data.DataInventory
import com.team1032.sehat5.core.data.PermissionReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataInventoryTest {
    // The merged debug manifest of 18 Dec, as Android reports it back.
    private val ours = listOf(
        "android.permission.CAMERA", "android.permission.RECORD_AUDIO", "android.permission.VIBRATE",
        "android.permission.HIGH_SAMPLING_RATE_SENSORS", "android.permission.POST_NOTIFICATIONS",
        "android.permission.RECEIVE_BOOT_COMPLETED", "com.team1032.sehat5.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
    )

    @Test fun ourBuildHasNoInternet() = assertFalse(DataInventory.hasInternet(ours))
    @Test fun internetIsCaught() = assertTrue(DataInventory.hasInternet(ours + DataInventory.INTERNET))

    @Test fun everyPlatformPermissionHasAReason() {
        val rows = DataInventory.rows(ours) { it.endsWith("CAMERA") }
        assertEquals(6, rows.size)  // the app's own receiver permission is not shown
        assertTrue(rows.all { it.reason != null })
        assertEquals(listOf(true, false, false, false, false, false), rows.map { it.granted })
    }

    @Test fun unknownPermissionStillListed() {
        val rows = DataInventory.rows(listOf("android.permission.READ_CONTACTS")) { false }
        assertEquals(1, rows.size)
        assertNull(rows[0].reason)
    }

    @Test fun micReason() = assertEquals(PermissionReason.MIC, DataInventory.reason("android.permission.RECORD_AUDIO"))

    @Test fun sizes() {
        assertEquals("512 B", DataInventory.size(512))
        assertEquals("200 KB", DataInventory.size(200 * 1024))
        assertEquals("2.5 MB", DataInventory.size(2_621_440))
        assertEquals("12 MB", DataInventory.size(12L * 1048576))
    }
}
