package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.data.model.CountryEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.FavoriteEntity
import com.example.data.model.RecentEntity
import com.example.data.model.StreamEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TvDao {

    @Query("SELECT * FROM channels WHERE (:httpsOnly = 0 OR isHttps = 1) ORDER BY number ASC")
    fun observeChannels(httpsOnly: Boolean): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE (:httpsOnly = 0 OR isHttps = 1) ORDER BY number ASC LIMIT :limit")
    fun observeTopChannels(httpsOnly: Boolean, limit: Int): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT * FROM channels
        WHERE (:httpsOnly = 0 OR isHttps = 1)
          AND (:country = '' OR country = :country)
          AND (:category = '' OR categoriesCsv LIKE '%,' || :category || ',%')
          AND (:query = '' OR name LIKE '%' || :query || '%' OR countryName LIKE '%' || :query || '%' OR primaryCategory LIKE '%' || :query || '%')
        ORDER BY number ASC
        LIMIT :limit
        """
    )
    fun observeFilteredChannels(
        httpsOnly: Boolean,
        country: String,
        category: String,
        query: String,
        limit: Int
    ): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    suspend fun getChannelById(channelId: String): ChannelEntity?

    @Query("SELECT * FROM streams WHERE channelId = :channelId ORDER BY isHttps DESC, rowId ASC")
    suspend fun getStreamsForChannel(channelId: String): List<StreamEntity>

    @Query("SELECT * FROM countries ORDER BY channelCount DESC, name ASC")
    fun observeCountries(): Flow<List<CountryEntity>>

    @Query("SELECT * FROM categories ORDER BY channelCount DESC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT channelId FROM favorites")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN favorites f ON c.id = f.channelId
        ORDER BY f.addedAtMs DESC
        """
    )
    fun observeFavoriteChannels(): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN recents r ON c.id = r.channelId
        ORDER BY r.watchedAtMs DESC
        LIMIT 30
        """
    )
    fun observeRecentChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM epg_programs WHERE endTimeMs >= :fromMs AND startTimeMs <= :toMs ORDER BY startTimeMs ASC")
    fun observeProgramsInWindow(fromMs: Long, toMs: Long): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE channelKey IN (:keys) AND endTimeMs >= :fromMs AND startTimeMs <= :toMs ORDER BY startTimeMs ASC")
    suspend fun getProgramsForKeys(keys: List<String>, fromMs: Long, toMs: Long): List<EpgProgramEntity>

    @Query("SELECT COUNT(*) FROM channels")
    fun observeChannelCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM streams")
    fun observeStreamCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM countries")
    fun observeCountryCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM epg_programs")
    fun observeEpgProgramCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM channels")
    suspend fun getChannelCount(): Int

    @Query("SELECT id, normalizedName FROM channels")
    suspend fun getAllChannelMatchKeys(): List<ChannelMatchKey>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStreams(streams: List<StreamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCountries(countries: List<CountryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM channels WHERE isCustom = 0")
    suspend fun clearRemoteChannels()

    @Query("DELETE FROM streams WHERE channelId NOT IN (SELECT id FROM channels WHERE isCustom = 1)")
    suspend fun clearRemoteStreams()

    @Query("DELETE FROM countries")
    suspend fun clearCountries()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM epg_programs")
    suspend fun clearPrograms()

    @Query("DELETE FROM epg_programs WHERE endTimeMs < :olderThanMs")
    suspend fun pruneExpiredPrograms(olderThanMs: Long)

    @Transaction
    suspend fun replaceCatalog(
        channels: List<ChannelEntity>,
        streams: List<StreamEntity>,
        countries: List<CountryEntity>,
        categories: List<CategoryEntity>
    ) {
        clearRemoteStreams()
        clearRemoteChannels()
        clearCountries()
        clearCategories()
        insertCountries(countries)
        insertCategories(categories)
        channels.chunked(500).forEach { insertChannels(it) }
        streams.chunked(500).forEach { insertStreams(it) }
    }

    @Transaction
    suspend fun replacePrograms(programs: List<EpgProgramEntity>) {
        clearPrograms()
        programs.chunked(500).forEach { insertPrograms(it) }
    }

    @Transaction
    suspend fun addCustomChannels(
        channels: List<ChannelEntity>,
        streams: List<StreamEntity>
    ) {
        channels.chunked(500).forEach { insertChannels(it) }
        streams.chunked(500).forEach { insertStreams(it) }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE channelId = :channelId")
    suspend fun removeFavorite(channelId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE channelId = :channelId)")
    suspend fun isFavorite(channelId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(recent: RecentEntity)
}

data class ChannelMatchKey(
    val id: String,
    val normalizedName: String
)
