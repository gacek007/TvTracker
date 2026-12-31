package com.tvtracker.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.domain.ShowClassifier
import com.tvtracker.app.ui.TvTrackerViewModel
import com.tvtracker.app.ui.components.EpisodeDetailsDialog
import com.tvtracker.app.ui.components.RateEpisodeDialog
import com.tvtracker.app.ui.components.RateSeasonDialog
import com.tvtracker.app.ui.screens.DiscoverScreen
import com.tvtracker.app.ui.screens.MyShowsScreen
import com.tvtracker.app.ui.screens.NotificationsScreen
import com.tvtracker.app.ui.screens.SettingsScreen
import com.tvtracker.app.ui.screens.ShowDetailScreen
import com.tvtracker.app.ui.screens.StatsScreen
import com.tvtracker.app.ui.screens.WatchNextScreen
import com.tvtracker.app.ui.theme.TvTrackerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TvTrackerApplication).container

        setContent {
            TvTrackerTheme {
                val viewModel: TvTrackerViewModel = viewModel(
                    factory = TvTrackerViewModel.Factory(container.repository, container.settingsStore)
                )
                RequestNotificationPermissionIfNeeded()
                TvTrackerApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RequestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private enum class MainTab(
    val route: String,
    val label: String,
    val title: String,
    val icon: ImageVector
) {
    WATCH_NEXT("watch_next", "Odcinki", "Do obejrzenia teraz", Icons.Rounded.PlayArrow),
    MY_SHOWS("my_shows", "Seriale", "Moje seriale", Icons.Rounded.LiveTv),
    DISCOVER("discover", "Odkrywaj", "Odkrywaj seriale", Icons.Rounded.Search),
    STATS("stats", "Statystyki", "Statystyki oglądania", Icons.Rounded.BarChart)
}

private object Routes {
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val SHOW_DETAIL = "show_detail/{showId}"
    fun showDetail(showId: Int) = "show_detail/$showId"
}

private fun mainTabIndex(route: String?): Int =
    MainTab.entries.indexOfFirst { it.route == route }

private val NavSlideSpec = tween<IntOffset>(durationMillis = 320, easing = FastOutSlowInEasing)
private val NavFadeInSpec = tween<Float>(durationMillis = 260)
private val NavFadeOutSpec = tween<Float>(durationMillis = 220)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.navEnterTransition(
    isPop: Boolean
): EnterTransition {
    val fromTab = mainTabIndex(initialState.destination.route)
    val toTab = mainTabIndex(targetState.destination.route)
    if (fromTab >= 0 && toTab >= 0) {
        val isForward = toTab >= fromTab
        return slideInHorizontally(NavSlideSpec) { if (isForward) it else -it } + fadeIn(NavFadeInSpec)
    }
    return if (isPop) {
        slideInHorizontally(NavSlideSpec) { -it / 3 } + fadeIn(NavFadeInSpec)
    } else {
        slideInHorizontally(NavSlideSpec) { it } + fadeIn(NavFadeInSpec)
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.navExitTransition(
    isPop: Boolean
): ExitTransition {
    val fromTab = mainTabIndex(initialState.destination.route)
    val toTab = mainTabIndex(targetState.destination.route)
    if (fromTab >= 0 && toTab >= 0) {
        val isForward = toTab >= fromTab
        return slideOutHorizontally(NavSlideSpec) { if (isForward) -it else it } + fadeOut(NavFadeOutSpec)
    }
    return if (isPop) {
        slideOutHorizontally(NavSlideSpec) { it } + fadeOut(NavFadeOutSpec)
    } else {
        slideOutHorizontally(NavSlideSpec) { -it / 3 } + fadeOut(NavFadeOutSpec)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TvTrackerApp(viewModel: TvTrackerViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showsState by viewModel.showsState.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val discoverState by viewModel.discoverState.collectAsState()
    val followedShowIds by viewModel.followedShowIds.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()
    val settings by viewModel.settings.collectAsState()

    val currentMainTab = MainTab.entries.firstOrNull { it.route == currentRoute }
    var lastMainTab by remember { mutableStateOf(MainTab.WATCH_NEXT) }
    if (currentMainTab != null) {
        lastMainTab = currentMainTab
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingRateDialog by remember { mutableStateOf<Triple<String, EpisodeEntity, Boolean>?>(null) }
    var pendingRateSeasonDialog by remember { mutableStateOf<Pair<com.tvtracker.app.domain.ClassifiedShow, Pair<Int, Int>>?>(null) }
    var pendingDetailsDialog by remember { mutableStateOf<Pair<String, EpisodeEntity>?>(null) }

    fun navigateToTab(tab: MainTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AnimatedVisibility(
                visible = currentMainTab != null,
                enter = fadeIn(tween(220)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(220, easing = FastOutSlowInEasing))
            ) {
                TopAppBar(
                    title = {
                        AnimatedContent(
                            targetState = lastMainTab.title,
                            transitionSpec = {
                                fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                            },
                            label = "top_bar_title"
                        ) { title ->
                            Text(title)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    actions = {
                        IconButton(
                            onClick = { viewModel.syncFollowedShowsOnStartup() },
                            enabled = !syncState.isSyncing
                        ) {
                            if (syncState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Sprawdź nowe odcinki"
                                )
                            }
                        }
                        IconButton(onClick = { navController.navigate(Routes.NOTIFICATIONS) }) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge {
                                            Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Powiadomienia"
                                )
                            }
                        }
                        IconButton(onClick = { navController.navigate(Routes.SETTINGS) }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Ustawienia"
                            )
                        }
                    }
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = currentMainTab != null,
                enter = fadeIn(tween(220)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(220, easing = FastOutSlowInEasing))
            ) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = lastMainTab == tab,
                            onClick = { navigateToTab(tab) },
                            icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = MainTab.WATCH_NEXT.route,
                enterTransition = { navEnterTransition(isPop = false) },
                exitTransition = { navExitTransition(isPop = false) },
                popEnterTransition = { navEnterTransition(isPop = true) },
                popExitTransition = { navExitTransition(isPop = true) }
            ) {
                composable(MainTab.WATCH_NEXT.route) {
                    WatchNextScreen(
                        watchingShows = showsState.watchingShows,
                        syncState = syncState,
                        onMarkEpisodeWatched = { show, episode ->
                            pendingRateDialog = Triple(show.show.name, episode, false)
                        },
                        onEpisodeInfoClick = { show, episode ->
                            pendingDetailsDialog = show.show.name to episode
                        },
                        onShowClick = { showId ->
                            navController.navigate(Routes.showDetail(showId))
                        },
                        onOpenNotifications = {
                            navController.navigate(Routes.NOTIFICATIONS)
                        },
                        onDismissBanner = { viewModel.dismissSyncBanner() },
                        onNavigateToWatchlist = { navigateToTab(MainTab.MY_SHOWS) },
                        onNavigateToDiscover = { navigateToTab(MainTab.DISCOVER) }
                    )
                }

                composable(MainTab.MY_SHOWS.route) {
                    MyShowsScreen(
                        showsState = showsState,
                        onShowClick = { showId ->
                            navController.navigate(Routes.showDetail(showId))
                        },
                        onStartShowFirstEpisode = { show, episode ->
                            pendingRateDialog = Triple(show.show.name, episode, false)
                        },
                        onRestoreDroppedShow = { classified ->
                            viewModel.setShowDropped(classified.show.id, false)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = "Przywrócono serial ${classified.show.name}",
                                    actionLabel = "Cofnij",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.setShowDropped(classified.show.id, true)
                                }
                            }
                        },
                        onNavigateToDiscover = { navigateToTab(MainTab.DISCOVER) }
                    )
                }

                composable(MainTab.DISCOVER.route) {
                    DiscoverScreen(
                        state = discoverState,
                        followedShowIds = followedShowIds,
                        onQueryChange = { viewModel.onSearchQueryChange(it) },
                        onSelectCategory = { viewModel.selectDiscoverCategory(it) },
                        onToggleFollow = { viewModel.toggleFollowShow(it) },
                        onShowClick = { showId ->
                            navController.navigate(Routes.showDetail(showId))
                        },
                        onRetryPopular = { viewModel.loadPopularShows(forceRefresh = true) }
                    )
                }

                composable(MainTab.STATS.route) {
                    StatsScreen(
                        stats = showsState.stats,
                        onShowClick = { showId ->
                            navController.navigate(Routes.showDetail(showId))
                        }
                    )
                }

                composable(Routes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notifications = notifications,
                        isSyncing = syncState.isSyncing,
                        onBack = { navController.popBackStack() },
                        onSyncNow = { viewModel.syncFollowedShowsOnStartup() },
                        onMarkAllRead = { viewModel.markAllNotificationsRead() },
                        onClearAll = { viewModel.clearNotifications() },
                        onNotificationClick = { notification ->
                            viewModel.markNotificationRead(notification.id)
                            navController.navigate(Routes.showDetail(notification.showId))
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    val backupState by viewModel.backupState.collectAsState()
                    SettingsScreen(
                        settings = settings,
                        backupState = backupState,
                        onBack = { navController.popBackStack() },
                        onToggleNotificationCategory = { category, enabled ->
                            viewModel.setNotificationCategoryEnabled(category, enabled)
                        },
                        onToggleDeleteLastSeasonTestButton = { enabled ->
                            viewModel.setShowDeleteLastSeasonTestButton(enabled)
                        },
                        onShareBackup = { context, onIntentReady ->
                            viewModel.exportBackupForShare(context, onIntentReady)
                        },
                        onSaveBackupToUri = { context, uri ->
                            viewModel.exportBackupToUri(context, uri)
                        },
                        onImportBackupFromUri = { context, uri ->
                            viewModel.prepareImportFromUri(context, uri)
                        },
                        onConfirmRestore = { viewModel.confirmRestoreBackup() },
                        onDismissRestore = { viewModel.dismissPendingRestore() },
                        onClearBackupMessage = { viewModel.clearBackupMessage() }
                    )
                }

                composable(
                    route = Routes.SHOW_DETAIL,
                    arguments = listOf(navArgument("showId") { type = NavType.IntType })
                ) { entry ->
                    val showId = entry.arguments?.getInt("showId") ?: return@composable
                    val showFlow = remember(showId) { viewModel.observeShow(showId) }
                    val show by showFlow.collectAsState(initial = null)
                    ShowDetailScreen(
                        showId = showId,
                        classifiedShow = show,
                        showDeleteLastSeasonTestButton = settings.showDeleteLastSeasonTestButton,
                        onBack = { navController.popBackStack() },
                        onRefreshShow = { viewModel.refreshShowDetails(it) },
                        onToggleFollow = { viewModel.toggleFollowShow(it) },
                        onToggleDropped = { classified, dropped ->
                            viewModel.setShowDropped(classified.show.id, dropped)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val msg = if (dropped) {
                                    "Odrzucono serial ${classified.show.name}"
                                } else {
                                    "Przywrócono serial ${classified.show.name}"
                                }
                                val result = snackbarHostState.showSnackbar(
                                    message = msg,
                                    actionLabel = "Cofnij",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.setShowDropped(classified.show.id, !dropped)
                                }
                            }
                        },
                        onToggleEpisodeWatched = { classified, episode, checked ->
                            if (checked) {
                                pendingRateDialog = Triple(classified.show.name, episode, false)
                            } else {
                                viewModel.markEpisodeWatched(episode.id, false)
                            }
                        },
                        onEditEpisodeRating = { classified, episode ->
                            pendingRateDialog = Triple(classified.show.name, episode, true)
                        },
                        onEpisodeInfoClick = { classified, episode ->
                            pendingDetailsDialog = classified.show.name to episode
                        },
                        onToggleSeasonWatched = { classified, season, episodeCount, watched ->
                            if (watched) {
                                pendingRateSeasonDialog = classified to (season to episodeCount)
                            } else {
                                viewModel.setSeasonWatched(classified.show.id, season, false)
                            }
                        },
                        onMarkAllAiredWatched = { id ->
                            viewModel.setAllAiredWatched(id, true)
                        },
                        onDeleteLastSeasonTest = { id, season ->
                            viewModel.deleteSeasonData(id, season)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = "Usunięto lokalnie sezon $season. Uruchom ponownie lub odśwież, aby przetestować synchronizację.",
                                    duration = SnackbarDuration.Long
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    pendingDetailsDialog?.let { (showName, episode) ->
        EpisodeDetailsDialog(
            showName = showName,
            episode = episode,
            onDismiss = { pendingDetailsDialog = null },
            onOpenRating = {
                pendingDetailsDialog = null
                pendingRateDialog = Triple(showName, episode, episode.isWatched)
            }
        )
    }

    pendingRateSeasonDialog?.let { (classified, seasonPair) ->
        val (seasonNumber, episodeCount) = seasonPair
        RateSeasonDialog(
            showName = classified.show.name,
            seasonNumber = seasonNumber,
            episodeCount = episodeCount,
            onDismiss = { pendingRateSeasonDialog = null },
            onConfirm = { rating ->
                pendingRateSeasonDialog = null
                viewModel.setSeasonWatchedWithRating(classified.show.id, seasonNumber, true, rating)
                val ratingSuffix = rating?.let { " • ocena $it/10" }.orEmpty()
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = "Oznaczono ${classified.show.name} — Sezon $seasonNumber$ratingSuffix",
                        duration = SnackbarDuration.Short
                    )
                }
            }
        )
    }

    pendingRateDialog?.let { (showName, episode, isEditOnly) ->
        RateEpisodeDialog(
            showName = showName,
            episode = episode,
            isEditOnly = isEditOnly,
            onDismiss = { pendingRateDialog = null },
            onConfirm = { rating ->
                pendingRateDialog = null
                if (isEditOnly) {
                    viewModel.setEpisodeRating(episode.id, rating)
                } else {
                    viewModel.markEpisodeWatchedWithRating(episode.id, true, rating)
                    val code = ShowClassifier.formatEpisodeCode(episode.season, episode.number)
                    val ratingSuffix = rating?.let { " • ocena $it/10" }.orEmpty()
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = "Oznaczono $showName $code jako obejrzany$ratingSuffix",
                            actionLabel = "Cofnij",
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.markEpisodeWatched(episode.id, false)
                        }
                    }
                }
            }
        )
    }
}
