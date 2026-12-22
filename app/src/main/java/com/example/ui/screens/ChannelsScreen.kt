package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.LiveBadge
import com.example.ui.components.QualityBadge
import com.example.ui.components.TvFocusableCard
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ChannelsScreen(
    channels: List<ChannelEntity>,
    categories: List<CategoryEntity>,
    favoriteIds: Set<String>,
    selectedCategory: String,
    selectedCountry: String,
    searchQuery: String,
    totalChannelCount: Int,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onClearCountry: () -> Unit,
    onClearAllFilters: () -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val columns = when {
            maxWidth >= 960.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Header & live search input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightSurface)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Worldwide Channels",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${channels.size} / $totalChannelCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalCyan
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = SignalCyan
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    tint = TextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedContainerColor = CharcoalSurface,
                        unfocusedContainerColor = CharcoalSurface,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = SignalCyan
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("channels_search_input")
                )
            }

            // Active country chip & category chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedCountry.isNotEmpty()) {
                    item(key = "active_country") {
                        InputChip(
                            selected = true,
                            onClick = onClearCountry,
                            label = {
                                Text(
                                    text = "Country: $selectedCountry",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear country filter",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = InputChipDefaults.inputChipColors(
                                selectedContainerColor = SignalCyanContainer,
                                selectedLabelColor = SignalCyan,
                                selectedTrailingIconColor = SignalCyan
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                items(items = categories.take(15), key = { it.id }) { cat ->
                    val selected = selectedCategory == cat.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat.id) },
                        label = { Text(cat.name, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCyan,
                            selectedLabelColor = ObsidianBg,
                            containerColor = CharcoalSurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = SignalCyan
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            if (channels.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "No matching channels found",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        if (selectedCategory.isNotEmpty() || selectedCountry.isNotEmpty() || searchQuery.isNotEmpty()) {
                            androidx.compose.material3.TextButton(onClick = onClearAllFilters) {
                                Text("Clear Filters", color = SignalCyan)
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("channels_grid"),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = channels, key = { it.id }) { channel ->
                        ChannelGridCard(
                            channel = channel,
                            isFavorite = channel.id in favoriteIds,
                            onPlay = { onPlayChannel(channel) },
                            onToggleFavorite = { onToggleFavorite(channel.id) }
                        )
                    }
                    if (selectedCountry.isEmpty() && selectedCategory.isEmpty() && searchQuery.isEmpty() && channels.size < totalChannelCount) {
                        item(
                            key = "load_more_channels",
                            span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = onLoadMore,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, SignalCyan),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("channels_load_more_button")
                                ) {
                                    Text(
                                        text = "Load More Channels (+400)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SignalCyan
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
fun ChannelGridCard(
    channel: ChannelEntity,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvFocusableCard(
        onClick = onPlay,
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .testTag("channel_card_${channel.id}")
    ) { isFocused ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ChannelLogoBox(
                    logoUrl = channel.logoUrl,
                    channelName = channel.name,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 10.dp
                )
                IconButton(
                    onClick = onToggleFavorite
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(R.string.cd_favorite_toggle, channel.name),
                        tint = if (isFavorite) BroadcastAmber else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${channel.flagEmoji} ${channel.countryName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    if (isFocused) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = SignalCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        QualityBadge(quality = channel.streamQuality)
                    }
                }
            }
        }
    }
}
