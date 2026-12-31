package com.tvtracker.app.data.backup

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonSyntaxException
import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.data.local.NotificationEntity
import com.tvtracker.app.data.local.ShowEntity
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSettings(
    val showDeleteLastSeasonTestButton: Boolean = true,
    val notificationCategories: List<String> = emptyList()
)

data class TvTrackerBackup(
    val formatVersion: Int = BackupCodec.CURRENT_FORMAT_VERSION,
    val exportedAt: Long,
    val appVersionName: String = "1.0",
    val shows: List<ShowEntity> = emptyList(),
    val episodes: List<EpisodeEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val settings: BackupSettings = BackupSettings()
)

/**
 * Serializes and deserializes [TvTrackerBackup] as a compressed `.zip` archive
 * containing a single UTF-8 JSON file (`tvtracker-backup.json`).
 */
object BackupCodec {
    const val CURRENT_FORMAT_VERSION = 1
    const val BACKUP_ENTRY_NAME = "tvtracker-backup.json"
    private const val MAX_UNCOMPRESSED_BYTES = 50 * 1024 * 1024

    private val gson: Gson = GsonBuilder()
        .serializeNulls()
        .create()

    fun writeZip(backup: TvTrackerBackup, outputStream: OutputStream) {
        val jsonBytes = gson.toJson(backup).toByteArray(StandardCharsets.UTF_8)
        ZipOutputStream(outputStream.buffered()).use { zipOut ->
            val entry = ZipEntry(BACKUP_ENTRY_NAME).apply {
                time = backup.exportedAt
            }
            zipOut.putNextEntry(entry)
            zipOut.write(jsonBytes)
            zipOut.closeEntry()
        }
    }

    fun readZip(inputStream: InputStream): TvTrackerBackup {
        val jsonText = extractBackupJson(inputStream)
        val parsed = try {
            gson.fromJson(jsonText, TvTrackerBackup::class.java)
        } catch (e: JsonSyntaxException) {
            throw IllegalArgumentException("Nieprawidłowy format pliku kopii zapasowej.", e)
        }
            ?: throw IllegalArgumentException("Plik kopii zapasowej jest pusty.")

        validateBackup(parsed)
        return parsed
    }

    private fun extractBackupJson(inputStream: InputStream): String {
        var fallbackJson: String? = null
        ZipInputStream(inputStream.buffered()).use { zipIn ->
            var entry = zipIn.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    if (entry.name == BACKUP_ENTRY_NAME) {
                        return readEntryUtf8(zipIn)
                    }
                    if (fallbackJson == null && entry.name.endsWith(".json", ignoreCase = true)) {
                        fallbackJson = readEntryUtf8(zipIn)
                    }
                }
                zipIn.closeEntry()
                entry = zipIn.nextEntry
            }
        }
        return fallbackJson
            ?: throw IllegalArgumentException("Wybrany plik nie zawiera kopii zapasowej TvTracker.")
    }

    private fun readEntryUtf8(zipIn: ZipInputStream): String {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = zipIn.read(buffer)
            if (read == -1) break
            total += read
            if (total > MAX_UNCOMPRESSED_BYTES) {
                throw IllegalArgumentException("Plik kopii zapasowej przekracza dopuszczalny rozmiar.")
            }
            out.write(buffer, 0, read)
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    @Suppress("SENSELESS_COMPARISON")
    private fun validateBackup(backup: TvTrackerBackup) {
        if (backup.formatVersion !in 1..CURRENT_FORMAT_VERSION) {
            throw IllegalArgumentException(
                "Nieobsługiwana wersja kopii zapasowej (${backup.formatVersion})."
            )
        }
        if (backup.shows == null || backup.episodes == null ||
            backup.notifications == null || backup.settings == null
        ) {
            throw IllegalArgumentException("Plik kopii zapasowej jest uszkodzony lub niekompletny.")
        }
    }
}
