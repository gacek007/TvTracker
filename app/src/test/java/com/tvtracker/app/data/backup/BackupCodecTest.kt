package com.tvtracker.app.data.backup

import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.data.local.NotificationEntity
import com.tvtracker.app.data.local.ShowEntity
import com.tvtracker.app.domain.ShowCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupCodecTest {

    @Test
    fun `writeZip and readZip round-trip preserves shows episodes notifications and settings`() {
        val original = TvTrackerBackup(
            formatVersion = BackupCodec.CURRENT_FORMAT_VERSION,
            exportedAt = 1_700_000_000_000L,
            appVersionName = "1.0",
            shows = listOf(
                ShowEntity(
                    id = 42,
                    name = "Severance",
                    summary = "Workers undergo a surgical procedure.",
                    status = "Running",
                    genres = "Drama, Sci-Fi",
                    premiered = "2022-02-18",
                    ended = null,
                    averageRuntime = 50,
                    rating = 8.7,
                    networkName = "Apple TV+",
                    posterMediumUrl = "https://example.com/m.jpg",
                    posterOriginalUrl = "https://example.com/o.jpg",
                    nextEpisodeUrl = null,
                    isFollowing = true,
                    isDropped = false,
                    addedAt = 1_699_000_000_000L,
                    lastSyncedAt = 1_699_500_000_000L
                )
            ),
            episodes = listOf(
                EpisodeEntity(
                    id = 1001,
                    showId = 42,
                    season = 1,
                    number = 1,
                    name = "Good News About Hell",
                    airdate = "2022-02-18",
                    airstamp = "2022-02-18T05:00:00+00:00",
                    runtime = 57,
                    summary = "Mark leads a team.",
                    imageUrl = null,
                    isWatched = true,
                    watchedAt = 1_699_100_000_000L,
                    notifiedAvailable = true,
                    userRating = 9
                )
            ),
            notifications = listOf(
                NotificationEntity(
                    id = 7L,
                    showId = 42,
                    showName = "Severance",
                    showPosterUrl = null,
                    title = "Nowy odcinek: Severance",
                    message = "Dostępny do obejrzenia.",
                    newEpisodeCount = 1,
                    createdAt = 1_699_600_000_000L,
                    isRead = false
                )
            ),
            settings = BackupSettings(
                showDeleteLastSeasonTestButton = false,
                notificationCategories = listOf(
                    ShowCategory.WATCHING.name,
                    ShowCategory.UP_TO_DATE.name
                )
            )
        )

        val out = ByteArrayOutputStream()
        BackupCodec.writeZip(original, out)

        val restored = BackupCodec.readZip(ByteArrayInputStream(out.toByteArray()))
        assertEquals(original, restored)
    }

    @Test
    fun `readZip rejects archive without backup json`() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("notes.txt"))
            zip.write("hello".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.readZip(ByteArrayInputStream(out.toByteArray()))
        }
    }

    @Test
    fun `readZip rejects unsupported format version`() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(BackupCodec.BACKUP_ENTRY_NAME))
            zip.write(
                """{"formatVersion":999,"exportedAt":123,"shows":[],"episodes":[],"notifications":[],"settings":{"showDeleteLastSeasonTestButton":true,"notificationCategories":[]}}"""
                    .toByteArray(StandardCharsets.UTF_8)
            )
            zip.closeEntry()
        }

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.readZip(ByteArrayInputStream(out.toByteArray()))
        }
    }
}
