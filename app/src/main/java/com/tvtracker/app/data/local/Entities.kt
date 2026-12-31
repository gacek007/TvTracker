package com.tvtracker.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "shows")
data class ShowEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val summary: String,
    val status: String,
    val genres: String,
    val premiered: String?,
    val ended: String?,
    val averageRuntime: Int,
    val rating: Double?,
    val networkName: String?,
    val posterMediumUrl: String?,
    val posterOriginalUrl: String?,
    val nextEpisodeUrl: String?,
    val isFollowing: Boolean,
    val isDropped: Boolean = false,
    val addedAt: Long,
    val lastSyncedAt: Long
)

@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = ShowEntity::class,
            parentColumns = ["id"],
            childColumns = ["showId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("showId")]
)
data class EpisodeEntity(
    @PrimaryKey val id: Int,
    val showId: Int,
    val season: Int,
    val number: Int,
    val name: String,
    val airdate: String?,
    val airstamp: String?,
    val runtime: Int,
    val summary: String,
    val imageUrl: String?,
    val isWatched: Boolean,
    val watchedAt: Long?,
    /** Tracks whether the user has already been notified (or silently initialized) about this episode being available. */
    val notifiedAvailable: Boolean,
    /** Optional 1..10 user rating for this episode. */
    val userRating: Int? = null
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val showId: Int,
    val showName: String,
    val showPosterUrl: String?,
    val title: String,
    val message: String,
    val newEpisodeCount: Int,
    val createdAt: Long,
    val isRead: Boolean = false
)

data class ShowWithEpisodes(
    @Embedded val show: ShowEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "showId"
    )
    val episodes: List<EpisodeEntity>
)
