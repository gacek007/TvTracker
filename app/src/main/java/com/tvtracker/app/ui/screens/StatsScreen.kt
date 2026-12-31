package com.tvtracker.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvtracker.app.domain.ShowClassifier
import com.tvtracker.app.domain.WatchStats
import com.tvtracker.app.ui.components.EmptyStateCard
import com.tvtracker.app.ui.components.ShowPosterImage

@Composable
fun StatsScreen(
    stats: WatchStats,
    onShowClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val duration = ShowClassifier.formatDuration(stats.totalWatchedMinutes)
    val totalHours = stats.totalWatchedMinutes / 60.0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hero_time") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Łączny czas oglądania",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = duration.toPolishText(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "To łącznie %.1f godzin (${stats.totalWatchedMinutes} minut) przed ekranem".format(totalHours),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        item(key = "metrics_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        label = "Obejrzane odcinki",
                        value = stats.totalWatchedEpisodes.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        label = "Do nadrobienia",
                        value = stats.totalRemainingAiredEpisodes.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        label = "Obserwowane seriale",
                        value = stats.totalFollowedShows.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        label = "Ukończone seriale",
                        value = stats.completedShowsCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "categories_breakdown") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Podział obserwowanych seriali",
                        style = MaterialTheme.typography.titleMedium
                    )
                    CategoryRow("W trakcie oglądania", stats.watchingShowsCount)
                    CategoryRow("Do obejrzenia", stats.toWatchShowsCount)
                    CategoryRow("Na bieżąco (Up-to-date)", stats.upToDateShowsCount)
                    CategoryRow("Zakończone", stats.completedShowsCount)
                    CategoryRow("Odrzucone", stats.droppedShowsCount)
                }
            }
        }

        if (stats.topShowsByTime.isEmpty()) {
            item(key = "stats_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    title = "Brak danych o czasie oglądania",
                    subtitle = "Oznacz pierwsze odcinki jako obejrzane, aby zobaczyć szczegółowe statystyki seriali i gatunków."
                )
            }
        } else {
            item(key = "top_shows_header") {
                Text(
                    text = "Najwięcej czasu spędzonego przy serialach",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(
                items = stats.topShowsByTime.take(10),
                key = { "stat_show_${it.showId}" }
            ) { item ->
                val progress = if (item.totalAiredEpisodes > 0) {
                    item.watchedEpisodes.toFloat() / item.totalAiredEpisodes.toFloat()
                } else {
                    0f
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onShowClick(item.showId) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShowPosterImage(
                            url = item.posterUrl,
                            contentDescription = item.showName,
                            modifier = Modifier
                                .width(48.dp)
                                .height(68.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.showName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${ShowClassifier.formatDuration(item.watchedMinutes).toPolishText()} • ${item.watchedEpisodes} odc.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }

            if (stats.topGenres.isNotEmpty()) {
                item(key = "genres_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Ulubione gatunki",
                                style = MaterialTheme.typography.titleMedium
                            )
                            stats.topGenres.take(6).forEach { genre ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = genre.genre,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = ShowClassifier.formatDuration(genre.watchedMinutes).toPolishText(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryRow(label: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
