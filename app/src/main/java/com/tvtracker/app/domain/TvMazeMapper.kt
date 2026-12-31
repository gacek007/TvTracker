package com.tvtracker.app.domain

import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.data.local.ShowEntity
import com.tvtracker.app.data.remote.TvMazeEpisodeDto
import com.tvtracker.app.data.remote.TvMazeShowDto
import java.time.Instant
import java.time.LocalDate

data class SyncEpisodeDiff(
    val newlyAddedEpisodes: List<EpisodeEntity>,
    val newlyAiredKnownEpisodes: List<EpisodeEntity>
) {
    val allNotifiableEpisodes: List<EpisodeEntity>
        get() = (newlyAddedEpisodes + newlyAiredKnownEpisodes)
            .distinctBy { it.id }
            .sortedWith(compareBy({ it.season }, { it.number }, { it.id }))

    val hasUpdates: Boolean
        get() = newlyAddedEpisodes.isNotEmpty() || newlyAiredKnownEpisodes.isNotEmpty()
}

object TvMazeMapper {

    private const val DEFAULT_EPISODE_RUNTIME = 45
    private val HTML_TAG_REGEX = Regex("<[^>]*>")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeImageUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith("http://")) {
            "https://" + url.removePrefix("http://")
        } else {
            url
        }
    }

    fun cleanHtml(html: String?): String {
        if (html.isNullOrBlank()) return ""
        return html
            .replace(HTML_TAG_REGEX, " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    fun translateStatus(status: String): String = when (status.lowercase()) {
        "running" -> "Emitowany"
        "ended" -> "Zakończony"
        "to be determined" -> "W oczekiwaniu (TBD)"
        "in development" -> "W produkcji"
        else -> status.ifBlank { "Nieznany" }
    }

    fun toShowEntity(
        dto: TvMazeShowDto,
        existing: ShowEntity?,
        isFollowing: Boolean,
        nowMillis: Long,
        isDropped: Boolean = existing?.isDropped ?: false
    ): ShowEntity {
        val avgRuntime = dto.averageRuntime ?: dto.runtime ?: existing?.averageRuntime ?: DEFAULT_EPISODE_RUNTIME
        return ShowEntity(
            id = dto.id,
            name = dto.name,
            summary = cleanHtml(dto.summary),
            status = dto.status ?: "Unknown",
            genres = dto.genres.orEmpty().joinToString(", "),
            premiered = dto.premiered,
            ended = dto.ended,
            averageRuntime = if (avgRuntime > 0) avgRuntime else DEFAULT_EPISODE_RUNTIME,
            rating = dto.rating?.average,
            networkName = dto.network?.name ?: dto.webChannel?.name,
            posterMediumUrl = normalizeImageUrl(dto.image?.medium),
            posterOriginalUrl = normalizeImageUrl(dto.image?.original),
            nextEpisodeUrl = dto.links?.nextepisode?.href,
            isFollowing = isFollowing,
            isDropped = isDropped,
            addedAt = existing?.addedAt ?: nowMillis,
            lastSyncedAt = nowMillis
        )
    }

    fun mapAndDiffEpisodes(
        showId: Int,
        defaultRuntime: Int,
        dtos: List<TvMazeEpisodeDto>,
        existingById: Map<Int, EpisodeEntity>,
        isInitialBaseline: Boolean,
        today: LocalDate = LocalDate.now(),
        now: Instant = Instant.now()
    ): Pair<List<EpisodeEntity>, SyncEpisodeDiff> {
        val regularDtos = dtos.filter { dto ->
            dto.season != null && dto.number != null &&
                (dto.type == null || dto.type == "regular")
        }

        val newlyAdded = mutableListOf<EpisodeEntity>()
        val newlyAiredKnown = mutableListOf<EpisodeEntity>()

        val mapped = regularDtos.map { dto ->
            val existing = existingById[dto.id]
            val runtime = (dto.runtime ?: defaultRuntime).let {
                if (it > 0) it else DEFAULT_EPISODE_RUNTIME
            }
            val candidate = EpisodeEntity(
                id = dto.id,
                showId = showId,
                season = dto.season ?: 0,
                number = dto.number ?: 0,
                name = dto.name?.ifBlank { "Odcinek ${dto.number}" } ?: "Odcinek ${dto.number}",
                airdate = dto.airdate,
                airstamp = dto.airstamp,
                runtime = runtime,
                summary = cleanHtml(dto.summary),
                imageUrl = normalizeImageUrl(dto.image?.medium ?: dto.image?.original),
                isWatched = existing?.isWatched ?: false,
                watchedAt = existing?.watchedAt,
                notifiedAvailable = existing?.notifiedAvailable ?: false,
                userRating = existing?.userRating
            )

            val airedNow = ShowClassifier.isEpisodeAired(candidate, today, now)

            if (isInitialBaseline) {
                candidate.copy(notifiedAvailable = airedNow)
            } else if (existing == null) {
                val entity = candidate.copy(notifiedAvailable = airedNow)
                newlyAdded += entity
                entity
            } else if (!existing.notifiedAvailable && airedNow && !existing.isWatched) {
                val entity = candidate.copy(notifiedAvailable = true)
                newlyAiredKnown += entity
                entity
            } else {
                candidate
            }
        }

        return mapped to SyncEpisodeDiff(
            newlyAddedEpisodes = newlyAdded,
            newlyAiredKnownEpisodes = newlyAiredKnown
        )
    }
}
