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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tvtracker.app.data.remote.TvMazeShowDto
import com.tvtracker.app.domain.DiscoverCategory
import com.tvtracker.app.domain.TvMazeMapper
import com.tvtracker.app.ui.DiscoverUiState
import com.tvtracker.app.ui.components.EmptyStateCard
import com.tvtracker.app.ui.components.ShowPosterImage
import com.tvtracker.app.ui.components.StatusBadge

@Composable
fun DiscoverScreen(
    state: DiscoverUiState,
    followedShowIds: Set<Int>,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (DiscoverCategory) -> Unit,
    onToggleFollow: (Int) -> Unit,
    onShowClick: (Int) -> Unit,
    onRetryPopular: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSearchMode = state.query.isNotBlank()

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = { Text("Szukaj serialu w TVMaze (np. Breaking Bad)...") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Wyczyść")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
        )

        if (!isSearchMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiscoverCategory.entries.forEach { category ->
                    val selected = state.selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        if (isSearchMode) {
            DiscoverShowListBody(
                shows = state.searchResults,
                headerTitle = "Wyniki wyszukiwania",
                emptyTitle = "Brak wyników",
                emptySubtitle = "Nie znaleziono seriali dla zapytania „${state.query}”.",
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                followedShowIds = followedShowIds,
                followInProgressIds = state.followInProgressIds,
                onToggleFollow = onToggleFollow,
                onShowClick = onShowClick,
                onRetry = onRetryPopular
            )
        } else {
            AnimatedContent(
                targetState = state.selectedCategory,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val isForward = targetState.ordinal >= initialState.ordinal
                    val slideSpec = tween<IntOffset>(durationMillis = 260, easing = FastOutSlowInEasing)
                    (slideInHorizontally(slideSpec) { if (isForward) it else -it } +
                        fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(slideSpec) { if (isForward) -it else it } +
                                fadeOut(tween(180))
                        )
                },
                label = "discover_category_tab"
            ) { category ->
                val shows = state.categoryShows[category].orEmpty()
                DiscoverShowListBody(
                    shows = shows,
                    headerTitle = category.sectionTitle,
                    emptyTitle = "Brak seriali na liście",
                    emptySubtitle = "Spróbuj odświeżyć listę albo wybierz inną kategorię.",
                    isLoading = state.isLoading && category == state.selectedCategory,
                    errorMessage = if (category == state.selectedCategory) state.errorMessage else null,
                    followedShowIds = followedShowIds,
                    followInProgressIds = state.followInProgressIds,
                    onToggleFollow = onToggleFollow,
                    onShowClick = onShowClick,
                    onRetry = onRetryPopular
                )
            }
        }
    }
}

@Composable
private fun DiscoverShowListBody(
    shows: List<TvMazeShowDto>,
    headerTitle: String,
    emptyTitle: String,
    emptySubtitle: String,
    isLoading: Boolean,
    errorMessage: String?,
    followedShowIds: Set<Int>,
    followInProgressIds: Set<Int>,
    onToggleFollow: (Int) -> Unit,
    onShowClick: (Int) -> Unit,
    onRetry: () -> Unit
) {
    if (isLoading && shows.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else if (errorMessage != null && shows.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.Search,
            title = "Problem z połączeniem",
            subtitle = errorMessage,
            actionLabel = "Spróbuj ponownie",
            onAction = onRetry,
            modifier = Modifier.padding(top = 36.dp)
        )
    } else if (shows.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.Search,
            title = emptyTitle,
            subtitle = emptySubtitle,
            modifier = Modifier.padding(top = 36.dp)
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "discover_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
            }

            items(items = shows, key = { it.id }) { show ->
                DiscoverShowCard(
                    show = show,
                    isFollowing = show.id in followedShowIds,
                    isFollowLoading = show.id in followInProgressIds,
                    onToggleFollow = { onToggleFollow(show.id) },
                    onClick = { onShowClick(show.id) }
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DiscoverShowCard(
    show: TvMazeShowDto,
    isFollowing: Boolean,
    isFollowLoading: Boolean,
    onToggleFollow: () -> Unit,
    onClick: () -> Unit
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
                url = TvMazeMapper.normalizeImageUrl(show.image?.medium),
                contentDescription = show.name,
                modifier = Modifier
                    .width(68.dp)
                    .height(98.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    show.premiered?.take(4)?.let { year ->
                        Text(
                            text = year,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    show.rating?.average?.let { rating ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "%.1f".format(rating),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    StatusBadge(text = TvMazeMapper.translateStatus(show.status.orEmpty()))
                }

                val channelName = show.webChannel?.name ?: show.network?.name
                val genresText = show.genres.orEmpty().take(3).joinToString(", ")
                val metaLine = listOfNotNull(
                    channelName?.takeIf { it.isNotBlank() },
                    genresText.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (metaLine.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isFollowing) {
                    OutlinedButton(
                        onClick = onToggleFollow,
                        enabled = !isFollowLoading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        if (isFollowLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Obserwujesz", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    Button(
                        onClick = onToggleFollow,
                        enabled = !isFollowLoading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.height(34.dp)
                    ) {
                        if (isFollowLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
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
        }
    }
}
