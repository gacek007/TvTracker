package com.tvtracker.app.domain

import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.data.local.ShowEntity
import com.tvtracker.app.data.local.ShowWithEpisodes
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

enum class ShowCategory {
    WATCHING,
    TO_WATCH,
    UP_TO_DATE,
    COMPLETED,
    DROPPED
}

enum class DiscoverCategory(val label: String, val sectionTitle: String) {
    TRENDING("Na czasie", "Popularne teraz w streamingu i TV"),
    NEW_RELEASES("Nowe premiery", "Nowe seriale na czasie"),
    TOP_RATED("Klasyki", "Najwyżej oceniane klasyki")
}

data class ClassifiedShow(
    val show: ShowEntity,
    val episodes: List<EpisodeEntity>,
    val category: ShowCategory,
    val watchedCount: Int,
    val airedCount: Int,
    val totalEpisodesCount: Int,
    val airedUnwatchedCount: Int,
    val nextAiredUnwatched: EpisodeEntity?,
    val nextFutureEpisode: EpisodeEntity?,
    val watchedMinutes: Long,
    /** Average 1..10 user rating per season, computed from rated episodes in that season. */
    val seasonRatings: Map<Int, Double> = emptyMap(),
    /** Overall 1..10 user rating for the show, computed as the average of rated season averages. */
    val userShowRating: Double? = null
)

data class ShowTimeBreakdown(
    val showId: Int,
    val showName: String,
    val posterUrl: String?,
    val watchedMinutes: Long,
    val watchedEpisodes: Int,
    val totalAiredEpisodes: Int
)

data class GenreTimeBreakdown(
    val genre: String,
    val watchedMinutes: Long,
    val watchedEpisodes: Int
)

data class WatchStats(
    val totalWatchedMinutes: Long,
    val totalWatchedEpisodes: Int,
    val totalRemainingAiredEpisodes: Int,
    val totalFollowedShows: Int,
    val watchingShowsCount: Int,
    val toWatchShowsCount: Int,
    val upToDateShowsCount: Int,
    val completedShowsCount: Int,
    val droppedShowsCount: Int = 0,
    val topShowsByTime: List<ShowTimeBreakdown>,
    val topGenres: List<GenreTimeBreakdown>
)

data class DurationDisplay(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val totalMinutes: Long
) {
    fun toPolishText(): String {
        if (totalMinutes <= 0L) return "0 min"
        val parts = buildList {
            if (days > 0) add("$days ${if (days == 1L) "dzień" else "dni"}")
            if (hours > 0) add("$hours godz.")
            if (minutes > 0 || isEmpty()) add("$minutes min")
        }
        return parts.joinToString(" ")
    }
}

object ShowClassifier {

    fun isEpisodeAired(
        episode: EpisodeEntity,
        today: LocalDate = LocalDate.now(),
        now: Instant = Instant.now()
    ): Boolean {
        val airstamp = episode.airstamp
        if (!airstamp.isNullOrBlank()) {
            runCatching { Instant.parse(airstamp) }.getOrNull()?.let { instant ->
                return !instant.isAfter(now)
            }
        }
        val airdate = episode.airdate
        if (!airdate.isNullOrBlank()) {
            runCatching { LocalDate.parse(airdate) }.getOrNull()?.let { date ->
                return !date.isAfter(today)
            }
        }
        return false
    }

    fun daysUntilAir(
        episode: EpisodeEntity,
        today: LocalDate = LocalDate.now()
    ): Long? {
        val airdate = episode.airdate
        if (airdate.isNullOrBlank()) return null
        val date = runCatching { LocalDate.parse(airdate) }.getOrNull() ?: return null
        return ChronoUnit.DAYS.between(today, date)
    }

    fun classify(
        showWithEpisodes: ShowWithEpisodes,
        today: LocalDate = LocalDate.now(),
        now: Instant = Instant.now()
    ): ClassifiedShow {
        val sortedEpisodes = showWithEpisodes.episodes.sortedWith(
            compareBy<EpisodeEntity>({ it.season }, { it.number }, { it.id })
        )
        val airedEpisodes = sortedEpisodes.filter { isEpisodeAired(it, today, now) }
        val futureEpisodes = sortedEpisodes.filter { !isEpisodeAired(it, today, now) }
        val watchedEpisodes = sortedEpisodes.filter { it.isWatched }
        val airedUnwatched = airedEpisodes.filter { !it.isWatched }

        val show = showWithEpisodes.show
        val hasPlannedFuture = futureEpisodes.isNotEmpty() ||
            !show.nextEpisodeUrl.isNullOrBlank() ||
            !show.status.equals("Ended", ignoreCase = true)

        val category = when {
            show.isDropped -> ShowCategory.DROPPED
            watchedEpisodes.isEmpty() -> ShowCategory.TO_WATCH
            airedUnwatched.isNotEmpty() -> ShowCategory.WATCHING
            hasPlannedFuture -> ShowCategory.UP_TO_DATE
            else -> ShowCategory.COMPLETED
        }

        val watchedMinutes = watchedEpisodes.sumOf { ep ->
            (if (ep.runtime > 0) ep.runtime else show.averageRuntime).toLong()
        }

        val seasonRatings = computeSeasonRatings(sortedEpisodes)
        val userShowRating = computeShowRatingFromSeasons(seasonRatings)

        return ClassifiedShow(
            show = show,
            episodes = sortedEpisodes,
            category = category,
            watchedCount = watchedEpisodes.size,
            airedCount = airedEpisodes.size,
            totalEpisodesCount = sortedEpisodes.size,
            airedUnwatchedCount = airedUnwatched.size,
            nextAiredUnwatched = airedUnwatched.firstOrNull(),
            nextFutureEpisode = futureEpisodes.firstOrNull(),
            watchedMinutes = watchedMinutes,
            seasonRatings = seasonRatings,
            userShowRating = userShowRating
        )
    }

    fun computeSeasonRatings(episodes: List<EpisodeEntity>): Map<Int, Double> {
        return episodes
            .groupBy { it.season }
            .mapNotNull { (season, seasonEpisodes) ->
                val ratings = seasonEpisodes.mapNotNull { it.userRating }
                if (ratings.isEmpty()) null else season to ratings.average()
            }
            .toMap()
    }

    fun computeShowRatingFromSeasons(seasonRatings: Map<Int, Double>): Double? {
        if (seasonRatings.isEmpty()) return null
        return seasonRatings.values.average()
    }

    fun computeStats(classifiedShows: List<ClassifiedShow>): WatchStats {
        val totalWatchedMinutes = classifiedShows.sumOf { it.watchedMinutes }
        val totalWatchedEpisodes = classifiedShows.sumOf { it.watchedCount }
        val totalRemainingAired = classifiedShows
            .filter { it.category != ShowCategory.DROPPED }
            .sumOf { it.airedUnwatchedCount }

        val topShows = classifiedShows
            .filter { it.watchedMinutes > 0L }
            .sortedByDescending { it.watchedMinutes }
            .map {
                ShowTimeBreakdown(
                    showId = it.show.id,
                    showName = it.show.name,
                    posterUrl = it.show.posterMediumUrl,
                    watchedMinutes = it.watchedMinutes,
                    watchedEpisodes = it.watchedCount,
                    totalAiredEpisodes = it.airedCount
                )
            }

        val genreMinutes = mutableMapOf<String, Long>()
        val genreEpisodes = mutableMapOf<String, Int>()
        classifiedShows.forEach { classified ->
            if (classified.watchedCount > 0) {
                val genres = classified.show.genres
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                genres.forEach { genre ->
                    genreMinutes[genre] = (genreMinutes[genre] ?: 0L) + classified.watchedMinutes
                    genreEpisodes[genre] = (genreEpisodes[genre] ?: 0) + classified.watchedCount
                }
            }
        }

        val topGenres = genreMinutes.entries
            .sortedByDescending { it.value }
            .map { (genre, mins) ->
                GenreTimeBreakdown(
                    genre = genre,
                    watchedMinutes = mins,
                    watchedEpisodes = genreEpisodes[genre] ?: 0
                )
            }

        return WatchStats(
            totalWatchedMinutes = totalWatchedMinutes,
            totalWatchedEpisodes = totalWatchedEpisodes,
            totalRemainingAiredEpisodes = totalRemainingAired,
            totalFollowedShows = classifiedShows.size,
            watchingShowsCount = classifiedShows.count { it.category == ShowCategory.WATCHING },
            toWatchShowsCount = classifiedShows.count { it.category == ShowCategory.TO_WATCH },
            upToDateShowsCount = classifiedShows.count { it.category == ShowCategory.UP_TO_DATE },
            completedShowsCount = classifiedShows.count { it.category == ShowCategory.COMPLETED },
            droppedShowsCount = classifiedShows.count { it.category == ShowCategory.DROPPED },
            topShowsByTime = topShows,
            topGenres = topGenres
        )
    }

    fun pickRandomToWatch(
        shows: List<ClassifiedShow>,
        excludeShowId: Int? = null,
        random: Random = Random.Default
    ): ClassifiedShow? {
        val toWatch = shows.filter { it.category == ShowCategory.TO_WATCH }
        if (toWatch.isEmpty()) return null
        val candidates = if (excludeShowId != null && toWatch.size > 1) {
            toWatch.filter { it.show.id != excludeShowId }
        } else {
            toWatch
        }
        return candidates.randomOrNull(random)
    }

    fun formatEpisodeCode(season: Int, number: Int): String =
        "S%02dE%02d".format(season, number)

    fun formatDuration(totalMinutes: Long): DurationDisplay {
        val safeMinutes = totalMinutes.coerceAtLeast(0L)
        val days = safeMinutes / (24L * 60L)
        val remainingAfterDays = safeMinutes % (24L * 60L)
        val hours = remainingAfterDays / 60L
        val minutes = remainingAfterDays % 60L
        return DurationDisplay(
            days = days,
            hours = hours,
            minutes = minutes,
            totalMinutes = safeMinutes
        )
    }
}
