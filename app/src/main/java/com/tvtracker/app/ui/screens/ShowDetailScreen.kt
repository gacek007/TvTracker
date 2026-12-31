package com.tvtracker.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.tvtracker.app.ui.components.ShowPosterImage
import com.tvtracker.app.ui.components.StatusBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowDetailScreen(
    showId: Int,
    classifiedShow: ClassifiedShow?,
    showDeleteLastSeasonTestButton: Boolean,
    onBack: () -> Unit,
    onRefreshShow: (Int) -> Unit,
    onToggleFollow: (Int) -> Unit,
    onToggleDropped: (ClassifiedShow, Boolean) -> Unit,
    onToggleEpisodeWatched: (ClassifiedShow, EpisodeEntity, Boolean) -> Unit,
    onEditEpisodeRating: (ClassifiedShow, EpisodeEntity) -> Unit,
    onEpisodeInfoClick: (ClassifiedShow, EpisodeEntity) -> Unit,
    onToggleSeasonWatched: (ClassifiedShow, Int, Int, Boolean) -> Unit,
    onMarkAllAiredWatched: (Int) -> Unit,
    onDeleteLastSeasonTest: (Int, Int) -> Unit
) {
    LaunchedEffect(showId) {
        onRefreshShow(showId)
    }

    val expandedSeasons = remember(showId) { mutableStateMapOf<Int, Boolean>() }
    var didInitExpansion by remember(showId) { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = classifiedShow?.show?.name ?: "Szczegóły serialu",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Wstecz"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        if (classifiedShow == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val episodesBySeason = remember(classifiedShow.episodes) {
            classifiedShow.episodes.groupBy { it.season }.toSortedMap()
        }
        val lastSeasonNumber = episodesBySeason.keys.maxOrNull()

        LaunchedEffect(episodesBySeason.keys) {
            if (!didInitExpansion && episodesBySeason.isNotEmpty()) {
                didInitExpansion = true
                classifiedShow.nextAiredUnwatched?.season?.let { season ->
                    expandedSeasons[season] = true
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "show_header") {
                ShowHeaderCard(
                    classifiedShow = classifiedShow,
                    onToggleFollow = { onToggleFollow(showId) },
                    onToggleDropped = { dropped -> onToggleDropped(classifiedShow, dropped) },
                    onMarkAllAiredWatched = { onMarkAllAiredWatched(showId) }
                )
            }

            if (classifiedShow.show.summary.isNotBlank()) {
                item(key = "show_summary") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Opis",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = classifiedShow.show.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(
                items = episodesBySeason.entries.toList(),
                key = { "season_${it.key}" }
            ) { (seasonNumber, seasonEpisodes) ->
                val isExpanded = expandedSeasons[seasonNumber] == true
                SeasonAccordionCard(
                    seasonNumber = seasonNumber,
                    seasonRating = classifiedShow.seasonRatings[seasonNumber],
                    showDeleteTestButton = showDeleteLastSeasonTestButton && seasonNumber == lastSeasonNumber,
                    episodes = seasonEpisodes,
                    isExpanded = isExpanded,
                    onToggleExpand = { expandedSeasons[seasonNumber] = !isExpanded },
                    onToggleSeasonWatched = { markWatched ->
                        onToggleSeasonWatched(classifiedShow, seasonNumber, seasonEpisodes.size, markWatched)
                    },
                    onToggleEpisodeWatched = { episode, checked ->
                        onToggleEpisodeWatched(classifiedShow, episode, checked)
                    },
                    onEditEpisodeRating = { episode ->
                        onEditEpisodeRating(classifiedShow, episode)
                    },
                    onEpisodeInfoClick = { episode ->
                        onEpisodeInfoClick(classifiedShow, episode)
                    },
                    onDeleteLastSeasonTest = {
                        onDeleteLastSeasonTest(showId, seasonNumber)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShowHeaderCard(
    classifiedShow: ClassifiedShow,
    onToggleFollow: () -> Unit,
    onToggleDropped: (Boolean) -> Unit,
    onMarkAllAiredWatched: () -> Unit
) {
    val show = classifiedShow.show
    val progress = if (classifiedShow.airedCount > 0) {
        classifiedShow.watchedCount.toFloat() / classifiedShow.airedCount.toFloat()
    } else {
        0f
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                ShowPosterImage(
                    url = show.posterOriginalUrl ?: show.posterMediumUrl,
                    contentDescription = show.name,
                    modifier = Modifier
                        .width(104.dp)
                        .height(150.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = show.name,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusBadge(text = TvMazeMapper.translateStatus(show.status))
                        if (show.isDropped) {
                            StatusBadge(
                                text = "Odrzucony",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        show.rating?.let { rating ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "%.1f".format(rating),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    classifiedShow.userShowRating?.let { userRating ->
                        Spacer(modifier = Modifier.height(6.dp))
                        val ratedSeasons = classifiedShow.seasonRatings.size
                        StatusBadge(
                            text = "Twoja ocena: ★ %.1f/10 ($ratedSeasons sez.)".format(userRating),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    show.networkName?.let { net ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = net,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (show.genres.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = show.genres,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (show.isFollowing) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onToggleFollow,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Obserwujesz", style = MaterialTheme.typography.labelMedium)
                            }
                            if (show.isDropped) {
                                FilledTonalButton(
                                    onClick = { onToggleDropped(false) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Przywróć", style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onToggleDropped(true) },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Odrzuć", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = onToggleFollow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Obserwuj", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Postęp: ${classifiedShow.watchedCount}/${classifiedShow.airedCount} wyemitowanych odc.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = ShowClassifier.formatDuration(classifiedShow.watchedMinutes).toPolishText(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            if (classifiedShow.airedUnwatchedCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onMarkAllAiredWatched,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Oznacz wszystkie wyemitowane jako obejrzane")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeasonAccordionCard(
    seasonNumber: Int,
    seasonRating: Double?,
    showDeleteTestButton: Boolean,
    episodes: List<EpisodeEntity>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleSeasonWatched: (Boolean) -> Unit,
    onToggleEpisodeWatched: (EpisodeEntity, Boolean) -> Unit,
    onEditEpisodeRating: (EpisodeEntity) -> Unit,
    onEpisodeInfoClick: (EpisodeEntity) -> Unit,
    onDeleteLastSeasonTest: () -> Unit
) {
    val watchedInSeason = episodes.count { it.isWatched }
    val allWatched = episodes.isNotEmpty() && watchedInSeason == episodes.size

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sezon $seasonNumber",
                            style = MaterialTheme.typography.titleMedium
                        )
                        seasonRating?.let { avg ->
                            StatusBadge(
                                text = "★ %.1f/10".format(avg),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Text(
                        text = "$watchedInSeason / ${episodes.size} obejrzanych",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(onClick = { onToggleSeasonWatched(!allWatched) }) {
                    Text(if (allWatched) "Odznacz sezon" else "Oznacz sezon")
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null
                )
            }

            if (showDeleteTestButton) {
                OutlinedButton(
                    onClick = onDeleteLastSeasonTest,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("TEST: Usuń dane sezonu $seasonNumber")
                }
            }

            if (isExpanded) {
                episodes.forEach { episode ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    val isAired = ShowClassifier.isEpisodeAired(episode)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onToggleEpisodeWatched(episode, !episode.isWatched) },
                                onLongClick = { onEpisodeInfoClick(episode) }
                            )
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = ShowClassifier.formatEpisodeCode(episode.season, episode.number),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = episode.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val subtitle = buildList {
                                episode.airdate?.takeIf { it.isNotBlank() }?.let { add(it) }
                                add("${episode.runtime} min")
                                if (!isAired) add("Nadchodzący")
                            }.joinToString(" • ")
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isAired) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                )
                                episode.userRating?.let { rating ->
                                    StatusBadge(
                                        text = "★ $rating/10",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.clickable { onEditEpisodeRating(episode) }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { onEpisodeInfoClick(episode) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Szczegóły odcinka",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Checkbox(
                            checked = episode.isWatched,
                            onCheckedChange = { checked ->
                                onToggleEpisodeWatched(episode, checked)
                            }
                        )
                    }
                }
            }
        }
    }
}
