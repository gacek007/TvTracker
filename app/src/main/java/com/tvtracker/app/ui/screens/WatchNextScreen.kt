package com.tvtracker.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tvtracker.app.data.local.EpisodeEntity
import com.tvtracker.app.domain.ClassifiedShow
import com.tvtracker.app.domain.ShowClassifier
import com.tvtracker.app.ui.SyncUiState
import com.tvtracker.app.ui.components.EmptyStateCard
import com.tvtracker.app.ui.components.ShowPosterImage
import com.tvtracker.app.ui.components.StatusBadge

@Composable
fun WatchNextScreen(
    watchingShows: List<ClassifiedShow>,
    syncState: SyncUiState,
    onMarkEpisodeWatched: (ClassifiedShow, EpisodeEntity) -> Unit,
    onEpisodeInfoClick: (ClassifiedShow, EpisodeEntity) -> Unit,
    onShowClick: (Int) -> Unit,
    onOpenNotifications: () -> Unit,
    onDismissBanner: () -> Unit,
    onNavigateToWatchlist: () -> Unit,
    onNavigateToDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        syncState.bannerMessage?.let { banner ->
            item(key = "sync_banner") {
                Box(modifier = Modifier.animateItem()) {
                    SyncUpdateBanner(
                        message = banner,
                        onClick = onOpenNotifications,
                        onDismiss = onDismissBanner
                    )
                }
            }
        }

        if (watchingShows.isEmpty()) {
            item(key = "empty_watch_next") {
                EmptyStateCard(
                    icon = Icons.Rounded.PlayCircleOutline,
                    title = "Brak odcinków do nadrobienia",
                    subtitle = "Zacznij oglądać serial z listy „Do obejrzenia” lub wyszukaj nowy tytuł w zakładce Odkrywaj.",
                    actionLabel = "Przejdź do Odkrywaj",
                    onAction = onNavigateToDiscover,
                    modifier = Modifier.padding(top = 36.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable(onClick = onNavigateToWatchlist)
                    ) {
                        Text(
                            text = "Zobacz „Do obejrzenia”",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        } else {
            item(key = "header") {
                Text(
                    text = "Następne odcinki (${watchingShows.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(
                items = watchingShows,
                key = { it.show.id }
            ) { item ->
                val nextEpisode = item.nextAiredUnwatched ?: return@items
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .animateItem(
                            fadeInSpec = tween(260),
                            fadeOutSpec = tween(260),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    AnimatedContent(
                        targetState = item to nextEpisode,
                        contentKey = { (_, episode) -> episode.id },
                        transitionSpec = {
                            val prev = initialState.second
                            val next = targetState.second
                            val isAdvancing = (next.season > prev.season) ||
                                (next.season == prev.season && next.number >= prev.number)
                            val slideSpec = tween<IntOffset>(
                                durationMillis = 360,
                                easing = FastOutSlowInEasing
                            )
                            val enter = slideInHorizontally(slideSpec) {
                                if (isAdvancing) it else -it
                            } + fadeIn(tween(280, delayMillis = 60))
                            val exit = slideOutHorizontally(slideSpec) {
                                if (isAdvancing) -it else it
                            } + fadeOut(tween(240))
                            (enter togetherWith exit).using(SizeTransform(clip = true))
                        },
                        label = "watch_next_episode_slide_${item.show.id}"
                    ) { (animatedShow, animatedEpisode) ->
                        WatchNextEpisodeCard(
                            classifiedShow = animatedShow,
                            episode = animatedEpisode,
                            onMarkWatched = { onMarkEpisodeWatched(animatedShow, animatedEpisode) },
                            onInfoClick = { onEpisodeInfoClick(animatedShow, animatedEpisode) },
                            onClick = { onShowClick(animatedShow.show.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncUpdateBanner(
    message: String,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Zamknij",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WatchNextEpisodeCard(
    classifiedShow: ClassifiedShow,
    episode: EpisodeEntity,
    onMarkWatched: () -> Unit,
    onInfoClick: () -> Unit,
    onClick: () -> Unit
) {
    val progress = if (classifiedShow.airedCount > 0) {
        classifiedShow.watchedCount.toFloat() / classifiedShow.airedCount.toFloat()
    } else {
        0f
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onInfoClick
            )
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
                    .width(74.dp)
                    .height(106.dp)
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(
                        text = ShowClassifier.formatEpisodeCode(episode.season, episode.number),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (classifiedShow.airedUnwatchedCount > 1) {
                        Text(
                            text = "+${classifiedShow.airedUnwatchedCount - 1} kolejne",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = episode.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                val metaParts = buildList {
                    add("${episode.runtime} min")
                    episode.airdate?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = "${classifiedShow.watchedCount}/${classifiedShow.airedCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onMarkWatched,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Oznacz jako obejrzany"
                    )
                }

                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Opis odcinka",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
