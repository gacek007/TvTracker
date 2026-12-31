package com.tvtracker.app.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface TvMazeApi {

    @GET("search/shows")
    suspend fun searchShows(@Query("q") query: String): List<TvMazeSearchResultDto>

    @GET("shows")
    suspend fun getShowsPage(@Query("page") page: Int = 0): List<TvMazeShowDto>

    @GET("schedule")
    suspend fun getBroadcastSchedule(
        @Query("date") date: String? = null
    ): List<TvMazeScheduleItemDto>

    @GET("schedule/web")
    suspend fun getWebSchedule(
        @Query("date") date: String? = null
    ): List<TvMazeScheduleItemDto>

    @GET("shows/{id}")
    suspend fun getShowWithEpisodes(
        @Path("id") showId: Int,
        @Query("embed") embed: String = "episodes"
    ): TvMazeShowDto

    companion object {
        private const val BASE_URL = "https://api.tvmaze.com/"

        fun create(): TvMazeApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(TvMazeApi::class.java)
        }
    }
}
