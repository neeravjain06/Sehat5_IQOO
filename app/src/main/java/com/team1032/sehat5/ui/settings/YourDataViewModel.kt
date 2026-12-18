package com.team1032.sehat5.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.DataCounts
import com.team1032.sehat5.core.data.DataInventory
import com.team1032.sehat5.core.data.PermissionRow
import com.team1032.sehat5.core.data.db.Sehat5Database
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

data class YourDataState(
    val loaded: Boolean = false,
    val counts: DataCounts = DataCounts(),
    val dbBytes: Long = 0,
    val internet: Boolean = false,
    val permissions: List<PermissionRow> = emptyList(),
)

/** Live view of what is stored and what the installed app is allowed to do (not what we claim it does). */
class YourDataViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(YourDataState())
    val state: StateFlow<YourDataState> = _state

    init { refresh() }

    /** Re-read on every open, so a permission granted elsewhere shows at once. */
    fun refresh() = viewModelScope.launch {
        val ctx = c.context
        val requested = requestedPermissions(ctx)
        _state.value = YourDataState(
            loaded = true,
            counts = c.health.counts(),
            dbBytes = dbBytes(ctx),
            internet = DataInventory.hasInternet(requested),
            permissions = DataInventory.rows(requested) { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED },
        )
    }

    private fun requestedPermissions(ctx: Context): List<String> =
        ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions?.toList().orEmpty()

    private fun dbBytes(ctx: Context): Long {
        val db = ctx.getDatabasePath(Sehat5Database.NAME)
        return listOf(db, File(db.path + "-wal"), File(db.path + "-shm")).sumOf { if (it.exists()) it.length() else 0L }
    }
}
