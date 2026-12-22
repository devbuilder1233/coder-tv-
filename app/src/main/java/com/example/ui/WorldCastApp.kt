package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NavTab
import com.example.ui.components.PulsingLiveDot
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.CountriesScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun WorldCastApp(viewModel: TvViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val guideRows by viewModel.guideRows.collectAsStateWithLifecycle()
    val featuredRow by viewModel.featuredRow.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val countries by viewModel.countries.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
    val recentChannels by viewModel.recentChannels.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val countrySearchQuery by viewModel.countrySearchQuery.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val epgSyncState by viewModel.epgSyncState.collectAsStateWithLifecycle()
    val syncStats by viewModel.syncStats.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()
    val windowStartMs by viewModel.guideWindowStartMs.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()

    // Full-screen Media3 Live TV Player overrides the guide shell when active
    if (playerState.activeChannel != null) {
        PlayerScreen(
            playerState = playerState,
            zapChannels = guideRows.map { it.channel }.ifEmpty { filteredChannels },
            aspectMode = userPrefs.aspectMode,
            nowMs = nowMs,
            onClose = viewModel::closePlayer,
            onSelectChannel = viewModel::playChannel,
            onNextChannel = viewModel::zapNextChannel,
            onPrevChannel = viewModel::zapPreviousChannel,
            onToggleFavorite = viewModel::toggleFavorite,
            onSwitchAlternateStream = viewModel::switchToAlternateStream,
            onCycleAspectMode = viewModel::setAspectMode
        )
        return
    }

    BackHandler(enabled = selectedTab != NavTab.GUIDE) {
        viewModel.selectTab(NavTab.GUIDE)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            // Android TV / Tablet / Landscape Leanback Navigation Rail Layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MidnightSurface,
                    contentColor = TextPrimary,
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(84.dp)
                        .testTag("tv_nav_rail"),
                    header = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 12.dp, bottom = 14.dp)
                        ) {
                            PulsingLiveDot(size = 10.dp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "WC",
                                style = MaterialTheme.typography.titleMedium,
                                color = SignalCyan
                            )
                        }
                    }
                ) {
                    NavTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        NavigationRailItem(
                            selected = isSelected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon() else tab.unselectedIcon(),
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(24.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = SignalCyan,
                                selectedTextColor = SignalCyan,
                                indicatorColor = SignalCyanContainer,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag("nav_rail_${tab.route}")
                        )
                    }
                }
                VerticalDivider(color = HairlineBorder, thickness = 1.dp)
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TabContent(
                        selectedTab = selectedTab,
                        guideRows = guideRows,
                        featuredRow = featuredRow,
                        filteredChannels = filteredChannels,
                        categories = categories,
                        countries = countries,
                        favoriteIds = favoriteIds,
                        favoriteChannels = favoriteChannels,
                        recentChannels = recentChannels,
                        selectedCategory = selectedCategory,
                        selectedCountry = selectedCountry,
                        searchQuery = searchQuery,
                        countrySearchQuery = countrySearchQuery,
                        syncState = syncState,
                        epgSyncState = epgSyncState,
                        syncStats = syncStats,
                        userPrefs = userPrefs,
                        nowMs = nowMs,
                        windowStartMs = windowStartMs,
                        viewModel = viewModel
                    )
                }
            }
        } else {
            // Compact Portrait Phone Navigation Bar Layout
            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MidnightSurface,
                        contentColor = TextPrimary,
                        windowInsets = WindowInsets.navigationBars,
                        modifier = Modifier.testTag("bottom_nav_bar")
                    ) {
                        NavTab.entries.forEach { tab ->
                            val isSelected = tab == selectedTab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon() else tab.unselectedIcon(),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyanContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_bar_${tab.route}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TabContent(
                        selectedTab = selectedTab,
                        guideRows = guideRows,
                        featuredRow = featuredRow,
                        filteredChannels = filteredChannels,
                        categories = categories,
                        countries = countries,
                        favoriteIds = favoriteIds,
                        favoriteChannels = favoriteChannels,
                        recentChannels = recentChannels,
                        selectedCategory = selectedCategory,
                        selectedCountry = selectedCountry,
                        searchQuery = searchQuery,
                        countrySearchQuery = countrySearchQuery,
                        syncState = syncState,
                        epgSyncState = epgSyncState,
                        syncStats = syncStats,
                        userPrefs = userPrefs,
                        nowMs = nowMs,
                        windowStartMs = windowStartMs,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    selectedTab: NavTab,
    guideRows: List<com.example.data.model.ChannelWithEpg>,
    featuredRow: com.example.data.model.ChannelWithEpg?,
    filteredChannels: List<com.example.data.model.ChannelEntity>,
    categories: List<com.example.data.model.CategoryEntity>,
    countries: List<com.example.data.model.CountryEntity>,
    favoriteIds: Set<String>,
    favoriteChannels: List<com.example.data.model.ChannelEntity>,
    recentChannels: List<com.example.data.model.ChannelEntity>,
    selectedCategory: String,
    selectedCountry: String,
    searchQuery: String,
    countrySearchQuery: String,
    syncState: com.example.data.model.SyncState,
    epgSyncState: com.example.data.model.SyncState,
    syncStats: com.example.data.model.SyncStats,
    userPrefs: com.example.data.local.UserPrefs,
    nowMs: Long,
    windowStartMs: Long,
    viewModel: TvViewModel
) {
    when (selectedTab) {
        NavTab.GUIDE -> GuideScreen(
            rows = guideRows,
            featuredRow = featuredRow,
            categories = categories,
            selectedCategory = selectedCategory,
            windowStartMs = windowStartMs,
            nowMs = nowMs,
            syncState = syncState,
            epgSyncState = epgSyncState,
            totalChannelCount = syncStats.channelCount,
            onSelectCategory = viewModel::selectCategory,
            onFocusChannel = viewModel::focusGuideChannel,
            onPlayChannel = viewModel::playChannel,
            onToggleFavorite = viewModel::toggleFavorite,
            onSyncNow = { viewModel.syncChannels(autoTriggerEpg = true) },
            onLoadMore = viewModel::loadMoreGuideRows
        )
        NavTab.CHANNELS -> ChannelsScreen(
            channels = filteredChannels,
            categories = categories,
            favoriteIds = favoriteIds,
            selectedCategory = selectedCategory,
            selectedCountry = selectedCountry,
            searchQuery = searchQuery,
            totalChannelCount = syncStats.channelCount,
            onSearchChange = viewModel::updateSearchQuery,
            onSelectCategory = viewModel::selectCategory,
            onClearCountry = { viewModel.selectCountry("") },
            onClearAllFilters = viewModel::clearFilters,
            onPlayChannel = viewModel::playChannel,
            onToggleFavorite = viewModel::toggleFavorite,
            onLoadMore = viewModel::loadMoreChannels
        )
        NavTab.WORLD -> CountriesScreen(
            countries = countries,
            searchQuery = countrySearchQuery,
            onSearchChange = viewModel::updateCountrySearchQuery,
            onSelectCountry = viewModel::openCountryInChannels
        )
        NavTab.SAVED -> FavoritesScreen(
            favoriteChannels = favoriteChannels,
            recentChannels = recentChannels,
            favoriteIds = favoriteIds,
            onPlayChannel = viewModel::playChannel,
            onToggleFavorite = viewModel::toggleFavorite,
            onBrowseGuide = { viewModel.selectTab(NavTab.GUIDE) }
        )
        NavTab.SETTINGS -> SettingsScreen(
            stats = syncStats,
            prefs = userPrefs,
            syncState = syncState,
            epgSyncState = epgSyncState,
            onSyncChannels = { viewModel.syncChannels(autoTriggerEpg = false) },
            onSyncEpg = { url -> viewModel.syncEpg(url) },
            onImportM3u = viewModel::importCustomM3u,
            onToggleHttpsOnly = viewModel::setHttpsOnly
        )
    }
}

private fun NavTab.selectedIcon(): ImageVector = when (this) {
    NavTab.GUIDE -> Icons.Rounded.LiveTv
    NavTab.CHANNELS -> Icons.Rounded.Tv
    NavTab.WORLD -> Icons.Rounded.Public
    NavTab.SAVED -> Icons.Rounded.Star
    NavTab.SETTINGS -> Icons.Rounded.Sync
}

private fun NavTab.unselectedIcon(): ImageVector = when (this) {
    NavTab.GUIDE -> Icons.Outlined.LiveTv
    NavTab.CHANNELS -> Icons.Outlined.Tv
    NavTab.WORLD -> Icons.Outlined.Public
    NavTab.SAVED -> Icons.Outlined.StarOutline
    NavTab.SETTINGS -> Icons.Outlined.Sync
}
