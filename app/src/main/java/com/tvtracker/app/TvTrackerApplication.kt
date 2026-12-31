package com.tvtracker.app

import android.app.Application
import androidx.room.withTransaction
import com.tvtracker.app.data.local.AppSettingsStore
import com.tvtracker.app.data.local.SharedPrefsSettingsStore
import com.tvtracker.app.data.local.TvTrackerDatabase
import com.tvtracker.app.data.remote.TvMazeApi
import com.tvtracker.app.data.repository.TvTrackerRepository
import com.tvtracker.app.notifications.EpisodeNotificationHelper

class AppContainer(application: Application) {
    private val database = TvTrackerDatabase.getInstance(application)
    private val api = TvMazeApi.create()
    private val notificationHelper = EpisodeNotificationHelper(application)

    val settingsStore: AppSettingsStore = SharedPrefsSettingsStore(application)

    val repository = TvTrackerRepository(
        api = api,
        showDao = database.showDao(),
        notificationDao = database.notificationDao(),
        notifier = notificationHelper,
        settingsStore = settingsStore,
        runInTransaction = { block -> database.withTransaction(block) }
    )
}

class TvTrackerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
