package com.tvtracker.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ShowDao {

    @Transaction
    @Query("SELECT * FROM shows WHERE isFollowing = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeFollowedShowsWithEpisodes(): Flow<List<ShowWithEpisodes>>

    @Transaction
    @Query("SELECT * FROM shows WHERE id = :showId")
    fun observeShowWithEpisodes(showId: Int): Flow<ShowWithEpisodes?>

    @Query("SELECT id FROM shows WHERE isFollowing = 1")
    fun observeFollowedShowIds(): Flow<List<Int>>

    @Transaction
    @Query("SELECT * FROM shows WHERE isFollowing = 1")
    suspend fun getFollowedShowsWithEpisodes(): List<ShowWithEpisodes>

    @Transaction
    @Query("SELECT * FROM shows WHERE id = :showId")
    suspend fun getShowWithEpisodes(showId: Int): ShowWithEpisodes?

    @Query("SELECT * FROM shows WHERE id = :showId")
    suspend fun getShow(showId: Int): ShowEntity?

    @Query("SELECT * FROM shows")
    suspend fun getAllShows(): List<ShowEntity>

    @Query("SELECT * FROM episodes")
    suspend fun getAllEpisodes(): List<EpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShow(show: ShowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShows(shows: List<ShowEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisodes(episodes: List<EpisodeEntity>)

    @Query("UPDATE episodes SET isWatched = :watched, watchedAt = :watchedAt WHERE id = :episodeId")
    suspend fun setEpisodeWatched(episodeId: Int, watched: Boolean, watchedAt: Long?)

    @Query("UPDATE episodes SET isWatched = :watched, watchedAt = :watchedAt, userRating = :rating WHERE id = :episodeId")
    suspend fun setEpisodeWatchedWithRating(episodeId: Int, watched: Boolean, watchedAt: Long?, rating: Int?)

    @Query("UPDATE episodes SET userRating = :rating WHERE id = :episodeId")
    suspend fun setEpisodeRating(episodeId: Int, rating: Int?)

    @Query("UPDATE episodes SET isWatched = :watched, watchedAt = :watchedAt WHERE id IN (:episodeIds)")
    suspend fun setEpisodesWatched(episodeIds: List<Int>, watched: Boolean, watchedAt: Long?)

    @Query("UPDATE episodes SET isWatched = :watched, watchedAt = :watchedAt, userRating = :rating WHERE id IN (:episodeIds)")
    suspend fun setEpisodesWatchedWithRating(episodeIds: List<Int>, watched: Boolean, watchedAt: Long?, rating: Int)

    @Query("DELETE FROM episodes WHERE showId = :showId AND season = :season")
    suspend fun deleteSeasonEpisodes(showId: Int, season: Int)

    @Query("UPDATE shows SET isFollowing = :following, isDropped = CASE WHEN :following = 0 THEN 0 ELSE isDropped END WHERE id = :showId")
    suspend fun setShowFollowing(showId: Int, following: Boolean)

    @Query("UPDATE shows SET isDropped = :dropped WHERE id = :showId")
    suspend fun setShowDropped(showId: Int, dropped: Boolean)

    @Query("DELETE FROM shows WHERE id = :showId")
    suspend fun deleteShow(showId: Int)

    @Query("DELETE FROM shows")
    suspend fun deleteAllShows()
}

@Dao
interface NotificationDao {

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC, id DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC, id DESC")
    suspend fun getAllNotifications(): List<NotificationEntity>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllRead()

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :notificationId")
    suspend fun markRead(notificationId: Long)

    @Query("DELETE FROM notifications")
    suspend fun clearAll()
}
