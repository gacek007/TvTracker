package com.tvtracker.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.domain.ClassifiedShow
import com.tvtracker.app.domain.ShowClassifier
import com.tvtracker.app.domain.TvMazeMapper
import com.tvtracker.app.ui.MainShowsUiState
import com.tvtracker.app.ui.components.EmptyStateCard
import com.tvtracker.app.ui.components.ShowPosterImage
import com.tvtracker.app.ui.components.StatusBadge

@Composable
fun MyShowsScreen(
    showsState: MainShowsUiState,
    onShowClick: (Int) -> Unit,
    onStartShowFirstEpisode: (ClassifiedShow, EpisodeEntity) -> Unit,
    onRestoreDroppedShow: (ClassifiedShow) -> Unit,
    onNavigateToDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pickedShowId by rememberSaveable { mutableStateOf<Int?>(null) }

    val pickedToWatchShow = pickedShowId?.let { id ->
        showsState.toWatchShows.firstOrNull { it.show.id == id }
    }

    val tabs = listOf(
        "Do obejrzenia (${showsState.toWatchShows.size})",
        "Na bieżąco (${showsState.upToDateShows.size})",
        "Zakończone (${showsState.completedShows.size})",
        "Odrzucone (${showsState.droppedShows.size})"
    )

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val isForward = targetState >= initialState
                val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = 280,
                    easing = FastOutSlowInEasing
                )
                (slideInHorizontally(slideSpec) { if (isForward) it else -it } +
                    fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(slideSpec) { if (isForward) -it else it } +
                            fadeOut(tween(180))
                    )
            },
            label = "my_shows_subtab"
        ) { tabIndex ->
            val currentList = when (tabIndex) {
                0 -> showsState.toWatchShows
                1 -> showsState.upToDateShows
                2 -> showsState.completedShows
                else -> showsState.droppedShows
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentList.isEmpty()) {
                    item(key = "empty_tab_$tabIndex") {
                        when (tabIndex) {
                            0 -> EmptyStateCard(
                                icon = Icons.Rounded.BookmarkBorder,
                                title = "Lista „Do obejrzenia” jest pusta",
                                subtitle = "Dodaj seriale w zakładce Odkrywaj, aby zaplanować je do obejrzenia.",
                                actionLabel = "Szukaj seriali",
                                onAction = onNavigateToDiscover,
                                modifier = Modifier.padding(top = 36.dp)
                            )
                            1 -> EmptyStateCard(
                                icon = Icons.Rounded.Schedule,
                                title = "Brak seriali na bieżąco",
                                subtitle = "Gdy obejrzysz wszystkie wyemitowane odcinki trwającego serialu, pojawi się on właśnie tutaj.",
                                modifier = Modifier.padding(top = 36.dp)
                            )
                            2 -> EmptyStateCard(
                                icon = Icons.Rounded.CheckCircleOutline,
                                title = "Brak zakończonych seriali",
                                subtitle = "Zakończone seriale, w których obejrzałeś wszystkie odcinki, trafią tutaj.",
                                modifier = Modifier.padding(top = 36.dp)
                            )
                            else -> EmptyStateCard(
                                icon = Icons.Rounded.Block,
                                title = "Brak odrzuconych seriali",
                                subtitle = "Seriale, których nie chcesz już oglądać, możesz oznaczyć jako odrzucone w szczegółach serialu.",
                                modifier = Modifier.padding(top = 36.dp)
                            )
                        }
                    }
                } else {
                    if (tabIndex == 0) {
                        item(key = "pick_random_to_watch") {
                            FilledTonalButton(
                                onClick = {
                                    pickedShowId = ShowClassifier.pickRandomToWatch(
                                        shows = showsState.toWatchShows,
                                        excludeShowId = pickedShowId
                                    )?.show?.id
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Wylosuj następny serial",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    items(items = currentList, key = { it.show.id }) { item ->
                        when (tabIndex) {
                            0 -> ToWatchShowCard(
                                classifiedShow = item,
                                onClick = { onShowClick(item.show.id) },
                                onStartWatching = { ep -> onStartShowFirstEpisode(item, ep) }
                            )
                            1 -> UpToDateShowCard(
                                classifiedShow = item,
                                onClick = { onShowClick(item.show.id) }
                            )
                            2 -> CompletedShowCard(
                                classifiedShow = item,
                                onClick = { onShowClick(item.show.id) }
                            )
                            else -> DroppedShowCard(
                                classifiedShow = item,
                                onClick = { onShowClick(item.show.id) },
                                onRestore = { onRestoreDroppedShow(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (pickedToWatchShow != null) {
        RandomToWatchShowDialog(
            classifiedShow = pickedToWatchShow,
            canReroll = showsState.toWatchShows.size > 1,
            onReroll = {
                pickedShowId = ShowClassifier.pickRandomToWatch(
                    shows = showsState.toWatchShows,
                    excludeShowId = pickedToWatchShow.show.id
                )?.show?.id
            },
            onOpenDetails = {
                val targetId = pickedToWatchShow.show.id
                pickedShowId = null
                onShowClick(targetId)
            },
            onDismiss = { pickedShowId = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RandomToWatchShowDialog(
    classifiedShow: ClassifiedShow,
    canReroll: Boolean,
    onReroll: () -> Unit,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Wylosowany serial",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Z listy „Do obejrzenia”",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedContent(
                    targetState = classifiedShow,
                    contentKey = { it.show.id },
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(140))
                    },
                    label = "random_to_watch_pick"
                ) { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            ShowPosterImage(
                                url = current.show.posterMediumUrl,
                                contentDescription = current.show.name,
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(110.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.show.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusBadge(
                                        text = TvMazeMapper.translateStatus(current.show.status)
                                    )
                                    if (current.airedCount > 0) {
                                        StatusBadge(
                                            text = "${current.airedCount} wyemit.",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    current.show.rating?.let { rating ->
                                        StatusBadge(
                                            text = "★ %.1f".format(rating),
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                if (current.show.genres.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = current.show.genres,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                val infoText = current.nextAiredUnwatched?.let { first ->
                                    "Start: ${ShowClassifier.formatEpisodeCode(first.season, first.number)} • ${first.name}"
                                } ?: current.nextFutureEpisode?.airdate?.let { date ->
                                    "Premiera: $date"
                                } ?: "Oczekuje na premierę"
                                Text(
                                    text = infoText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (current.show.summary.isNotBlank()) {
                            Text(
                                text = current.show.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (canReroll) {
                    OutlinedButton(
                        onClick = onReroll,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Losuj ponownie")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenDetails,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Zobacz szczegóły")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Zamknij")
            }
        }
    )
}

@Composable
private fun ToWatchShowCard(
    classifiedShow: ClassifiedShow,
    onClick: () -> Unit,
    onStartWatching: (EpisodeEntity) -> Unit
) {
    val firstAired = classifiedShow.nextAiredUnwatched
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShowPosterImage(
                url = classifiedShow.show.posterMediumUrl,
                contentDescription = classifiedShow.show.name,
                modifier = Modifier
                    .width(68.dp)
                    .height(98.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = classifiedShow.show.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(text = TvMazeMapper.translateStatus(classifiedShow.show.status))
                    if (classifiedShow.airedCount > 0) {
                        StatusBadge(
                            text = "${classifiedShow.airedCount} wyemit.",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (firstAired != null) {
                    Text(
                        text = "Pierwszy odcinek: ${ShowClassifier.formatEpisodeCode(firstAired.season, firstAired.number)} • ${firstAired.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { onStartWatching(firstAired) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "Oznacz ${ShowClassifier.formatEpisodeCode(firstAired.season, firstAired.number)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    val future = classifiedShow.nextFutureEpisode
                    val info = if (future?.airdate != null) {
                        "Premiera: ${future.airdate}"
                    } else {
                        "Oczekuje na premierę"
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun UpToDateShowCard(
    classifiedShow: ClassifiedShow,
    onClick: () -> Unit
) {
    val nextFuture = classifiedShow.nextFutureEpisode
    val nextInfo = if (nextFuture != null) {
        val code = ShowClassifier.formatEpisodeCode(nextFuture.season, nextFuture.number)
        val days = ShowClassifier.daysUntilAir(nextFuture)
        val timing = when {
            days == null -> nextFuture.airdate ?: "Data nieznana"
            days == 0L -> "Dzisiaj! (${nextFuture.airdate})"
            days == 1L -> "Jutro (${nextFuture.airdate})"
            days > 1L -> "za $days dni (${nextFuture.airdate})"
            else -> nextFuture.airdate ?: ""
        }
        "Następny: $code • $timing"
    } else {
        "Serial w trakcie — oczekuje na zapowiedź kolejnego odcinka"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShowPosterImage(
                url = classifiedShow.show.posterMediumUrl,
                contentDescription = classifiedShow.show.name,
                modifier = Modifier
                    .width(68.dp)
                    .height(98.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = classifiedShow.show.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        text = "Na bieżąco (${classifiedShow.watchedCount}/${classifiedShow.airedCount})",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    classifiedShow.userShowRating?.let { rating ->
                        StatusBadge(
                            text = "★ %.1f/10".format(rating),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = nextInfo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CompletedShowCard(
    classifiedShow: ClassifiedShow,
    onClick: () -> Unit
) {
    val timeText = ShowClassifier.formatDuration(classifiedShow.watchedMinutes).toPolishText()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShowPosterImage(
                url = classifiedShow.show.posterMediumUrl,
                contentDescription = classifiedShow.show.name,
                modifier = Modifier
                    .width(68.dp)
                    .height(98.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = classifiedShow.show.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        text = "Ukończony • ${classifiedShow.watchedCount} odc.",
                        containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                        contentColor = MaterialTheme.colorScheme.tertiary
                    )
                    classifiedShow.userShowRating?.let { rating ->
                        StatusBadge(
                            text = "★ %.1f/10".format(rating),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Czas oglądania: $timeText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DroppedShowCard(
    classifiedShow: ClassifiedShow,
    onClick: () -> Unit,
    onRestore: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShowPosterImage(
                url = classifiedShow.show.posterMediumUrl,
                contentDescription = classifiedShow.show.name,
                modifier = Modifier
                    .width(68.dp)
                    .height(98.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = classifiedShow.show.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        text = "Odrzucony",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                    StatusBadge(text = TvMazeMapper.translateStatus(classifiedShow.show.status))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Obejrzano: ${classifiedShow.watchedCount}/${classifiedShow.airedCount} wyemitowanych odc.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onRestore,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Przywróć",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}