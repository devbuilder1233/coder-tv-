package com.example.data

import com.example.data.local.PreferencesManager
import com.example.data.local.TvDao
import com.example.data.local.UserPrefs
import com.example.data.model.AspectMode
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.data.model.CountryEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.FavoriteEntity
import com.example.data.model.RecentEntity
import com.example.data.model.StreamEntity
import com.example.data.remote.IptvApiClient
import com.example.data.remote.XmltvParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class TvRepository(
    private val dao: TvDao,
    private val prefsManager: PreferencesManager,
    private val apiClient: IptvApiClient = IptvApiClient(),
    private val xmltvParser: XmltvParser = XmltvParser()
) {
    val userPrefs: Flow<UserPrefs> = prefsManager.prefsFlow

    val countries: Flow<List<CountryEntity>> = dao.observeCountries()
    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()
    val favoriteIds: Flow<List<String>> = dao.observeFavoriteIds()
    val favoriteChannels: Flow<List<ChannelEntity>> = dao.observeFavoriteChannels()
    val recentChannels: Flow<List<ChannelEntity>> = dao.observeRecentChannels()

    val syncCounts: Flow<Triple<Int, Int, Int>> = combine(
        dao.observeChannelCount(),
        dao.observeStreamCount(),
        dao.observeCountryCount()
    ) { channels, streams, countries -> Triple(channels, streams, countries) }

    val epgProgramCount: Flow<Int> = dao.observeEpgProgramCount()

    fun observeFilteredChannels(
        httpsOnly: Boolean,
        country: String,
        category: String,
        query: String,
        limit: Int = 250
    ): Flow<List<ChannelEntity>> = dao.observeFilteredChannels(
        httpsOnly = httpsOnly,
        country = country,
        category = category,
        query = query.trim(),
        limit = limit
    )

    fun observeGuidePrograms(fromMs: Long, toMs: Long): Flow<List<EpgProgramEntity>> {
        return dao.observeProgramsInWindow(fromMs, toMs)
    }

    suspend fun getCachedChannelCount(): Int = dao.getChannelCount()

    suspend fun getUserPrefsSnapshot(): UserPrefs = prefsManager.prefsFlow.first()

    suspend fun seedStarterChannelsIfEmpty() {
        if (dao.getChannelCount() > 0) return
        val seed = com.example.data.model.StarterChannels.buildSeedData()
        dao.replaceCatalog(
            channels = seed.channels,
            streams = seed.streams,
            countries = seed.countries,
            categories = seed.categories
        )
    }

    suspend fun getChannelById(id: String): ChannelEntity? = dao.getChannelById(id)

    suspend fun getStreamsForChannel(channelId: String): List<StreamEntity> {
        return dao.getStreamsForChannel(channelId)
    }

    suspend fun toggleFavorite(channelId: String): Boolean {
        return if (dao.isFavorite(channelId)) {
            dao.removeFavorite(channelId)
            false
        } else {
            dao.addFavorite(FavoriteEntity(channelId = channelId))
            true
        }
    }

    suspend fun markWatched(channelId: String) {
        dao.upsertRecent(RecentEntity(channelId = channelId, watchedAtMs = System.currentTimeMillis()))
    }

    suspend fun syncCatalog(onProgress: (String, Float) -> Unit): Int {
        val payload = apiClient.fetchWorldwideCatalog(onProgress)
        dao.replaceCatalog(
            channels = payload.channels,
            streams = payload.streams,
            countries = payload.countries,
            categories = payload.categories
        )
        prefsManager.setLastChannelSyncMs(System.currentTimeMillis())
        return payload.channels.size
    }

    suspend fun syncEpg(
        urlOverride: String? = null,
        onProgress: (String) -> Unit
    ): Int {
        val prefs = prefsManager.prefsFlow.first()
        val url = (urlOverride ?: prefs.epgUrl).trim()
        if (url.isBlank()) throw IllegalArgumentException("Please enter a valid XMLTV EPG URL.")

        val keys = dao.getAllChannelMatchKeys()
            .flatMap { listOf(it.normalizedName, it.id.substringBefore('.').lowercase()) }
            .filter { it.isNotEmpty() }
            .toSet()

        if (keys.isEmpty()) {
            throw IllegalStateException("Sync channels first before downloading the EPG guide.")
        }

        val programs = xmltvParser.fetchAndParseEpg(url, keys, onProgress)
        dao.replacePrograms(programs)
        prefsManager.setLastEpgSyncMs(System.currentTimeMillis())
        if (urlOverride != null) {
            prefsManager.setEpgUrl(url)
        }
        return programs.size
    }

    suspend fun importCustomM3u(url: String): Int {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) && !cleanUrl.startsWith("http://", ignoreCase = true)) {
            throw IllegalArgumentException("Enter a valid https:// M3U playlist URL.")
        }
        val (channels, streams) = apiClient.fetchCustomM3uPlaylist(cleanUrl)
        if (channels.isEmpty()) {
            throw IllegalStateException("No playable live streams found in this playlist.")
        }
        dao.addCustomChannels(channels, streams)
        prefsManager.setCustomM3uUrl(cleanUrl)
        return channels.size
    }

    suspend fun pruneExpiredEpg() {
        val cutoff = System.currentTimeMillis() - (2 * 60 * 60 * 1000L)
        dao.pruneExpiredPrograms(cutoff)
    }

    suspend fun setHttpsOnly(enabled: Boolean) = prefsManager.setHttpsOnly(enabled)
    suspend fun setEpgUrl(url: String) = prefsManager.setEpgUrl(url)
    suspend fun setAspectMode(mode: AspectMode) = prefsManager.setAspectMode(mode)
}
