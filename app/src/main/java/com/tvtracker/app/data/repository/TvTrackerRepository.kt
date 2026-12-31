package com.tvtracker.app.data.repository

import com.tvtracker.app.data.backup.BackupCodec
import com.tvtracker.app.data.backup.BackupSettings
import com.tvtracker.app.data.backup.TvTrackerBackup
import com.tvtracker.app.data.local.AppSettings
import com.tvtracker.app.data.local.AppSettingsStore
import com.tvtracker.app.data.local.InMemorySettingsStore
import com.tvtracker.app.data.local.NotificationDao
import com.tvtracker.app.data.local.NotificationEntity
import com.tvtracker.app.data.local.ShowDao
import com.tvtracker.app.data.remote.TvMazeApi
import com.tvtracker.app.data.remote.TvMazeShowDto
import com.tvtracker.app.domain.ClassifiedShow
import com.tvtracker.app.domain.DiscoverCategory
import com.tvtracker.app.domain.ShowCategory
import com.tvtracker.app.domain.ShowClassifier
import com.tvtracker.app.domain.SyncEpisodeDiff
import com.tvtracker.app.domain.TvMazeMapper
import com.tvtracker.app.notifications.NewEpisodeNotifier
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import retrofit2.HttpException
import java.time.Instant
import java.time.LocalDate

data class StartupSyncResult(
    val syncedShowsCount: Int,
    val failedShowsCount: Int,
    val createdNotifications: List<NotificationEntity>
)

class TvTrackerRepository(
    private val api: TvMazeApi,
    private val showDao: ShowDao,
    private val notificationDao: NotificationDao,
    private val notifier: NewEpisodeNotifier? = null,
    private val settingsStore: AppSettingsStore = InMemorySettingsStore(),
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val instantProvider: () -> Instant = { Instant.now() },
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() }
) {

    fun observeClassifiedShows(): Flow<List<ClassifiedShow>> =
        showDao.observeFollowedShowsWithEpisodes().map { list ->
            val today = todayProvider()
            val now = instantProvider()
            list.map { ShowClassifier.classify(it, today, now) }
        }

    fun observeShow(showId: Int): Flow<ClassifiedShow?> =
        showDao.observeShowWithEpisodes(showId).map { item ->
            item?.let { ShowClassifier.classify(it, todayProvider(), instantProvider()) }
        }

    fun observeFollowedShowIds(): Flow<Set<Int>> =
        showDao.observeFollowedShowIds().map { it.toSet() }

    fun observeNotifications(): Flow<List<NotificationEntity>> =
        notificationDao.observeNotifications()

    fun observeUnreadNotificationsCount(): Flow<Int> =
        notificationDao.observeUnreadCount()

    private val scheduleCacheMutex = Mutex()
    private var cachedScheduleDate: LocalDate? = null
    private var cachedScheduleShows: List<TvMazeShowDto>? = null

    suspend fun searchShows(query: String): List<TvMazeShowDto> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return api.searchShows(trimmed).map { it.show }
    }

    suspend fun getPopularShows(): List<TvMazeShowDto> =
        getDiscoverShows(DiscoverCategory.TRENDING)

    suspend fun getDiscoverShows(
        category: DiscoverCategory,
        forceRefresh: Boolean = false
    ): List<TvMazeShowDto> {
        return when (category) {
            DiscoverCategory.TRENDING -> {
                getRecentScheduleShows(forceRefresh)
                    .sortedWith(
                        compareByDescending<TvMazeShowDto> { it.weight ?: 0 }
                            .thenByDescending { it.rating?.average ?: 0.0 }
                            .thenByDescending { it.image?.medium != null }
                    )
                    .take(DISCOVER_LIMIT)
            }

            DiscoverCategory.NEW_RELEASES -> {
                val today = todayProvider()
                val pool = getRecentScheduleShows(forceRefresh)
                val withDates = pool.mapNotNull { show ->
                    val premiered = parsePremieredDate(show.premiered) ?: return@mapNotNull null
                    show to premiered
                }
                val cutoffMonths = listOf(18L, 24L, 36L)
                var filtered: List<Pair<TvMazeShowDto, LocalDate>> = emptyList()
                for (months in cutoffMonths) {
                    val cutoff = today.minusMonths(months)
                    filtered = withDates.filter { (_, date) -> !date.isBefore(cutoff) }
                    if (filtered.size >= MIN_NEW_RELEASES_TARGET) break
                }
                filtered
                    .sortedWith(
                        compareByDescending<Pair<TvMazeShowDto, LocalDate>> { it.first.weight ?: 0 }
                            .thenByDescending { it.second }
                            .thenByDescending { it.first.rating?.average ?: 0.0 }
                    )
                    .map { it.first }
                    .take(DISCOVER_LIMIT)
            }

            DiscoverCategory.TOP_RATED -> {
                api.getShowsPage(0)
                    .sortedWith(
                        compareByDescending<TvMazeShowDto> { it.rating?.average ?: 0.0 }
                            .thenByDescending { it.weight ?: 0 }
                    )
                    .take(DISCOVER_LIMIT)
            }
        }
    }

    private suspend fun getRecentScheduleShows(forceRefresh: Boolean): List<TvMazeShowDto> =
        scheduleCacheMutex.withLock {
            val today = todayProvider()
            val cached = cachedScheduleShows
            if (!forceRefresh && cached != null && cachedScheduleDate == today) {
                return cached
            }

            val results = coroutineScope {
                val webCalls = (0L..3L).map { offset ->
                    async { runCatching { api.getWebSchedule(today.minusDays(offset).toString()) } }
                }
                val broadcastCalls = (0L..1L).map { offset ->
                    async { runCatching { api.getBroadcastSchedule(today.minusDays(offset).toString()) } }
                }
                (webCalls + broadcastCalls).awaitAll()
            }

            val successes = results.mapNotNull { it.getOrNull() }
            if (successes.isEmpty()) {
                results.firstNotNullOfOrNull { it.exceptionOrNull() }?.let { throw it }
            }

            val deduped = successes
                .flatten()
                .mapNotNull { it.extractShow() }
                .filter { show ->
                    val type = show.type?.trim()?.lowercase()
                    type == null || type !in EXCLUDED_DISCOVER_TYPES
                }
                .distinctBy { it.id }

            cachedScheduleDate = today
            cachedScheduleShows = deduped
            deduped
        }

    private fun parsePremieredDate(premiered: String?): LocalDate? {
        if (premiered.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(premiered) }.getOrNull()
    }

    suspend fun followShow(showId: Int) {
        val dto = fetchShowWithRetry(showId)
        val existing = showDao.getShowWithEpisodes(showId)
        val nowMillis = nowMillisProvider()
        val showEntity = TvMazeMapper.toShowEntity(
            dto = dto,
            existing = existing?.show,
            isFollowing = true,
            nowMillis = nowMillis,
            isDropped = false
        )
        val existingEpisodes = existing?.episodes.orEmpty().associateBy { it.id }
        val (episodes, _) = TvMazeMapper.mapAndDiffEpisodes(
            showId = showId,
            defaultRuntime = showEntity.averageRuntime,
            dtos = dto.embedded?.episodes.orEmpty(),
            existingById = existingEpisodes,
            isInitialBaseline = true,
            today = todayProvider(),
            now = instantProvider()
        )
        showDao.upsertShow(showEntity)
        if (episodes.isNotEmpty()) {
            showDao.upsertEpisodes(episodes)
        }
    }

    suspend fun unfollowShow(showId: Int) {
        showDao.setShowFollowing(showId, following = false)
    }

    suspend fun setShowDropped(showId: Int, dropped: Boolean) {
        showDao.setShowDropped(showId, dropped)
    }

    suspend fun fetchAndCacheShowDetails(showId: Int) {
        val dto = fetchShowWithRetry(showId)
        val existing = showDao.getShowWithEpisodes(showId)
        val nowMillis = nowMillisProvider()
        val isFollowing = existing?.show?.isFollowing ?: false
        val showEntity = TvMazeMapper.toShowEntity(
            dto = dto,
            existing = existing?.show,
            isFollowing = isFollowing,
            nowMillis = nowMillis
        )
        val existingEpisodes = existing?.episodes.orEmpty().associateBy { it.id }
        val (episodes, _) = TvMazeMapper.mapAndDiffEpisodes(
            showId = showId,
            defaultRuntime = showEntity.averageRuntime,
            dtos = dto.embedded?.episodes.orEmpty(),
            existingById = existingEpisodes,
            isInitialBaseline = true,
            today = todayProvider(),
            now = instantProvider()
        )
        showDao.upsertShow(showEntity)
        if (episodes.isNotEmpty()) {
            showDao.upsertEpisodes(episodes)
        }
    }

    suspend fun fetchShowDetailsIfNeeded(showId: Int) {
        val local = showDao.getShow(showId)
        // Do not silently re-fetch already-followed shows on screen open; they sync on startup or manual refresh.
        if (local == null || !local.isFollowing) {
            fetchAndCacheShowDetails(showId)
        }
    }

    suspend fun setEpisodeWatched(episodeId: Int, watched: Boolean) {
        val timestamp = if (watched) nowMillisProvider() else null
        showDao.setEpisodeWatched(episodeId, watched, timestamp)
    }

    suspend fun setEpisodeWatchedWithRating(episodeId: Int, watched: Boolean, rating: Int?) {
        val timestamp = if (watched) nowMillisProvider() else null
        val sanitizedRating = rating?.coerceIn(1, 10)
        showDao.setEpisodeWatchedWithRating(episodeId, watched, timestamp, sanitizedRating)
    }

    suspend fun setEpisodeRating(episodeId: Int, rating: Int?) {
        showDao.setEpisodeRating(episodeId, rating?.coerceIn(1, 10))
    }

    suspend fun deleteSeasonData(showId: Int, season: Int) {
        showDao.deleteSeasonEpisodes(showId, season)
    }

    suspend fun setSeasonWatched(showId: Int, season: Int, watched: Boolean) {
        val showWithEpisodes = showDao.getShowWithEpisodes(showId) ?: return
        val ids = showWithEpisodes.episodes
            .filter { it.season == season }
            .map { it.id }
        if (ids.isEmpty()) return
        val timestamp = if (watched) nowMillisProvider() else null
        showDao.setEpisodesWatched(ids, watched, timestamp)
    }

    suspend fun setSeasonWatchedWithRating(
        showId: Int,
        season: Int,
        watched: Boolean,
        rating: Int?
    ) {
        val showWithEpisodes = showDao.getShowWithEpisodes(showId) ?: return
        val ids = showWithEpisodes.episodes
            .filter { it.season == season }
            .map { it.id }
        if (ids.isEmpty()) return
        val timestamp = if (watched) nowMillisProvider() else null
        if (watched && rating != null) {
            showDao.setEpisodesWatchedWithRating(ids, true, timestamp, rating.coerceIn(1, 10))
        } else {
            showDao.setEpisodesWatched(ids, watched, timestamp)
        }
    }

    suspend fun setAllAiredWatched(showId: Int, watched: Boolean) {
        val showWithEpisodes = showDao.getShowWithEpisodes(showId) ?: return
        val today = todayProvider()
        val now = instantProvider()
        val ids = showWithEpisodes.episodes
            .filter { if (watched) ShowClassifier.isEpisodeAired(it, today, now) else true }
            .map { it.id }
        if (ids.isEmpty()) return
        val timestamp = if (watched) nowMillisProvider() else null
        showDao.setEpisodesWatched(ids, watched, timestamp)
    }

    suspend fun syncFollowedShowsOnStartup(): StartupSyncResult = coroutineScope {
        val followed = showDao.getFollowedShowsWithEpisodes()
        if (followed.isEmpty()) {
            return@coroutineScope StartupSyncResult(0, 0, emptyList())
        }

        val enabledNotificationCategories = settingsStore.settings.first().notificationCategories
        val semaphore = Semaphore(3)
        val notifications = mutableListOf<NotificationEntity>()
        var syncedCount = 0
        var failedCount = 0

        val results = followed.map { localShow ->
            async {
                semaphore.withPermit {
                    runCatching {
                        val dto = fetchShowWithRetry(localShow.show.id)
                        val nowMillis = nowMillisProvider()
                        val today = todayProvider()
                        val now = instantProvider()
                        val preSyncCategory = ShowClassifier.classify(localShow, today, now).category

                        val updatedShow = TvMazeMapper.toShowEntity(
                            dto = dto,
                            existing = localShow.show,
                            isFollowing = true,
                            nowMillis = nowMillis
                        )
                        val existingById = localShow.episodes.associateBy { it.id }
                        val (episodes, diff) = TvMazeMapper.mapAndDiffEpisodes(
                            showId = localShow.show.id,
                            defaultRuntime = updatedShow.averageRuntime,
                            dtos = dto.embedded?.episodes.orEmpty(),
                            existingById = existingById,
                            isInitialBaseline = false,
                            today = today,
                            now = now
                        )

                        showDao.upsertShow(updatedShow)
                        if (episodes.isNotEmpty()) {
                            showDao.upsertEpisodes(episodes)
                        }

                        if (diff.hasUpdates && preSyncCategory in enabledNotificationCategories) {
                            buildNotification(updatedShow.id, updatedShow.name, updatedShow.posterMediumUrl, diff, nowMillis)
                        } else {
                            null
                        }
                    }
                }
            }
        }.awaitAll()

        results.forEach { result ->
            result.onSuccess { notification ->
                syncedCount++
                if (notification != null) {
                    notifications += notification
                }
            }.onFailure {
                failedCount++
            }
        }

        if (notifications.isNotEmpty()) {
            notificationDao.insertNotifications(notifications)
            notifications.forEach { item ->
                notifier?.notifyNewEpisodes(item.showId, item.title, item.message)
            }
        }

        StartupSyncResult(
            syncedShowsCount = syncedCount,
            failedShowsCount = failedCount,
            createdNotifications = notifications
        )
    }

    suspend fun markAllNotificationsRead() {
        notificationDao.markAllRead()
    }

    suspend fun markNotificationRead(id: Long) {
        notificationDao.markRead(id)
    }

    suspend fun clearNotifications() {
        notificationDao.clearAll()
    }

    suspend fun exportBackup(): TvTrackerBackup {
        val currentSettings = settingsStore.settings.first()
        return TvTrackerBackup(
            formatVersion = BackupCodec.CURRENT_FORMAT_VERSION,
            exportedAt = nowMillisProvider(),
            shows = showDao.getAllShows(),
            episodes = showDao.getAllEpisodes(),
            notifications = notificationDao.getAllNotifications(),
            settings = BackupSettings(
                showDeleteLastSeasonTestButton = currentSettings.showDeleteLastSeasonTestButton,
                notificationCategories = currentSettings.notificationCategories.map { it.name }.sorted()
            )
        )
    }

    suspend fun restoreBackup(backup: TvTrackerBackup) {
        runInTransaction {
            showDao.deleteAllShows()
            notificationDao.clearAll()
            if (backup.shows.isNotEmpty()) {
                showDao.upsertShows(backup.shows)
            }
            if (backup.episodes.isNotEmpty()) {
                val validShowIds = backup.shows.mapTo(HashSet()) { it.id }
                val validEpisodes = backup.episodes.filter { it.showId in validShowIds }
                if (validEpisodes.isNotEmpty()) {
                    showDao.upsertEpisodes(validEpisodes)
                }
            }
            if (backup.notifications.isNotEmpty()) {
                notificationDao.insertNotifications(backup.notifications)
            }
        }
        val restoredCategories = backup.settings.notificationCategories
            .mapNotNull { name -> runCatching { ShowCategory.valueOf(name) }.getOrNull() }
            .toSet()
        settingsStore.restoreSettings(
            AppSettings(
                showDeleteLastSeasonTestButton = backup.settings.showDeleteLastSeasonTestButton,
                notificationCategories = restoredCategories
            )
        )
    }

    private suspend fun fetchShowWithRetry(showId: Int): TvMazeShowDto {
        var attempt = 0
        while (true) {
            try {
                return api.getShowWithEpisodes(showId)
            } catch (e: HttpException) {
                if (e.code() == 429 && attempt < 2) {
                    attempt++
                    delay(1200L * attempt)
                } else {
                    throw e
                }
            }
        }
    }

    private fun buildNotification(
        showId: Int,
        showName: String,
        posterUrl: String?,
        diff: SyncEpisodeDiff,
        nowMillis: Long
    ): NotificationEntity {
        val episodes = diff.allNotifiableEpisodes
        val today = todayProvider()
        val now = instantProvider()
        val airedOnes = episodes.filter { ShowClassifier.isEpisodeAired(it, today, now) }
        val targetEpisodes = airedOnes.ifEmpty { episodes }
        val first = targetEpisodes.firstOrNull()
        val firstLabel = first?.let {
            "${ShowClassifier.formatEpisodeCode(it.season, it.number)} „${it.name}”"
        }.orEmpty()

        val count = episodes.size
        val title = if (count == 1) {
            if (airedOnes.isNotEmpty()) "Nowy odcinek: $showName" else "Zapowiedziano odcinek: $showName"
        } else {
            "Nowe odcinki ($count): $showName"
        }
        val message = when {
            count == 1 && airedOnes.isNotEmpty() ->
                "Dostępny do obejrzenia: $firstLabel."
            count == 1 ->
                "Zapowiedziano odcinek $firstLabel${first?.airdate?.let { " ($it)" }.orEmpty()}."
            airedOnes.isNotEmpty() ->
                "Pojawiły się nowe odcinki ($count), zaczynając od $firstLabel."
            else ->
                "Dodano $count zapowiedziane odcinki, pierwszy: $firstLabel."
        }

        return NotificationEntity(
            showId = showId,
            showName = showName,
            showPosterUrl = posterUrl,
            title = title,
            message = message,
            newEpisodeCount = count,
            createdAt = nowMillis,
            isRead = false
        )
    }

    companion object {
        private const val DISCOVER_LIMIT = 40
        private const val MIN_NEW_RELEASES_TARGET = 15
        private val EXCLUDED_DISCOVER_TYPES = setOf(
            "news",
            "talk show",
            "game show",
            "sports",
            "variety"
        )
    }
}
