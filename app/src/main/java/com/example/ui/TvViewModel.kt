package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TvRepository
import com.example.data.local.PreferencesManager
import com.example.data.local.TvDatabase
import com.example.data.local.UserPrefs
import com.example.data.model.AspectMode
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelWithEpg
import com.example.data.model.CountryEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.NavTab
import com.example.data.model.StreamEntity
import com.example.data.model.SyncState
import com.example.data.model.SyncStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.floor

data class PlayerState(
    val activeChannel: ChannelEntity? = null,
    val streams: List<StreamEntity> = emptyList(),
    val activeStreamIndex: Int = 0,
    val currentProgram: EpgProgramEntity? = null,
    val nextProgram: EpgProgramEntity? = null,
    val isFavorite: Boolean = false
) {
    val activeStreamUrl: String?
        get() = streams.getOrNull(activeStreamIndex)?.url ?: activeChannel?.streamUrl

    val activeStream: StreamEntity?
        get() = streams.getOrNull(activeStreamIndex)
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TvRepository(
        dao = TvDatabase.getInstance(application).tvDao(),
        prefsManager = PreferencesManager(application)
    )

    private val _selectedTab = MutableStateFlow(NavTab.GUIDE)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _selectedCategory = MutableStateFlow("")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedCountry = MutableStateFlow("")
    val selectedCountry: StateFlow<String> = _selectedCountry.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _countrySearchQuery = MutableStateFlow("")
    val countrySearchQuery: StateFlow<String> = _countrySearchQuery.asStateFlow()

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _epgSyncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val epgSyncState: StateFlow<SyncState> = _epgSyncState.asStateFlow()

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _channelLimit = MutableStateFlow(400)
    val channelLimit: StateFlow<Int> = _channelLimit.asStateFlow()

    private val _guideLimit = MutableStateFlow(150)
    val guideLimit: StateFlow<Int> = _guideLimit.asStateFlow()

    private val _featuredChannelId = MutableStateFlow<String?>(null)

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    val userPrefs: StateFlow<UserPrefs> = repository.userPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefs())

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val countries: StateFlow<List<CountryEntity>> = combine(
        repository.countries,
        _countrySearchQuery.debounce(150).distinctUntilChanged()
    ) { list, query ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) list
        else list.filter {
            it.name.contains(trimmed, ignoreCase = true) ||
                it.code.contains(trimmed, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncStats: StateFlow<SyncStats> = combine(
        repository.syncCounts,
        repository.epgProgramCount,
        userPrefs
    ) { (channels, streams, countries), epgCount, prefs ->
        SyncStats(
            channelCount = channels,
            streamCount = streams,
            countryCount = countries,
            epgProgramCount = epgCount,
            lastChannelSyncMs = prefs.lastChannelSyncMs,
            lastEpgSyncMs = prefs.lastEpgSyncMs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncStats())

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteIds
        .combine(_nowMs) { ids, _ -> ids.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val favoriteChannels: StateFlow<List<ChannelEntity>> = repository.favoriteChannels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentChannels: StateFlow<List<ChannelEntity>> = repository.recentChannels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val debouncedQuery = _searchQuery.debounce(180).distinctUntilChanged()

    private val filteredChannelsFlow = combine(
        userPrefs,
        _selectedCountry,
        _selectedCategory,
        debouncedQuery,
        _channelLimit
    ) { prefs, country, category, query, limit ->
        FilterParams(prefs.httpsOnly, country, category, query, limit)
    }.flatMapLatest { params ->
        repository.observeFilteredChannels(
            httpsOnly = params.httpsOnly,
            country = params.country,
            category = params.category,
            query = params.query,
            limit = params.limit
        )
    }

    val filteredChannels: StateFlow<List<ChannelEntity>> = filteredChannelsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Rolling 4-hour window aligned to the previous 30-minute mark
    val guideWindowStartMs: StateFlow<Long> = _nowMs
        .combine(_selectedTab) { now, _ ->
            val halfHour = 30 * 60 * 1000L
            (floor(now.toDouble() / halfHour).toLong() * halfHour) - halfHour
        }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ((System.currentTimeMillis() / (30 * 60 * 1000L)) * (30 * 60 * 1000L)) - (30 * 60 * 1000L)
        )

    private val epgProgramsFlow = guideWindowStartMs.flatMapLatest { startMs ->
        repository.observeGuidePrograms(startMs, startMs + (5 * 60 * 60 * 1000L))
    }

    val guideRows: StateFlow<List<ChannelWithEpg>> = combine(
        filteredChannelsFlow,
        epgProgramsFlow,
        repository.favoriteIds,
        _nowMs,
        _guideLimit
    ) { channels, programs, favIds, now, guideLimit ->
        val favSet = favIds.toSet()
        val programsByKey = programs.groupBy { it.channelKey }

        channels.take(guideLimit).map { channel ->
            val matched = programsByKey[channel.normalizedName]
                ?: programsByKey[channel.id.substringBefore('.').lowercase()]
                ?: emptyList()
            val current = matched.firstOrNull { now in it.startTimeMs until it.endTimeMs }
            val next = matched.firstOrNull { it.startTimeMs >= (current?.endTimeMs ?: now) }
            ChannelWithEpg(
                channel = channel,
                currentProgram = current,
                nextProgram = next,
                programs = matched,
                isFavorite = channel.id in favSet
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val featuredRow: StateFlow<ChannelWithEpg?> = combine(
        guideRows,
        _featuredChannelId
    ) { rows, selectedId ->
        rows.firstOrNull { it.channel.id == selectedId } ?: rows.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        startRealtimeClock()
        bootstrapInitialData()
        observeFavoriteSyncForPlayer()
    }

    private fun startRealtimeClock() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                _nowMs.value = System.currentTimeMillis()
            }
        }
    }

    private fun observeFavoriteSyncForPlayer() {
        viewModelScope.launch {
            repository.favoriteIds.collect { ids ->
                val current = _playerState.value
                val active = current.activeChannel ?: return@collect
                val isFav = active.id in ids
                if (current.isFavorite != isFav) {
                    _playerState.value = current.copy(isFavorite = isFav)
                }
            }
        }
    }

    private fun bootstrapInitialData() {
        viewModelScope.launch {
            val cachedCount = repository.getCachedChannelCount()
            if (cachedCount == 0) {
                repository.seedStarterChannelsIfEmpty()
            }
            val prefs = repository.getUserPrefsSnapshot()
            val staleThresholdMs = 12 * 60 * 60 * 1000L
            val afterSeedCount = repository.getCachedChannelCount()
            val needsFullCatalog = afterSeedCount <= 20 ||
                prefs.lastChannelSyncMs == 0L ||
                (System.currentTimeMillis() - prefs.lastChannelSyncMs) > staleThresholdMs
            if (needsFullCatalog) {
                syncChannels(autoTriggerEpg = true)
            } else {
                repository.pruneExpiredEpg()
            }
        }
    }

    fun loadMoreChannels() {
        _channelLimit.value = (_channelLimit.value + 400).coerceAtMost(6000)
    }

    fun loadMoreGuideRows() {
        val next = (_guideLimit.value + 150).coerceAtMost(2000)
        _guideLimit.value = next
        if (next > _channelLimit.value) {
            _channelLimit.value = next.coerceAtMost(6000)
        }
    }

    fun selectTab(tab: NavTab) {
        _selectedTab.value = tab
    }

    fun selectCategory(categoryId: String) {
        _selectedCategory.value = if (_selectedCategory.value == categoryId) "" else categoryId
    }

    fun selectCountry(countryCode: String) {
        _selectedCountry.value = countryCode
    }

    fun openCountryInChannels(countryCode: String) {
        _selectedCountry.value = countryCode
        _selectedCategory.value = ""
        _searchQuery.value = ""
        _selectedTab.value = NavTab.CHANNELS
    }

    fun clearFilters() {
        _selectedCountry.value = ""
        _selectedCategory.value = ""
        _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateCountrySearchQuery(query: String) {
        _countrySearchQuery.value = query
    }

    fun focusGuideChannel(channelId: String) {
        _featuredChannelId.value = channelId
    }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch {
            repository.toggleFavorite(channelId)
        }
    }

    fun setHttpsOnly(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHttpsOnly(enabled)
        }
    }

    fun setAspectMode(mode: AspectMode) {
        viewModelScope.launch {
            repository.setAspectMode(mode)
        }
    }

    fun syncChannels(autoTriggerEpg: Boolean = false) {
        if (_syncState.value is SyncState.Syncing) return
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing("Connecting to worldwide broadcast index…", 0.05f)
            try {
                val count = repository.syncCatalog { message, progress ->
                    _syncState.value = SyncState.Syncing(message, progress)
                }
                _syncState.value = SyncState.Success(
                    message = "Synced $count live channels worldwide",
                    timestampMs = System.currentTimeMillis()
                )
                if (autoTriggerEpg) {
                    syncEpg(urlOverride = "https://epgshare01.online/epgshare01/epg_ripper_US1.xml.gz")
                }
            } catch (e: Exception) {
                _syncState.value = SyncState.Error(
                    e.message ?: "Unable to reach worldwide channel directory."
                )
            }
        }
    }

    fun syncEpg(urlOverride: String? = null) {
        if (_epgSyncState.value is SyncState.Syncing) return
        viewModelScope.launch {
            _epgSyncState.value = SyncState.Syncing("Preparing electronic program guide…")
            try {
                val count = repository.syncEpg(urlOverride) { msg ->
                    _epgSyncState.value = SyncState.Syncing(msg)
                }
                _epgSyncState.value = SyncState.Success(
                    message = if (count > 0) "Loaded $count live guide entries" else "Guide synced (no matching IDs in feed)",
                    timestampMs = System.currentTimeMillis()
                )
            } catch (e: Exception) {
                _epgSyncState.value = SyncState.Error(
                    e.message ?: "Could not load XMLTV EPG feed."
                )
            }
        }
    }

    fun importCustomM3u(url: String) {
        if (_syncState.value is SyncState.Syncing) return
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing("Importing custom M3U playlist…", 0.5f)
            try {
                val count = repository.importCustomM3u(url)
                _syncState.value = SyncState.Success(
                    message = "Added $count streams from custom playlist",
                    timestampMs = System.currentTimeMillis()
                )
            } catch (e: Exception) {
                _syncState.value = SyncState.Error(
                    e.message ?: "Failed to parse M3U playlist URL."
                )
            }
        }
    }

    fun playChannel(channel: ChannelEntity) {
        viewModelScope.launch {
            val streams = repository.getStreamsForChannel(channel.id)
            val row = guideRows.value.firstOrNull { it.channel.id == channel.id }
            val isFav = channel.id in favoriteIds.value
            _playerState.value = PlayerState(
                activeChannel = channel,
                streams = streams,
                activeStreamIndex = 0,
                currentProgram = row?.currentProgram,
                nextProgram = row?.nextProgram,
                isFavorite = isFav
            )
            repository.markWatched(channel.id)
        }
    }

    fun closePlayer() {
        _playerState.value = PlayerState()
    }

    fun switchToAlternateStream(): Boolean {
        val current = _playerState.value
        if (current.streams.size <= 1) return false
        val nextIndex = (current.activeStreamIndex + 1) % current.streams.size
        _playerState.value = current.copy(activeStreamIndex = nextIndex)
        return true
    }

    fun zapNextChannel() {
        val active = _playerState.value.activeChannel ?: return
        val list = activeZapList()
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == active.id }
        val next = if (idx < 0 || idx + 1 >= list.size) list.first() else list[idx + 1]
        playChannel(next)
    }

    fun zapPreviousChannel() {
        val active = _playerState.value.activeChannel ?: return
        val list = activeZapList()
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == active.id }
        val prev = if (idx <= 0) list.last() else list[idx - 1]
        playChannel(prev)
    }

    private fun activeZapList(): List<ChannelEntity> {
        val guideList = guideRows.value.map { it.channel }
        if (guideList.isNotEmpty()) return guideList
        return filteredChannels.value
    }

    private data class FilterParams(
        val httpsOnly: Boolean,
        val country: String,
        val category: String,
        val query: String,
        val limit: Int
    )
}
