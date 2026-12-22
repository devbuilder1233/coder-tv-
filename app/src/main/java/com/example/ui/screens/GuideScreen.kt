package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import com.example.R
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelWithEpg
import com.example.data.model.EpgProgramEntity
import com.example.data.model.SyncState
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.LiveBadge
import com.example.ui.components.LivePreviewPlayer
import com.example.ui.components.QualityBadge
import com.example.ui.components.formatRemaining
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.FocusBorder
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NowLineGlow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private const val WINDOW_MINUTES = 240 // 4-hour rolling EPG guide window
private val MINUTE_WIDTH_DP = 4.5.dp // 30 min = 135.dp, 4 hours = 1080.dp
private val CHANNEL_COL_WIDTH_WIDE = 216.dp
private val CHANNEL_COL_WIDTH_COMPACT = 148.dp
private val ROW_HEIGHT_DP = 72.dp

@Composable
fun GuideScreen(
    rows: List<ChannelWithEpg>,
    featuredRow: ChannelWithEpg?,
    categories: List<CategoryEntity>,
    selectedCategory: String,
    windowStartMs: Long,
    nowMs: Long,
    syncState: SyncState,
    epgSyncState: SyncState,
    totalChannelCount: Int,
    onSelectCategory: (String) -> Unit,
    onFocusChannel: (String) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSyncNow: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timelineScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val totalTimelineWidth: Dp = (WINDOW_MINUTES * MINUTE_WIDTH_DP)
    val nowOffsetMinutes = ((nowMs - windowStartMs) / 60_000f).coerceIn(0f, WINDOW_MINUTES.toFloat())
    val nowLineOffsetDp: Dp = (nowOffsetMinutes * MINUTE_WIDTH_DP)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val isWide = maxWidth >= 600.dp
        val channelColWidth = if (isWide) CHANNEL_COL_WIDTH_WIDE else CHANNEL_COL_WIDTH_COMPACT

        Column(modifier = Modifier.fillMaxSize()) {
            // Hero Banner Preview for the currently highlighted channel
            GuideHeroBanner(
                featuredRow = featuredRow,
                nowMs = nowMs,
                isWide = isWide,
                syncState = syncState,
                epgSyncState = epgSyncState,
                onPlay = { featuredRow?.channel?.let(onPlayChannel) },
                onToggleFavorite = { featuredRow?.channel?.id?.let(onToggleFavorite) },
                onSyncNow = onSyncNow
            )

            // Live Category Quick-Filter Pills
            CategoryFilterStrip(
                categories = categories.take(14),
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory
            )

            // Inline sync progress bar if syncing
            AnimatedVisibility(
                visible = syncState is SyncState.Syncing || epgSyncState is SyncState.Syncing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val activeMsg = when {
                    syncState is SyncState.Syncing -> syncState.message
                    epgSyncState is SyncState.Syncing -> epgSyncState.message
                    else -> ""
                }
                val prog = (syncState as? SyncState.Syncing)?.progress
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SignalCyanContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = activeMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (prog != null) {
                            Text(
                                text = "${(prog * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    if (prog != null) {
                        LinearProgressIndicator(
                            progress = { prog.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = SignalCyan,
                            trackColor = HairlineBorder
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = SignalCyan,
                            trackColor = HairlineBorder
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                GuideEmptyState(
                    syncState = syncState,
                    onSyncNow = onSyncNow,
                    onClearFilter = { if (selectedCategory.isNotEmpty()) onSelectCategory(selectedCategory) }
                )
            } else {
                // Time Axis Header (pinned above the channel rows)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(MidnightSurface)
                        .border(width = 1.dp, color = HairlineBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .width(channelColWidth)
                            .fillMaxHeight()
                            .clickable {
                                coroutineScope.launch {
                                    val targetPx = with(density) { (nowLineOffsetDp - 36.dp).coerceAtLeast(0.dp).roundToPx() }
                                    timelineScrollState.animateScrollTo(targetPx)
                                }
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Tv,
                                    contentDescription = null,
                                    tint = SignalCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${rows.size}/$totalChannelCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "NOW",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCyan
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(timelineScrollState)
                    ) {
                        Box(modifier = Modifier.width(totalTimelineWidth).fillMaxHeight()) {
                            // Half-hour slots
                            for (slot in 0 until (WINDOW_MINUTES / 30)) {
                                val slotTimeMs = windowStartMs + (slot * 30 * 60 * 1000L)
                                val xOffset = (slot * 30) * MINUTE_WIDTH_DP
                                Box(
                                    modifier = Modifier
                                        .offset(x = xOffset)
                                        .width(30 * MINUTE_WIDTH_DP)
                                        .fillMaxHeight()
                                        .border(width = 0.5.dp, color = HairlineBorder.copy(alpha = 0.5f))
                                        .padding(start = 10.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = formatTimeShort(slotTimeMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (slot == 1) SignalCyan else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            // Glowing NOW marker triangle/pill on header
                            Box(
                                modifier = Modifier
                                    .offset(x = nowLineOffsetDp - 18.dp)
                                    .align(Alignment.BottomStart)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(SignalCyan)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "NOW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianBg
                                )
                            }
                        }
                    }
                }

                // Vertical list of synchronized EPG channel rows
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("epg_guide_list"),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(
                        items = rows,
                        key = { it.channel.id }
                    ) { row ->
                        EpgChannelRow(
                            row = row,
                            channelColWidth = channelColWidth,
                            totalTimelineWidth = totalTimelineWidth,
                            windowStartMs = windowStartMs,
                            nowMs = nowMs,
                            nowLineOffsetDp = nowLineOffsetDp,
                            isFeatured = featuredRow?.channel?.id == row.channel.id,
                            scrollState = timelineScrollState,
                            onFocus = { onFocusChannel(row.channel.id) },
                            onPlay = { onPlayChannel(row.channel) },
                            onToggleFavorite = { onToggleFavorite(row.channel.id) }
                        )
                    }
                    if (rows.size < totalChannelCount && rows.size < 2000) {
                        item(key = "load_more_guide") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    border = BorderStroke(1.dp, SignalCyan),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("guide_load_more_button")
                                ) {
                                    Text(
                                        text = "Load More Channels (+150)",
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
private fun GuideHeroBanner(
    featuredRow: ChannelWithEpg?,
    nowMs: Long,
    isWide: Boolean,
    syncState: SyncState,
    epgSyncState: SyncState,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSyncNow: () -> Unit
) {
    val bannerHeight = if (isWide) 196.dp else 172.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(bannerHeight)
            .background(ObsidianBg)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_tv_hero_backdrop),
            contentDescription = stringResource(R.string.cd_hero_backdrop),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to ObsidianBg.copy(alpha = 0.96f),
                        0.55f to ObsidianBg.copy(alpha = 0.80f),
                        1.0f to ObsidianBg.copy(alpha = 0.35f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.72f to ObsidianBg.copy(alpha = 0.72f),
                        1.0f to ObsidianBg
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Brand + live clock + sync button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveBadge()
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "WORLDCAST TV",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalCyan
                    )
                    if (isWide) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = formatTimeShort(nowMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isWide) {
                        Text(
                            text = formatTimeShort(nowMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onSyncNow,
                        enabled = syncState !is SyncState.Syncing && epgSyncState !is SyncState.Syncing,
                        modifier = Modifier.testTag("guide_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                            tint = SignalCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (featuredRow != null) {
                val ch = featuredRow.channel
                val currentProg = featuredRow.currentProgram
                val progress = if (currentProg != null && currentProg.endTimeMs > currentProg.startTimeMs) {
                    ((nowMs - currentProg.startTimeMs).toFloat() / (currentProg.endTimeMs - currentProg.startTimeMs)).coerceIn(0f, 1f)
                } else 0f
                val animatedProgress by animateFloatAsState(progress, label = "hero_epg_progress")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelLogoBox(
                            logoUrl = ch.logoUrl,
                            channelName = ch.name,
                            modifier = Modifier.size(if (isWide) 68.dp else 56.dp),
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${ch.flagEmoji} ${ch.countryName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                QualityBadge(quality = ch.streamQuality)
                            }
                            Text(
                                text = ch.name,
                                style = if (isWide) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentProg?.title ?: stringResource(R.string.epg_no_info),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (currentProg != null) SignalCyan else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (currentProg != null) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(0.85f)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { animatedProgress },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = SignalCyan,
                                        trackColor = HairlineBorder
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatRemaining(currentProg.endTimeMs, nowMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("hero_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (featuredRow.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(R.string.cd_favorite_toggle, ch.name),
                                tint = if (featuredRow.isFavorite) BroadcastAmber else TextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Button(
                            onClick = onPlay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("hero_watch_live_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.watch_live),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (isWide) {
                        Spacer(modifier = Modifier.width(16.dp))
                        LivePreviewPlayer(
                            channel = ch,
                            onExpand = onPlay,
                            modifier = Modifier
                                .height(132.dp)
                                .aspectRatio(16f / 9f)
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = "Worldwide Live TV & Guide",
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Fetching free global broadcast streams and live electronic program guides…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterStrip(
    categories: List<CategoryEntity>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "all") {
            FilterChip(
                selected = selectedCategory.isEmpty(),
                onClick = { if (selectedCategory.isNotEmpty()) onSelectCategory(selectedCategory) },
                label = {
                    Text(
                        text = "All Worldwide",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SignalCyan,
                    selectedLabelColor = ObsidianBg,
                    containerColor = CharcoalSurface,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedCategory.isEmpty(),
                    borderColor = HairlineBorder,
                    selectedBorderColor = SignalCyan
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("category_chip_all")
            )
        }
        items(items = categories, key = { it.id }) { cat ->
            val selected = selectedCategory == cat.id
            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(cat.id) },
                label = {
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelMedium
                    )
                },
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
                modifier = Modifier
                    .height(48.dp)
                    .testTag("category_chip_${cat.id}")
            )
        }
    }
}

@Composable
private fun EpgChannelRow(
    row: ChannelWithEpg,
    channelColWidth: Dp,
    totalTimelineWidth: Dp,
    windowStartMs: Long,
    nowMs: Long,
    nowLineOffsetDp: Dp,
    isFeatured: Boolean,
    scrollState: androidx.compose.foundation.ScrollState,
    onFocus: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val ch = row.channel
    var headerFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT_DP)
            .border(width = 0.5.dp, color = HairlineBorder.copy(alpha = 0.7f))
            .background(if (isFeatured) SignalCyanContainer.copy(alpha = 0.25f) else ObsidianBg)
    ) {
        // Pinned Channel Identity Column
        Row(
            modifier = Modifier
                .width(channelColWidth)
                .fillMaxHeight()
                .background(
                    when {
                        headerFocused -> ElevatedSurface
                        isFeatured -> SignalCyanContainer.copy(alpha = 0.45f)
                        else -> MidnightSurface
                    }
                )
                .border(
                    width = if (headerFocused) 2.dp else 0.5.dp,
                    color = if (headerFocused) FocusBorder else HairlineBorder
                )
                .onFocusChanged {
                    headerFocused = it.isFocused
                    if (it.isFocused) onFocus()
                }
                .focusable()
                .clickable(onClick = onPlay)
                .semantics { contentDescription = "Play ${ch.name} live" }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ch.number.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelSmall,
                color = if (isFeatured) SignalCyan else TextMuted,
                modifier = Modifier.width(24.dp),
                maxLines = 1
            )
            ChannelLogoBox(
                logoUrl = ch.logoUrl,
                channelName = ch.name,
                modifier = Modifier.size(40.dp),
                cornerRadius = 8.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ch.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ch.flagEmoji,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = ch.country,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                    if (row.isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = BroadcastAmber,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Timeline Row with Real-time NOW Line
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(totalTimelineWidth)
                    .fillMaxHeight()
            ) {
                val windowEndMs = windowStartMs + (WINDOW_MINUTES * 60 * 1000L)
                val visiblePrograms = row.programs.filter {
                    it.endTimeMs > windowStartMs && it.startTimeMs < windowEndMs
                }

                if (visiblePrograms.isEmpty()) {
                    // Clean continuous live broadcast bar when XMLTV has no guide entry for this worldwide stream
                    EpgProgramBlock(
                        title = "Live Broadcast · ${ch.primaryCategory.replaceFirstChar { it.uppercaseChar() }}",
                        subtitle = "${ch.countryName} · Streaming ${ch.streamQuality ?: "HLS"}",
                        isLive = true,
                        isMissingGuide = true,
                        modifier = Modifier
                            .offset(x = 2.dp)
                            .width(totalTimelineWidth - 4.dp)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp),
                        onFocus = onFocus,
                        onClick = onPlay
                    )
                } else {
                    visiblePrograms.forEach { prog ->
                        val clampedStart = prog.startTimeMs.coerceAtLeast(windowStartMs)
                        val clampedEnd = prog.endTimeMs.coerceAtMost(windowEndMs)
                        val startMin = ((clampedStart - windowStartMs) / 60_000f)
                        val durationMin = ((clampedEnd - clampedStart) / 60_000f).coerceAtLeast(15f)
                        val isLiveNow = nowMs in prog.startTimeMs until prog.endTimeMs

                        EpgProgramBlock(
                            title = prog.title,
                            subtitle = "${formatTimeShort(prog.startTimeMs)} – ${formatTimeShort(prog.endTimeMs)}",
                            isLive = isLiveNow,
                            isMissingGuide = false,
                            modifier = Modifier
                                .offset(x = startMin * MINUTE_WIDTH_DP)
                                .width((durationMin * MINUTE_WIDTH_DP) - 2.dp)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp, horizontal = 1.dp),
                            onFocus = onFocus,
                            onClick = onPlay
                        )
                    }
                }

                // Glowing Vertical Real-Time NOW Playhead Line
                Box(
                    modifier = Modifier
                        .offset(x = nowLineOffsetDp - 3.dp)
                        .width(7.dp)
                        .fillMaxHeight()
                        .background(NowLineGlow)
                )
                Box(
                    modifier = Modifier
                        .offset(x = nowLineOffsetDp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(SignalCyan)
                )
            }
        }
    }
}

@Composable
private fun EpgProgramBlock(
    title: String,
    subtitle: String,
    isLive: Boolean,
    isMissingGuide: Boolean,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    val bgColor = when {
        focused -> ElevatedSurface
        isLive && !isMissingGuide -> SignalCyanContainer.copy(alpha = 0.72f)
        isMissingGuide -> CharcoalSurface.copy(alpha = 0.55f)
        else -> CharcoalSurface
    }
    val borderColor = when {
        focused -> FocusBorder
        isLive && !isMissingGuide -> SignalCyan.copy(alpha = 0.65f)
        else -> HairlineBorder
    }

    Surface(
        modifier = modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .focusable()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLive && !isMissingGuide) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SignalCyan)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isMissingGuide) TextSecondary else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isLive && !isMissingGuide) SignalCyan else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GuideEmptyState(
    syncState: SyncState,
    onSyncNow: () -> Unit,
    onClearFilter: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (syncState is SyncState.Error) Icons.Rounded.WifiOff else Icons.Rounded.Tv,
                contentDescription = null,
                tint = SignalCyan,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = when (syncState) {
                    is SyncState.Syncing -> "Syncing Worldwide Channels…"
                    is SyncState.Error -> "Could Not Load Live Guide"
                    else -> "No Channels Match Filter"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = when (syncState) {
                    is SyncState.Syncing -> syncState.message
                    is SyncState.Error -> syncState.message
                    else -> "Sync the worldwide broadcast directory or switch categories to browse live channels."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (syncState !is SyncState.Syncing) {
                    Button(
                        onClick = onSyncNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("guide_empty_sync_button")
                    ) {
                        Text(stringResource(R.string.sync_now), style = MaterialTheme.typography.labelLarge)
                    }
                    if (syncState !is SyncState.Error) {
                        Button(
                            onClick = onClearFilter,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElevatedSurface,
                                contentColor = TextPrimary
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Show All", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
