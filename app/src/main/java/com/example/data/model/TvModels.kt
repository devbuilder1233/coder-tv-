package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["country"]),
        Index(value = ["primaryCategory"]),
        Index(value = ["name"])
    ]
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val number: Int,
    val name: String,
    val normalizedName: String,
    val country: String,
    val countryName: String,
    val flagEmoji: String,
    val network: String,
    val primaryCategory: String,
    val categoriesCsv: String,
    val logoUrl: String?,
    val website: String?,
    val streamUrl: String,
    val streamQuality: String?,
    val streamReferrer: String?,
    val streamUserAgent: String?,
    val streamCount: Int,
    val isHttps: Boolean,
    val isCustom: Boolean = false
)

@Entity(
    tableName = "streams",
    indices = [Index(value = ["channelId"])]
)
data class StreamEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val channelId: String,
    val url: String,
    val title: String?,
    val quality: String?,
    val referrer: String?,
    val userAgent: String?,
    val isHttps: Boolean
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["channelKey", "startTimeMs", "endTimeMs"]),
        Index(value = ["endTimeMs"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelKey: String,
    val rawChannelId: String,
    val title: String,
    val description: String?,
    val category: String?,
    val startTimeMs: Long,
    val endTimeMs: Long
)

@Entity(tableName = "countries")
data class CountryEntity(
    @PrimaryKey val code: String,
    val name: String,
    val flag: String,
    val channelCount: Int
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val channelCount: Int
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val channelId: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "recents")
data class RecentEntity(
    @PrimaryKey val channelId: String,
    val watchedAtMs: Long = System.currentTimeMillis()
)

data class ChannelWithEpg(
    val channel: ChannelEntity,
    val currentProgram: EpgProgramEntity?,
    val nextProgram: EpgProgramEntity?,
    val programs: List<EpgProgramEntity>,
    val isFavorite: Boolean
)

enum class NavTab(val route: String, val label: String) {
    GUIDE("guide", "Guide"),
    CHANNELS("channels", "Channels"),
    WORLD("world", "World"),
    SAVED("saved", "Saved"),
    SETTINGS("settings", "Sync")
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

sealed interface SyncState {
    data object Idle : SyncState
    data class Syncing(val message: String, val progress: Float? = null) : SyncState
    data class Success(val message: String, val timestampMs: Long) : SyncState
    data class Error(val message: String) : SyncState
}

data class SyncStats(
    val channelCount: Int = 0,
    val streamCount: Int = 0,
    val countryCount: Int = 0,
    val epgProgramCount: Int = 0,
    val lastChannelSyncMs: Long = 0L,
    val lastEpgSyncMs: Long = 0L
)

data class EpgPreset(
    val id: String,
    val label: String,
    val regionTag: String,
    val url: String
)

object EpgPresets {
    val items = listOf(
        EpgPreset(
            id = "all",
            label = "Global Combined",
            regionTag = "ALL",
            url = "https://epgshare01.online/epgshare01/epg_ripper_ALL_SOURCES1.xml.gz"
        ),
        EpgPreset(
            id = "us",
            label = "United States",
            regionTag = "US",
            url = "https://epgshare01.online/epgshare01/epg_ripper_US1.xml.gz"
        ),
        EpgPreset(
            id = "uk",
            label = "United Kingdom",
            regionTag = "UK",
            url = "https://epgshare01.online/epgshare01/epg_ripper_UK1.xml.gz"
        ),
        EpgPreset(
            id = "ca",
            label = "Canada",
            regionTag = "CA",
            url = "https://epgshare01.online/epgshare01/epg_ripper_CA1.xml.gz"
        ),
        EpgPreset(
            id = "au",
            label = "Australia",
            regionTag = "AU",
            url = "https://epgshare01.online/epgshare01/epg_ripper_AU1.xml.gz"
        ),
        EpgPreset(
            id = "de",
            label = "Germany",
            regionTag = "DE",
            url = "https://epgshare01.online/epgshare01/epg_ripper_DE1.xml.gz"
        )
    )
}

fun normalizeChannelKey(value: String): String {
    return value
        .lowercase()
        .replace(Regex("\\([^)]*\\)"), "")
        .replace(Regex("\\b(hd|fhd|uhd|4k|sd|tv|live|global|international|int|plus|channel)\\b"), "")
        .replace(Regex("[^a-z0-9]"), "")
}

fun countryCodeToFlag(code: String): String {
    val clean = code.uppercase().trim()
    if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return "🌐"
    val first = 0x1F1E6 + (clean[0] - 'A')
    val second = 0x1F1E6 + (clean[1] - 'A')
    return String(Character.toChars(first)) + String(Character.toChars(second))
}
