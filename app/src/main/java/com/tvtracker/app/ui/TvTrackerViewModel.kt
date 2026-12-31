package com.tvtracker.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tvtracker.app.data.backup.BackupStorageHelper
import com.tvtracker.app.data.backup.TvTrackerBackup
import com.tvtracker.app.data.local.AppSettings
import com.tvtracker.app.data.local.AppSettingsStore
import com.tvtracker.app.data.local.InMemorySettingsStore
import com.tvtracker.app.data.local.NotificationEntity
import com.tvtracker.app.data.remote.TvMazeShowDto
import com.tvtracker.app.data.repository.TvTrackerRepository
import com.tvtracker.app.domain.ClassifiedShow
import com.tvtracker.app.domain.DiscoverCategory
import com.tvtracker.app.domain.ShowCategory
import com.tvtracker.app.domain.ShowClassifier
import com.tvtracker.app.domain.WatchStats
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SyncUiState(
    val isSyncing: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null
)

data class DiscoverUiState(
    val query: String = "",
    val selectedCategory: DiscoverCategory = DiscoverCategory.TRENDING,
    val isLoading: Boolean = false,
    val searchResults: List<TvMazeShowDto> = emptyList(),
    val categoryShows: Map<DiscoverCategory, List<TvMazeShowDto>> = emptyMap(),
    val errorMessage: String? = null,
    val followInProgressIds: Set<Int> = emptySet()
) {
    val activeCategoryShows: List<TvMazeShowDto>
        get() = categoryShows[selectedCategory].orEmpty()
}

data class MainShowsUiState(
    val watchingShows: List<ClassifiedShow> = emptyList(),
    val toWatchShows: List<ClassifiedShow> = emptyList(),
    val upToDateShows: List<ClassifiedShow> = emptyList(),
    val completedShows: List<ClassifiedShow> = emptyList(),
    val droppedShows: List<ClassifiedShow> = emptyList(),
    val stats: WatchStats = ShowClassifier.computeStats(emptyList())
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val pendingRestore: TvTrackerBackup? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

@OptIn(FlowPreview::class)
class TvTrackerViewModel(
    private val repository: TvTrackerRepository,
    private val settingsStore: AppSettingsStore = InMemorySettingsStore()
) : ViewModel() {

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val _discoverState = MutableStateFlow(DiscoverUiState())
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")

    val showsState: StateFlow<MainShowsUiState> = repository.observeClassifiedShows()
        .combine(MutableStateFlow(Unit)) { classified, _ ->
            MainShowsUiState(
                watchingShows = classified.filter { it.category == ShowCategory.WATCHING },
                toWatchShows = classified.filter { it.category == ShowCategory.TO_WATCH },
                upToDateShows = classified.filter { it.category == ShowCategory.UP_TO_DATE },
                completedShows = classified.filter { it.category == ShowCategory.COMPLETED },
                droppedShows = classified.filter { it.category == ShowCategory.DROPPED },
                stats = ShowClassifier.computeStats(classified)
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainShowsUiState()
        )

    val followedShowIds: StateFlow<Set<Int>> = repository.observeFollowedShowIds()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val notifications: StateFlow<List<NotificationEntity>> = repository.observeNotifications()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val unreadNotificationsCount: StateFlow<Int> = repository.observeUnreadNotificationsCount()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    init {
        syncFollowedShowsOnStartup()
        loadPopularShows()
        observeSearchDebounce()
    }

    private fun observeSearchDebounce() {
        viewModelScope.launch {
            _searchQuery
                .debounce(350)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.isBlank()) {
                        _discoverState.update {
                            it.copy(
                                isLoading = false,
                                searchResults = emptyList(),
                                errorMessage = null
                            )
                        }
                    } else {
                        performSearch(query)
                    }
                }
        }
    }

    fun syncFollowedShowsOnStartup() {
        if (_syncState.value.isSyncing) return
        viewModelScope.launch {
            _syncState.update { it.copy(isSyncing = true, errorMessage = null) }
            runCatching {
                repository.syncFollowedShowsOnStartup()
            }.onSuccess { result ->
                val newCount = result.createdNotifications.sumOf { it.newEpisodeCount }
                val banner = when {
                    newCount > 0 -> "Znaleziono nowe odcinki ($newCount) w ${result.createdNotifications.size} serialach!"
                    result.failedShowsCount > 0 && result.syncedShowsCount == 0 -> null
                    else -> null
                }
                val err = if (result.failedShowsCount > 0 && result.syncedShowsCount == 0) {
                    "Nie udało się połączyć z TVMaze podczas sprawdzania aktualizacji."
                } else {
                    null
                }
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        bannerMessage = banner ?: it.bannerMessage,
                        errorMessage = err
                    )
                }
            }.onFailure {
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = "Błąd synchronizacji z TVMaze."
                    )
                }
            }
        }
    }

    fun dismissSyncBanner() {
        _syncState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    fun markEpisodeWatched(episodeId: Int, watched: Boolean = true) {
        viewModelScope.launch {
            repository.setEpisodeWatched(episodeId, watched)
        }
    }

    fun markEpisodeWatchedWithRating(episodeId: Int, watched: Boolean, rating: Int?) {
        viewModelScope.launch {
            repository.setEpisodeWatchedWithRating(episodeId, watched, rating)
        }
    }

    fun setEpisodeRating(episodeId: Int, rating: Int?) {
        viewModelScope.launch {
            repository.setEpisodeRating(episodeId, rating)
        }
    }

    fun deleteSeasonData(showId: Int, season: Int) {
        viewModelScope.launch {
            repository.deleteSeasonData(showId, season)
        }
    }

    fun setSeasonWatched(showId: Int, season: Int, watched: Boolean) {
        viewModelScope.launch {
            repository.setSeasonWatched(showId, season, watched)
        }
    }

    fun setSeasonWatchedWithRating(showId: Int, season: Int, watched: Boolean, rating: Int?) {
        viewModelScope.launch {
            repository.setSeasonWatchedWithRating(showId, season, watched, rating)
        }
    }

    fun setAllAiredWatched(showId: Int, watched: Boolean) {
        viewModelScope.launch {
            repository.setAllAiredWatched(showId, watched)
        }
    }

    fun onSearchQueryChange(query: String) {
        _discoverState.update { it.copy(query = query) }
        _searchQuery.value = query
    }

    fun selectDiscoverCategory(category: DiscoverCategory) {
        if (_discoverState.value.selectedCategory == category &&
            _discoverState.value.activeCategoryShows.isNotEmpty()
        ) {
            return
        }
        _discoverState.update { it.copy(selectedCategory = category, errorMessage = null) }
        loadDiscoverCategory(category = category, forceRefresh = false)
    }

    fun loadPopularShows(forceRefresh: Boolean = false) {
        loadDiscoverCategory(
            category = _discoverState.value.selectedCategory,
            forceRefresh = forceRefresh
        )
    }

    private fun loadDiscoverCategory(
        category: DiscoverCategory,
        forceRefresh: Boolean = false
    ) {
        viewModelScope.launch {
            if (!forceRefresh && _discoverState.value.categoryShows[category]?.isNotEmpty() == true) {
                return@launch
            }
            _discoverState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.getDiscoverShows(category, forceRefresh = forceRefresh)
            }.onSuccess { shows ->
                _discoverState.update {
                    it.copy(
                        isLoading = false,
                        categoryShows = it.categoryShows + (category to shows),
                        errorMessage = null
                    )
                }
            }.onFailure {
                _discoverState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Nie udało się pobrać listy seriali z TVMaze."
                    )
                }
            }
        }
    }

    private suspend fun performSearch(query: String) {
        _discoverState.update { it.copy(isLoading = true, errorMessage = null) }
        runCatching {
            repository.searchShows(query)
        }.onSuccess { results ->
            _discoverState.update {
                it.copy(isLoading = false, searchResults = results, errorMessage = null)
            }
        }.onFailure {
            _discoverState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Błąd wyszukiwania w TVMaze. Sprawdź połączenie z internetem."
                )
            }
        }
    }

    fun toggleFollowShow(showId: Int) {
        if (showId in _discoverState.value.followInProgressIds) return
        viewModelScope.launch {
            _discoverState.update { it.copy(followInProgressIds = it.followInProgressIds + showId) }
            runCatching {
                if (showId in followedShowIds.value) {
                    repository.unfollowShow(showId)
                } else {
                    repository.followShow(showId)
                }
            }.onFailure {
                _discoverState.update {
                    it.copy(errorMessage = "Nie udało się zaktualizować obserwowanego serialu.")
                }
            }
            _discoverState.update { it.copy(followInProgressIds = it.followInProgressIds - showId) }
        }
    }

    fun observeShow(showId: Int): Flow<ClassifiedShow?> = repository.observeShow(showId)

    fun refreshShowDetails(showId: Int) {
        viewModelScope.launch {
            runCatching {
                repository.fetchShowDetailsIfNeeded(showId)
            }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun clearNotifications() {
        viewModelScope.launch {
            repository.clearNotifications()
        }
    }

    fun setShowDropped(showId: Int, dropped: Boolean) {
        viewModelScope.launch {
            repository.setShowDropped(showId, dropped)
        }
    }

    fun setShowDeleteLastSeasonTestButton(enabled: Boolean) {
        settingsStore.setShowDeleteLastSeasonTestButton(enabled)
    }

    fun setNotificationCategoryEnabled(category: ShowCategory, enabled: Boolean) {
        settingsStore.setNotificationCategoryEnabled(category, enabled)
    }

    fun exportBackupForShare(context: Context, onReadyToShare: (Intent) -> Unit) {
        if (_backupState.value.isBusy) return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
            try {
                val backup = repository.exportBackup()
                val uri = BackupStorageHelper.writeBackupToCacheForShare(context, backup)
                val intent = BackupStorageHelper.buildShareBackupIntent(uri)
                _backupState.update { it.copy(isBusy = false) }
                onReadyToShare(intent)
            } catch (e: Exception) {
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = e.message ?: "Nie udało się przygotować kopii zapasowej.",
                        isError = true
                    )
                }
            }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        if (_backupState.value.isBusy) return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
            try {
                val backup = repository.exportBackup()
                BackupStorageHelper.writeBackupToUri(context, uri, backup)
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Zapisano kopię zapasową (${backup.shows.size} seriali, ${backup.episodes.size} odcinków).",
                        isError = false
                    )
                }
            } catch (e: Exception) {
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = e.message ?: "Nie udało się zapisać kopii zapasowej.",
                        isError = true
                    )
                }
            }
        }
    }

    fun prepareImportFromUri(context: Context, uri: Uri) {
        if (_backupState.value.isBusy) return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
            try {
                val backup = BackupStorageHelper.readBackupFromUri(context, uri)
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        pendingRestore = backup
                    )
                }
            } catch (e: Exception) {
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = e.message ?: "Nie udało się odczytać pliku kopii zapasowej.",
                        isError = true
                    )
                }
            }
        }
    }

    fun confirmRestoreBackup() {
        val pending = _backupState.value.pendingRestore ?: return
        if (_backupState.value.isBusy) return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
            try {
                repository.restoreBackup(pending)
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        pendingRestore = null,
                        statusMessage = "Przywrócono dane: ${pending.shows.size} seriali, ${pending.episodes.size} odcinków.",
                        isError = false
                    )
                }
            } catch (e: Exception) {
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        pendingRestore = null,
                        statusMessage = e.message ?: "Nie udało się przywrócić kopii zapasowej.",
                        isError = true
                    )
                }
            }
        }
    }

    fun dismissPendingRestore() {
        _backupState.update { it.copy(pendingRestore = null) }
    }

    fun clearBackupMessage() {
        _backupState.update { it.copy(statusMessage = null, isError = false) }
    }

    class Factory(
        private val repository: TvTrackerRepository,
        private val settingsStore: AppSettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TvTrackerViewModel(repository, settingsStore) as T
        }
    }
}
