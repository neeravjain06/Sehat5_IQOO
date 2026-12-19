package com.team1032.sehat5.core.data

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.data.db.Sehat5Database
import java.io.File

/**
 * DPDP data rights (COMPLIANCE §1): erasure and access.
 * Delete all wipes the DB files, the key and the settings in one go; the app then restarts at onboarding.
 */
class DataRights(
    private val context: Context,
    private val keyStore: DbKeyStore,
    private val settings: SettingsRepo,
    private val closeDb: () -> Unit,
) {
    suspend fun deleteAll() {
        closeDb()
        context.deleteDatabase(Sehat5Database.NAME)  // also removes -wal, -shm, -journal
        keyStore.destroy()
        settings.clear()
        NotificationManagerCompat.from(context).cancelAll()  // a shown reminder still has a name and medicines on it
        File(context.cacheDir, EXPORT_DIR).deleteRecursively()
        Log.i(TAG, "data: delete-all done")
    }

    /** Writes the export to a private cache file and returns a share-sheet intent; the user picks where it goes. */
    suspend fun exportIntent(repo: HealthRepo, now: Long): Intent {
        val json = ExportJson.build(now, repo.exportAll())
        val dir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
        val file = File(dir, "sehat5-my-data.json").apply { writeText(json) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, null)
    }

    private companion object { const val EXPORT_DIR = "export" }
}
