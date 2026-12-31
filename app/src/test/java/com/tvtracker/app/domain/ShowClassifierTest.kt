package com.tvtracker.app.domain

import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.data.local.ShowEntity
import com.tvtracker.app.data.local.ShowWithEpisodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import kotlin.random.Random

class ShowClassifierTest {

    private val today = LocalDate.of(2026, 12, 1)
    private val now = Instant.parse("2026-12-01T12:00:00Z")

    private fun sampleShow(
        id: Int = 1,
        name: String = "Test Show",
        status: String = "Running",
        genres: String = "Drama, Sci-Fi",
        avgRuntime: Int = 45,
        nextEpUrl: String? = null,
        isDropped: Boolean = false
    ) = ShowEntity(
        id = id,
        name = name,
        summary = "",
        status = status,
        genres = genres,
        premiered = "2024-01-01",
        ended = null,
        averageRuntime = avgRuntime,
        rating = 8.5,
        networkName = "HBO",
        posterMediumUrl = null,
        posterOriginalUrl = null,
        nextEpisodeUrl = nextEpUrl,
        isFollowing = true,
        isDropped = isDropped,
        addedAt = 1000L,
        lastSyncedAt = 1000L
    )

    private fun sampleEpisode(
        id: Int,
        showId: Int = 1,
        season: Int = 1,
        number: Int,
        airdate: String? = "2026-11-01",
        runtime: Int = 45,
        isWatched: Boolean = false,
        userRating: Int? = null
    ) = EpisodeEntity(
        id = id,
        showId = showId,
        season = season,
        number = number,
        name = "Episode $number",
        airdate = airdate,
        airstamp = null,
        runtime = runtime,
        summary = "",
        imageUrl = null,
        isWatched = isWatched,
        watchedAt = if (isWatched) 1000L else null,
        notifiedAvailable = true,
        userRating = userRating
    )

    @Test
    fun `show with zero watched episodes is classified as TO_WATCH`() {
        val show = ShowWithEpisodes(
            show = sampleShow(status = "Ended"),
            episodes = listOf(
                sampleEpisode(1, number = 1, isWatched = false),
                sampleEpisode(2, number = 2, isWatched = false)
            )
        )

        val classified = ShowClassifier.classify(show, today, now)

        assertEquals(ShowCategory.TO_WATCH, classified.category)
        assertEquals(1, classified.nextAiredUnwatched?.id)
        assertEquals(0, classified.watchedCount)
    }

    @Test
    fun `started show with aired unwatched episode is WATCHING and picks earliest unwatched`() {
        val show = ShowWithEpisodes(
            show = sampleShow(status = "Running"),
            episodes = listOf(
                sampleEpisode(3, number = 3, airdate = "2026-12-10", isWatched = false),
                sampleEpisode(2, number = 2, airdate = "2026-11-15", isWatched = false),
                sampleEpisode(1, number = 1, airdate = "2026-11-01", isWatched = true)
            )
        )

        val classified = ShowClassifier.classify(show, today, now)

        assertEquals(ShowCategory.WATCHING, classified.category)
        assertEquals(2, classified.nextAiredUnwatched?.id)
        assertEquals(3, classified.nextFutureEpisode?.id)
        assertEquals(1, classified.airedUnwatchedCount)
        assertEquals(2, classified.airedCount)
    }

    @Test
    fun `running show with all aired episodes watched is UP_TO_DATE`() {
        val show = ShowWithEpisodes(
            show = sampleShow(status = "Running"),
            episodes = listOf(
                sampleEpisode(1, number = 1, airdate = "2026-11-01", isWatched = true),
                sampleEpisode(2, number = 2, airdate = "2026-11-08", isWatched = true),
                sampleEpisode(3, number = 3, airdate = "2026-12-08", isWatched = false)
            )
        )

        val classified = ShowClassifier.classify(show, today, now)

        assertEquals(ShowCategory.UP_TO_DATE, classified.category)
        assertNull(classified.nextAiredUnwatched)
        assertEquals(3, classified.nextFutureEpisode?.id)
    }

    @Test
    fun `ended show with all episodes watched and no future episodes is COMPLETED`() {
        val show = ShowWithEpisodes(
            show = sampleShow(status = "Ended"),
            episodes = listOf(
                sampleEpisode(1, number = 1, airdate = "2025-01-01", isWatched = true),
                sampleEpisode(2, number = 2, airdate = "2025-01-08", isWatched = true)
            )
        )

        val classified = ShowClassifier.classify(show, today, now)

        assertEquals(ShowCategory.COMPLETED, classified.category)
        assertEquals(90L, classified.watchedMinutes)
    }

    @Test
    fun `computeStats aggregates total minutes, episodes, and genres`() {
        val s1 = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 1, name = "A", status = "Ended", genres = "Drama, Crime"),
                episodes = listOf(
                    sampleEpisode(10, showId = 1, number = 1, runtime = 60, isWatched = true),
                    sampleEpisode(11, showId = 1, number = 2, runtime = 50, isWatched = true)
                )
            ),
            today,
            now
        )
        val s2 = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 2, name = "B", status = "Running", genres = "Drama"),
                episodes = listOf(
                    sampleEpisode(20, showId = 2, number = 1, runtime = 30, isWatched = true),
                    sampleEpisode(21, showId = 2, number = 2, runtime = 30, isWatched = false)
                )
            ),
            today,
            now
        )

        val stats = ShowClassifier.computeStats(listOf(s1, s2))

        assertEquals(140L, stats.totalWatchedMinutes)
        assertEquals(3, stats.totalWatchedEpisodes)
        assertEquals(1, stats.totalRemainingAiredEpisodes)
        assertEquals(1, stats.completedShowsCount)
        assertEquals(1, stats.watchingShowsCount)
        assertEquals("A", stats.topShowsByTime.first().showName)
        assertEquals("Drama", stats.topGenres.first().genre)
        assertEquals(140L, stats.topGenres.first().watchedMinutes)
    }

    @Test
    fun `formatDuration formats polish time units accurately`() {
        assertEquals("0 min", ShowClassifier.formatDuration(0).toPolishText())
        assertEquals("45 min", ShowClassifier.formatDuration(45).toPolishText())
        assertEquals("2 godz. 15 min", ShowClassifier.formatDuration(135).toPolishText())
        assertEquals("1 dzień 3 godz. 5 min", ShowClassifier.formatDuration(1625).toPolishText())
    }

    @Test
    fun `season averages and show average from seasons are calculated accurately`() {
        val show = ShowWithEpisodes(
            show = sampleShow(status = "Running"),
            episodes = listOf(
                sampleEpisode(1, season = 1, number = 1, isWatched = true, userRating = 8),
                sampleEpisode(2, season = 1, number = 2, isWatched = true, userRating = 10),
                sampleEpisode(3, season = 2, number = 1, isWatched = true, userRating = 5),
                sampleEpisode(4, season = 2, number = 2, isWatched = true, userRating = null),
                sampleEpisode(5, season = 3, number = 1, isWatched = false, userRating = null)
            )
        )

        val classified = ShowClassifier.classify(show, today, now)

        assertEquals(9.0, classified.seasonRatings[1]!!, 0.001)
        assertEquals(5.0, classified.seasonRatings[2]!!, 0.001)
        assertNull(classified.seasonRatings[3])
        assertEquals(7.0, classified.userShowRating!!, 0.001)
    }

    @Test
    fun `dropped show is classified as DROPPED and excluded from remaining aired episodes`() {
        val active = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 1, name = "Active", status = "Running"),
                episodes = listOf(
                    sampleEpisode(1, showId = 1, number = 1, isWatched = true),
                    sampleEpisode(2, showId = 1, number = 2, isWatched = false)
                )
            ),
            today,
            now
        )
        val dropped = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 2, name = "Dropped", status = "Running", isDropped = true),
                episodes = listOf(
                    sampleEpisode(3, showId = 2, number = 1, runtime = 40, isWatched = true),
                    sampleEpisode(4, showId = 2, number = 2, runtime = 40, isWatched = false),
                    sampleEpisode(5, showId = 2, number = 3, runtime = 40, isWatched = false)
                )
            ),
            today,
            now
        )

        assertEquals(ShowCategory.DROPPED, dropped.category)

        val stats = ShowClassifier.computeStats(listOf(active, dropped))
        assertEquals(1, stats.watchingShowsCount)
        assertEquals(1, stats.droppedShowsCount)
        assertEquals(2, stats.totalFollowedShows)
        assertEquals(1, stats.totalRemainingAiredEpisodes)
        assertEquals(85L, stats.totalWatchedMinutes)
    }

    @Test
    fun `pickRandomToWatch picks only from TO_WATCH shows`() {
        val toWatch = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 1, name = "To Watch"),
                episodes = listOf(sampleEpisode(1, showId = 1, number = 1, isWatched = false))
            ),
            today,
            now
        )
        val watching = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 2, name = "Watching"),
                episodes = listOf(
                    sampleEpisode(2, showId = 2, number = 1, isWatched = true),
                    sampleEpisode(3, showId = 2, number = 2, isWatched = false)
                )
            ),
            today,
            now
        )
        val completed = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 3, name = "Completed", status = "Ended"),
                episodes = listOf(sampleEpisode(4, showId = 3, number = 1, isWatched = true))
            ),
            today,
            now
        )
        val dropped = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 4, name = "Dropped", isDropped = true),
                episodes = listOf(sampleEpisode(5, showId = 4, number = 1, isWatched = false))
            ),
            today,
            now
        )

        val picked = ShowClassifier.pickRandomToWatch(
            shows = listOf(watching, completed, dropped, toWatch),
            random = Random(42)
        )

        assertNotNull(picked)
        assertEquals(ShowCategory.TO_WATCH, picked?.category)
        assertEquals(1, picked?.show?.id)
    }

    @Test
    fun `pickRandomToWatch returns null when no TO_WATCH shows exist`() {
        val watching = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 2, name = "Watching"),
                episodes = listOf(
                    sampleEpisode(2, showId = 2, number = 1, isWatched = true),
                    sampleEpisode(3, showId = 2, number = 2, isWatched = false)
                )
            ),
            today,
            now
        )

        assertNull(ShowClassifier.pickRandomToWatch(listOf(watching)))
        assertNull(ShowClassifier.pickRandomToWatch(emptyList()))
    }

    @Test
    fun `pickRandomToWatch excludes current show when multiple TO_WATCH exist`() {
        val first = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 1, name = "First"),
                episodes = listOf(sampleEpisode(1, showId = 1, number = 1, isWatched = false))
            ),
            today,
            now
        )
        val second = ShowClassifier.classify(
            ShowWithEpisodes(
                show = sampleShow(id = 2, name = "Second"),
                episodes = listOf(sampleEpisode(2, showId = 2, number = 1, isWatched = false))
            ),
            today,
            now
        )

        val rerolled = ShowClassifier.pickRandomToWatch(
            shows = listOf(first, second),
            excludeShowId = 1,
            random = Random(0)
        )
        assertEquals(2, rerolled?.show?.id)
        assertNotEquals(1, rerolled?.show?.id)

        val onlyOne = ShowClassifier.pickRandomToWatch(
            shows = listOf(first),
            excludeShowId = 1,
            random = Random(0)
        )
        assertEquals(1, onlyOne?.show?.id)
    }
}
