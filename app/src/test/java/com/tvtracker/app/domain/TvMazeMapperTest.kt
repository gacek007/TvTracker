package com.tvtracker.app.domain

import com.tvtracker.app.data.local.AppSettings
import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.data.local.InMemorySettingsStore
import com.tvtracker.app.data.local.NotificationDao
import com.tvtracker.app.data.local.NotificationEntity
import com.tvtracker.app.data.local.ShowDao
import com.tvtracker.app.data.local.ShowEntity
import com.tvtracker.app.data.local.ShowWithEpisodes
import com.tvtracker.app.data.remote.TvMazeApi
import com.tvtracker.app.data.remote.TvMazeEmbeddedDto
import com.tvtracker.app.data.remote.TvMazeEpisodeDto
import com.tvtracker.app.data.remote.TvMazeRatingDto
import com.tvtracker.app.data.remote.TvMazeScheduleItemDto
import com.tvtracker.app.data.remote.TvMazeSearchResultDto
import com.tvtracker.app.data.remote.TvMazeShowDto
import com.tvtracker.app.data.repository.TvTrackerRepository
import com.tvtracker.app.notifications.NewEpisodeNotifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class TvMazeMapperTest {

    private val today = LocalDate.of(2026, 12, 1)
    private val now = Instant.parse("2026-12-01T12:00:00Z")

    private fun dtoEpisode(
        id: Int,
        season: Int? = 1,
        number: Int? = id,
        type: String? = "regular",
        airdate: String? = "2026-11-20"
    ) = TvMazeEpisodeDto(
        id = id,
        name = "Ep $id",
        season = season,
        number = number,
        type = type,
        airdate = airdate,
        airtime = "21:00",
        airstamp = null,
        runtime = 50,
        image = null,
        summary = "<p>Plot</p>"
    )

    @Test
    fun `cleanHtml and normalizeImageUrl sanitize TVMaze fields`() {
        assertEquals("Hello & world", TvMazeMapper.cleanHtml("<p>Hello &amp; <b>world</b></p>"))
        assertEquals("https://static.tvmaze.com/img.jpg", TvMazeMapper.normalizeImageUrl("http://static.tvmaze.com/img.jpg"))
    }

    @Test
    fun `initial baseline produces no diff notifications and skips unnumbered specials`() {
        val dtos = listOf(
            dtoEpisode(1, number = 1, type = "regular", airdate = "2026-11-01"),
            dtoEpisode(2, number = null, type = "significant_special", airdate = "2026-11-10"),
            dtoEpisode(3, number = 2, type = "regular", airdate = "2026-12-15")
        )

        val (mapped, diff) = TvMazeMapper.mapAndDiffEpisodes(
            showId = 10,
            defaultRuntime = 45,
            dtos = dtos,
            existingById = emptyMap(),
            isInitialBaseline = true,
            today = today,
            now = now
        )

        assertEquals(2, mapped.size)
        assertFalse(diff.hasUpdates)
        assertTrue(mapped.first { it.id == 1 }.notifiedAvailable)
        assertFalse(mapped.first { it.id == 3 }.notifiedAvailable)
    }

    @Test
    fun `subsequent sync detects newly added and newly aired episodes`() {
        val existing = mapOf(
            1 to EpisodeEntity(
                id = 1, showId = 10, season = 1, number = 1, name = "Ep 1",
                airdate = "2026-11-01", airstamp = null, runtime = 50, summary = "",
                imageUrl = null, isWatched = true, watchedAt = 100L, notifiedAvailable = true,
                userRating = 9
            ),
            2 to EpisodeEntity(
                id = 2, showId = 10, season = 1, number = 2, name = "Ep 2",
                airdate = "2026-12-01", airstamp = null, runtime = 50, summary = "",
                imageUrl = null, isWatched = false, watchedAt = null, notifiedAvailable = false
            )
        )
        val dtos = listOf(
            dtoEpisode(1, number = 1, airdate = "2026-11-01"),
            dtoEpisode(2, number = 2, airdate = "2026-12-01"),
            dtoEpisode(3, number = 3, airdate = "2026-12-08")
        )

        val (mapped, diff) = TvMazeMapper.mapAndDiffEpisodes(
            showId = 10,
            defaultRuntime = 45,
            dtos = dtos,
            existingById = existing,
            isInitialBaseline = false,
            today = today,
            now = now
        )

        assertEquals(3, mapped.size)
        assertTrue(mapped.first { it.id == 1 }.isWatched)
        assertEquals(9, mapped.first { it.id == 1 }.userRating)
        assertEquals(listOf(3), diff.newlyAddedEpisodes.map { it.id })
        assertEquals(listOf(2), diff.newlyAiredKnownEpisodes.map { it.id })
    }

    @Test
    fun `startup sync creates notification when TVMaze returns new episode`() = runTest {
        val fakeShowDao = FakeShowDao()
        val fakeNotificationDao = FakeNotificationDao()
        val notifiedList = mutableListOf<String>()

        val showDto = TvMazeShowDto(
            id = 42,
            name = "Severance",
            type = "Scripted",
            language = "English",
            genres = listOf("Drama", "Sci-Fi"),
            status = "Running",
            runtime = 50,
            averageRuntime = 50,
            premiered = "2022-02-18",
            ended = null,
            rating = null,
            network = null,
            webChannel = null,
            image = null,
            summary = "<p>Great show</p>",
            links = null,
            embedded = TvMazeEmbeddedDto(
                episodes = listOf(
                    dtoEpisode(101, season = 1, number = 1, airdate = "2026-11-01"),
                    dtoEpisode(102, season = 1, number = 2, airdate = "2026-11-29")
                )
            )
        )

        var returnNewEpisode = false
        val fakeApi = object : FakeTvMazeApi() {
            override suspend fun getShowWithEpisodes(showId: Int, embed: String): TvMazeShowDto {
                return if (!returnNewEpisode) {
                    showDto
                } else {
                    showDto.copy(
                        embedded = TvMazeEmbeddedDto(
                            episodes = showDto.embedded!!.episodes!! + dtoEpisode(
                                id = 103,
                                season = 1,
                                number = 3,
                                airdate = "2026-12-01"
                            )
                        )
                    )
                }
            }
        }

        val repo = TvTrackerRepository(
            api = fakeApi,
            showDao = fakeShowDao,
            notificationDao = fakeNotificationDao,
            notifier = object : NewEpisodeNotifier {
                override fun notifyNewEpisodes(showId: Int, title: String, message: String) {
                    notifiedList += "$title: $message"
                }
            },
            nowMillisProvider = { 5000L },
            todayProvider = { today },
            instantProvider = { now }
        )

        repo.followShow(42)
        assertEquals(0, fakeNotificationDao.items.value.size)

        returnNewEpisode = true
        val syncResult = repo.syncFollowedShowsOnStartup()

        assertEquals(1, syncResult.syncedShowsCount)
        assertEquals(1, syncResult.createdNotifications.size)
        assertEquals(1, fakeNotificationDao.items.value.size)
        assertEquals(1, notifiedList.size)
    }

    @Test
    fun `deleting last season locally triggers restoration and notification on startup sync`() = runTest {
        val fakeShowDao = FakeShowDao()
        val fakeNotificationDao = FakeNotificationDao()

        val showDto = TvMazeShowDto(
            id = 55,
            name = "Dark",
            type = "Scripted",
            language = "German",
            genres = listOf("Sci-Fi"),
            status = "Ended",
            runtime = 55,
            averageRuntime = 55,
            premiered = "2017-12-01",
            ended = "2020-06-27",
            rating = null,
            network = null,
            webChannel = null,
            image = null,
            summary = "",
            links = null,
            embedded = TvMazeEmbeddedDto(
                episodes = listOf(
                    dtoEpisode(201, season = 1, number = 1, airdate = "2017-12-01"),
                    dtoEpisode(202, season = 2, number = 1, airdate = "2019-06-21"),
                    dtoEpisode(203, season = 2, number = 2, airdate = "2019-06-21")
                )
            )
        )

        val fakeApi = object : FakeTvMazeApi() {
            override suspend fun getShowWithEpisodes(showId: Int, embed: String): TvMazeShowDto = showDto
        }

        val repo = TvTrackerRepository(
            api = fakeApi,
            showDao = fakeShowDao,
            notificationDao = fakeNotificationDao,
            nowMillisProvider = { 5000L },
            todayProvider = { today },
            instantProvider = { now }
        )

        repo.followShow(55)
        repo.setEpisodeWatchedWithRating(201, watched = true, rating = 9)
        assertEquals(3, fakeShowDao.getShowWithEpisodes(55)?.episodes?.size)

        repo.deleteSeasonData(55, 2)
        assertEquals(1, fakeShowDao.getShowWithEpisodes(55)?.episodes?.size)

        // Re-opening show details must NOT silently re-download the deleted season before startup sync.
        repo.fetchShowDetailsIfNeeded(55)
        assertEquals(1, fakeShowDao.getShowWithEpisodes(55)?.episodes?.size)

        val syncResult = repo.syncFollowedShowsOnStartup()

        assertEquals(3, fakeShowDao.getShowWithEpisodes(55)?.episodes?.size)
        assertEquals(1, syncResult.createdNotifications.size)
        assertEquals(2, syncResult.createdNotifications.first().newEpisodeCount)
    }

    @Test
    fun `marking whole season watched with rating applies rating to all season episodes`() = runTest {
        val fakeShowDao = FakeShowDao()
        val fakeNotificationDao = FakeNotificationDao()
        val showDto = TvMazeShowDto(
            id = 77,
            name = "Andor",
            type = "Scripted",
            language = "English",
            genres = listOf("Sci-Fi"),
            status = "Running",
            runtime = 45,
            averageRuntime = 45,
            premiered = "2022-09-21",
            ended = null,
            rating = null,
            network = null,
            webChannel = null,
            image = null,
            summary = "",
            links = null,
            embedded = TvMazeEmbeddedDto(
                episodes = listOf(
                    dtoEpisode(301, season = 1, number = 1, airdate = "2022-09-21"),
                    dtoEpisode(302, season = 1, number = 2, airdate = "2022-09-21"),
                    dtoEpisode(303, season = 2, number = 1, airdate = "2025-04-22")
                )
            )
        )
        val fakeApi = object : FakeTvMazeApi() {
            override suspend fun getShowWithEpisodes(showId: Int, embed: String): TvMazeShowDto = showDto
        }
        val repo = TvTrackerRepository(
            api = fakeApi,
            showDao = fakeShowDao,
            notificationDao = fakeNotificationDao,
            nowMillisProvider = { 5000L },
            todayProvider = { today },
            instantProvider = { now }
        )

        repo.followShow(77)
        repo.setSeasonWatchedWithRating(77, season = 1, watched = true, rating = 9)

        val stored = fakeShowDao.getShowWithEpisodes(77)!!
        val season1 = stored.episodes.filter { it.season == 1 }
        val season2 = stored.episodes.filter { it.season == 2 }
        assertTrue(season1.all { it.isWatched && it.userRating == 9 })
        assertTrue(season2.all { !it.isWatched && it.userRating == null })
    }

    @Test
    fun `discover categories sort by weight, filter recent premieres, and exclude daily noise`() = runTest {
        fun show(
            id: Int,
            name: String,
            type: String = "Scripted",
            premiered: String? = "2024-01-01",
            weight: Int? = 50,
            rating: Double? = 7.5
        ) = TvMazeShowDto(
            id = id,
            name = name,
            type = type,
            language = "English",
            genres = listOf("Drama"),
            status = "Running",
            runtime = 50,
            averageRuntime = 50,
            premiered = premiered,
            ended = null,
            rating = rating?.let { TvMazeRatingDto(it) },
            weight = weight,
            network = null,
            webChannel = null,
            image = null,
            summary = "",
            links = null,
            embedded = null
        )

        val oldHit = show(1, "Old Hit", premiered = "2018-05-01", weight = 99, rating = 8.9)
        val newHit = show(2, "New Hit", premiered = "2026-06-01", weight = 96, rating = 8.4)
        val newSmall = show(3, "New Niche", premiered = "2026-10-01", weight = 40, rating = 7.0)
        val dailyTalk = show(4, "Late Talk", type = "Talk Show", premiered = "2026-01-01", weight = 100, rating = 6.0)
        val classic = show(5, "Classic", premiered = "2008-01-20", weight = 85, rating = 9.5)

        val fakeApi = object : FakeTvMazeApi() {
            override suspend fun getWebSchedule(date: String?): List<TvMazeScheduleItemDto> {
                return if (date == today.toString()) {
                    listOf(
                        TvMazeScheduleItemDto(id = 10, embedded = TvMazeEmbeddedDto(show = newHit)),
                        TvMazeScheduleItemDto(id = 11, embedded = TvMazeEmbeddedDto(show = newSmall))
                    )
                } else {
                    emptyList()
                }
            }

            override suspend fun getBroadcastSchedule(date: String?): List<TvMazeScheduleItemDto> {
                return if (date == today.toString()) {
                    listOf(
                        TvMazeScheduleItemDto(id = 20, show = oldHit),
                        TvMazeScheduleItemDto(id = 21, show = dailyTalk),
                        // Duplicate of newHit to ensure deduplication across schedules
                        TvMazeScheduleItemDto(id = 22, show = newHit)
                    )
                } else {
                    emptyList()
                }
            }

            override suspend fun getShowsPage(page: Int): List<TvMazeShowDto> = listOf(oldHit, classic)
        }

        val repo = TvTrackerRepository(
            api = fakeApi,
            showDao = FakeShowDao(),
            notificationDao = FakeNotificationDao(),
            todayProvider = { today },
            instantProvider = { now }
        )

        val trending = repo.getDiscoverShows(DiscoverCategory.TRENDING)
        assertEquals(listOf(1, 2, 3), trending.map { it.id })

        val newReleases = repo.getDiscoverShows(DiscoverCategory.NEW_RELEASES)
        assertEquals(listOf(2, 3), newReleases.map { it.id })

        val topRated = repo.getDiscoverShows(DiscoverCategory.TOP_RATED)
        assertEquals(listOf(5, 1), topRated.map { it.id })
    }

    @Test
    fun `startup sync downloads episodes for all shows but filters notifications by settings`() = runTest {
        val fakeShowDao = FakeShowDao()
        val fakeNotificationDao = FakeNotificationDao()
        val notifiedShowIds = mutableListOf<Int>()
        val settingsStore = InMemorySettingsStore(
            AppSettings(
                notificationCategories = setOf(ShowCategory.WATCHING, ShowCategory.UP_TO_DATE)
            )
        )

        fun makeDto(id: Int, name: String, episodeIds: List<Int>): TvMazeShowDto = TvMazeShowDto(
            id = id,
            name = name,
            type = "Scripted",
            language = "English",
            genres = listOf("Drama"),
            status = "Running",
            runtime = 45,
            averageRuntime = 45,
            premiered = "2024-01-01",
            ended = null,
            rating = null,
            network = null,
            webChannel = null,
            image = null,
            summary = "",
            links = null,
            embedded = TvMazeEmbeddedDto(
                episodes = episodeIds.mapIndexed { idx, epId ->
                    dtoEpisode(epId, season = 1, number = idx + 1, airdate = "2026-11-20")
                }
            )
        )

        var includeNewEpisodes = false
        val fakeApi = object : FakeTvMazeApi() {
            override suspend fun getShowWithEpisodes(showId: Int, embed: String): TvMazeShowDto {
                return when (showId) {
                    1 -> makeDto(1, "Watching Show", if (includeNewEpisodes) listOf(101, 102, 103) else listOf(101, 102))
                    2 -> makeDto(2, "To Watch Show", if (includeNewEpisodes) listOf(201, 202) else listOf(201))
                    3 -> makeDto(3, "Dropped Show", if (includeNewEpisodes) listOf(301, 302) else listOf(301))
                    4 -> makeDto(4, "Up To Date Show", if (includeNewEpisodes) listOf(401, 402) else listOf(401))
                    else -> throw IllegalArgumentException("Unknown show $showId")
                }
            }
        }

        val repo = TvTrackerRepository(
            api = fakeApi,
            showDao = fakeShowDao,
            notificationDao = fakeNotificationDao,
            notifier = object : NewEpisodeNotifier {
                override fun notifyNewEpisodes(showId: Int, title: String, message: String) {
                    notifiedShowIds += showId
                }
            },
            settingsStore = settingsStore,
            nowMillisProvider = { 5000L },
            todayProvider = { today },
            instantProvider = { now }
        )

        repo.followShow(1)
        repo.setEpisodeWatched(101, true) // WATCHING (102 still unwatched)
        repo.followShow(2) // TO_WATCH (0 watched)
        repo.followShow(3)
        repo.setShowDropped(3, true) // DROPPED
        repo.followShow(4)
        repo.setEpisodeWatched(401, true) // UP_TO_DATE

        includeNewEpisodes = true
        val result = repo.syncFollowedShowsOnStartup()

        assertEquals(4, result.syncedShowsCount)
        // Episode data must still be downloaded and saved for ALL 4 shows.
        assertEquals(3, fakeShowDao.getShowWithEpisodes(1)?.episodes?.size)
        assertEquals(2, fakeShowDao.getShowWithEpisodes(2)?.episodes?.size)
        assertEquals(2, fakeShowDao.getShowWithEpisodes(3)?.episodes?.size)
        assertEquals(2, fakeShowDao.getShowWithEpisodes(4)?.episodes?.size)

        // Notifications should only fire for WATCHING (1) and UP_TO_DATE (4).
        assertEquals(setOf(1, 4), result.createdNotifications.map { it.showId }.toSet())
        assertEquals(setOf(1, 4), notifiedShowIds.toSet())
    }

    private open class FakeTvMazeApi : TvMazeApi {
        override suspend fun searchShows(query: String): List<TvMazeSearchResultDto> = emptyList()
        override suspend fun getShowsPage(page: Int): List<TvMazeShowDto> = emptyList()
        override suspend fun getBroadcastSchedule(date: String?): List<TvMazeScheduleItemDto> = emptyList()
        override suspend fun getWebSchedule(date: String?): List<TvMazeScheduleItemDto> = emptyList()
        override suspend fun getShowWithEpisodes(showId: Int, embed: String): TvMazeShowDto =
            throw UnsupportedOperationException("Not mocked")
    }

    private class FakeShowDao : ShowDao {
        private val shows = mutableMapOf<Int, ShowEntity>()
        private val episodes = mutableMapOf<Int, EpisodeEntity>()
        private val trigger = MutableStateFlow(0)

        private fun notifyChange() {
            trigger.value++
        }

        override fun observeFollowedShowsWithEpisodes(): Flow<List<ShowWithEpisodes>> =
            trigger.map { getFollowedShowsWithEpisodes() }

        override fun observeShowWithEpisodes(showId: Int): Flow<ShowWithEpisodes?> =
            trigger.map { getShowWithEpisodes(showId) }

        override fun observeFollowedShowIds(): Flow<List<Int>> =
            trigger.map { shows.values.filter { it.isFollowing }.map { it.id } }

        override suspend fun getFollowedShowsWithEpisodes(): List<ShowWithEpisodes> =
            shows.values.filter { it.isFollowing }.map { s ->
                ShowWithEpisodes(s, episodes.values.filter { it.showId == s.id })
            }

        override suspend fun getShowWithEpisodes(showId: Int): ShowWithEpisodes? =
            shows[showId]?.let { s ->
                ShowWithEpisodes(s, episodes.values.filter { it.showId == showId })
            }

        override suspend fun getShow(showId: Int): ShowEntity? = shows[showId]

        override suspend fun getAllShows(): List<ShowEntity> = shows.values.toList()

        override suspend fun getAllEpisodes(): List<EpisodeEntity> = episodes.values.toList()

        override suspend fun upsertShow(show: ShowEntity) {
            shows[show.id] = show
            notifyChange()
        }

        override suspend fun upsertShows(shows: List<ShowEntity>) {
            shows.forEach { this.shows[it.id] = it }
            notifyChange()
        }

        override suspend fun upsertEpisodes(episodes: List<EpisodeEntity>) {
            episodes.forEach { this.episodes[it.id] = it }
            notifyChange()
        }

        override suspend fun setEpisodeWatched(episodeId: Int, watched: Boolean, watchedAt: Long?) {
            episodes[episodeId]?.let {
                episodes[episodeId] = it.copy(isWatched = watched, watchedAt = watchedAt)
                notifyChange()
            }
        }

        override suspend fun setEpisodeWatchedWithRating(episodeId: Int, watched: Boolean, watchedAt: Long?, rating: Int?) {
            episodes[episodeId]?.let {
                episodes[episodeId] = it.copy(isWatched = watched, watchedAt = watchedAt, userRating = rating)
                notifyChange()
            }
        }

        override suspend fun setEpisodeRating(episodeId: Int, rating: Int?) {
            episodes[episodeId]?.let {
                episodes[episodeId] = it.copy(userRating = rating)
                notifyChange()
            }
        }

        override suspend fun setEpisodesWatched(episodeIds: List<Int>, watched: Boolean, watchedAt: Long?) {
            episodeIds.forEach { id ->
                episodes[id]?.let {
                    episodes[id] = it.copy(isWatched = watched, watchedAt = watchedAt)
                }
            }
            notifyChange()
        }

        override suspend fun setEpisodesWatchedWithRating(
            episodeIds: List<Int>,
            watched: Boolean,
            watchedAt: Long?,
            rating: Int
        ) {
            episodeIds.forEach { id ->
                episodes[id]?.let {
                    episodes[id] = it.copy(isWatched = watched, watchedAt = watchedAt, userRating = rating)
                }
            }
            notifyChange()
        }

        override suspend fun deleteSeasonEpisodes(showId: Int, season: Int) {
            episodes.entries.removeIf { it.value.showId == showId && it.value.season == season }
            notifyChange()
        }

        override suspend fun setShowFollowing(showId: Int, following: Boolean) {
            shows[showId]?.let {
                shows[showId] = it.copy(
                    isFollowing = following,
                    isDropped = if (!following) false else it.isDropped
                )
                notifyChange()
            }
        }

        override suspend fun setShowDropped(showId: Int, dropped: Boolean) {
            shows[showId]?.let {
                shows[showId] = it.copy(isDropped = dropped)
                notifyChange()
            }
        }

        override suspend fun deleteShow(showId: Int) {
            shows.remove(showId)
            episodes.entries.removeIf { it.value.showId == showId }
            notifyChange()
        }

        override suspend fun deleteAllShows() {
            shows.clear()
            episodes.clear()
            notifyChange()
        }
    }

    private class FakeNotificationDao : NotificationDao {
        val items = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeNotifications(): Flow<List<NotificationEntity>> = items

        override suspend fun getAllNotifications(): List<NotificationEntity> = items.value

        override fun observeUnreadCount(): Flow<Int> = items.map { list -> list.count { !it.isRead } }

        override suspend fun insertNotifications(notifications: List<NotificationEntity>) {
            val nextStart = (items.value.maxOfOrNull { it.id } ?: 0L) + 1L
            val numbered = notifications.mapIndexed { index, n ->
                if (n.id == 0L) n.copy(id = nextStart + index) else n
            }
            items.value = numbered + items.value
        }

        override suspend fun markAllRead() {
            items.value = items.value.map { it.copy(isRead = true) }
        }

        override suspend fun markRead(notificationId: Long) {
            items.value = items.value.map { if (it.id == notificationId) it.copy(isRead = true) else it }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }
}
