package com.tvtracker.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handles reading and writing `.zip` backup archives via Android's Storage Access Framework
 * and sharing them through [FileProvider].
 */
object BackupStorageHelper {

    fun defaultBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        return "tvtracker-backup-$date.zip"
    }

    suspend fun writeBackupToCacheForShare(
        context: Context,
        backup: TvTrackerBackup
    ): Uri = withContext(Dispatchers.IO) {
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        // Keep only the latest temporary export in cache.
        backupDir.listFiles()?.forEach { it.delete() }
        val file = File(backupDir, defaultBackupFileName(backup.exportedAt))
        file.outputStream().use { out ->
            BackupCodec.writeZip(backup, out)
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun buildShareBackupIntent(uri: Uri): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Kopia zapasowa TvTracker")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Udostępnij kopię zapasową")
    }

    suspend fun writeBackupToUri(
        context: Context,
        uri: Uri,
        backup: TvTrackerBackup
    ) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Nie udało się otworzyć wybranej lokalizacji do zapisu.")
        out.use { BackupCodec.writeZip(backup, it) }
    }

    suspend fun readBackupFromUri(
        context: Context,
        uri: Uri
    ): TvTrackerBackup = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Nie udało się otworzyć wybranego pliku.")
        input.use { BackupCodec.readZip(it) }
    }
}
