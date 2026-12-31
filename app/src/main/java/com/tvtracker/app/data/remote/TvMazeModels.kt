package com.tvtracker.app.data.remote

import com.google.gson.annotations.SerializedName

data class TvMazeSearchResultDto(
    val score: Double?,
    val show: TvMazeShowDto
)

data class TvMazeShowDto(
    val id: Int,
    val name: String,
    val type: String?,
    val language: String?,
    val genres: List<String>?,
    val status: String?,
    val runtime: Int?,
    val averageRuntime: Int?,
    val premiered: String?,
    val ended: String?,
    val rating: TvMazeRatingDto?,
    val weight: Int? = null,
    val network: TvMazeChannelDto?,
    val webChannel: TvMazeChannelDto?,
    val image: TvMazeImageDto?,
    val summary: String?,
    @SerializedName("_links")
    val links: TvMazeLinksDto?,
    @SerializedName("_embedded")
    val embedded: TvMazeEmbeddedDto?
)

data class TvMazeImageDto(
    val medium: String?,
    val original: String?
)

data class TvMazeRatingDto(
    val average: Double?
)

data class TvMazeChannelDto(
    val id: Int?,
    val name: String?
)

data class TvMazeLinksDto(
    val nextepisode: TvMazeLinkDto?,
    val previousepisode: TvMazeLinkDto?
)

data class TvMazeLinkDto(
    val href: String?,
    val name: String?
)

data class TvMazeEmbeddedDto(
    val episodes: List<TvMazeEpisodeDto>? = null,
    val show: TvMazeShowDto? = null
)

data class TvMazeScheduleItemDto(
    val id: Int = 0,
    val airdate: String? = null,
    val show: TvMazeShowDto? = null,
    @SerializedName("_embedded")
    val embedded: TvMazeEmbeddedDto? = null
) {
    fun extractShow(): TvMazeShowDto? = show ?: embedded?.show
}

data class TvMazeEpisodeDto(
    val id: Int,
    val name: String?,
    val season: Int?,
    val number: Int?,
    val type: String?,
    val airdate: String?,
    val airtime: String?,
    val airstamp: String?,
    val runtime: Int?,
    val image: TvMazeImageDto?,
    val summary: String?
)
