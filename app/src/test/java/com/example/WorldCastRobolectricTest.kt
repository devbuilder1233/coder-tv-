package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TvDatabase
import com.example.data.model.FavoriteEntity
import com.example.data.model.RecentEntity
import com.example.data.model.StarterChannels
import com.example.data.model.countryCodeToFlag
import com.example.data.model.normalizeChannelKey
import com.example.data.remote.IptvApiClient
import com.example.data.remote.XmltvParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.StringReader

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorldCastRobolectricTest {

    @Test
    fun `app name matches WorldCast TV`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("WorldCast TV", context.getString(R.string.app_name))
    }

    @Test
    fun `starter channels are valid unique HTTPS HLS streams`() {
        val seed = StarterChannels.buildSeedData()
        assertTrue("Expected at least 10 starter channels", seed.channels.size >= 10)
        assertEquals(seed.channels.size, seed.channels.map { it.id }.toSet().size)
        seed.channels.forEach { channel ->
            assertTrue("Channel ${channel.id} must be HTTPS", channel.streamUrl.startsWith("https://"))
            assertTrue("Channel ${channel.id} must be m3u8", channel.streamUrl.contains(".m3u8"))
            assertTrue("Channel ${channel.id} must have normalized key", channel.normalizedName.isNotBlank())
        }
        assertTrue("Expected multiple failover streams", seed.streams.size > seed.channels.size)
    }

    @Test
    fun `M3U parser handles HTTP and HTTPS entries with metadata`() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="NewsOne.us" tvg-logo="https://example.com/logo.png" group-title="News",News One HD
            https://example.com/live/newsone.m3u8
            #EXTINF:-1 tvg-id="SportTwo.uk" group-title="Sports",Sport Two
            http://example.org/live/sporttwo.m3u8
            # comment line to ignore
        """.trimIndent()

        val client = IptvApiClient()
        val (channels, streams) = client.parseM3uReader(BufferedReader(StringReader(sampleM3u)))

        assertEquals(2, channels.size)
        assertEquals(2, streams.size)

        assertEquals("NewsOne.us", channels[0].id)
        assertEquals("News One HD", channels[0].name)
        assertEquals("news", channels[0].primaryCategory)
        assertEquals("https://example.com/logo.png", channels[0].logoUrl)
        assertTrue(channels[0].isHttps)

        assertEquals("SportTwo.uk", channels[1].id)
        assertEquals("sports", channels[1].primaryCategory)
        assertFalse(channels[1].isHttps)
    }

    @Test
    fun `XMLTV timestamp parser parses timezone and naive UTC timestamps`() {
        val withOffset = XmltvParser.parseXmltvTimestamp("20261222120000 +0000")
        val shiftedOffset = XmltvParser.parseXmltvTimestamp("20261222140000 +0200")
        val naiveUtc = XmltvParser.parseXmltvTimestamp("20261222120000")

        assertTrue(withOffset > 0L)
        assertEquals(withOffset, shiftedOffset)
        assertEquals(withOffset, naiveUtc)
        assertEquals(0L, XmltvParser.parseXmltvTimestamp("invalid"))
    }

    @Test
    fun `channel normalization and flag helpers work properly`() {
        assertEquals("france24", normalizeChannelKey("France 24 (English) HD"))
        assertEquals("dw", normalizeChannelKey("DW Global TV Live"))
        assertEquals("\uD83C\uDDFA\uD83C\uDDF8", countryCodeToFlag("us"))
        assertEquals("\uD83C\uDDEF\uD83C\uDDF5", countryCodeToFlag("JP"))
        assertEquals("\uD83C\uDF10", countryCodeToFlag("INT"))
    }

    @Test
    fun `Room catalog seed favorites and filtering round trip`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TvDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.tvDao()
            val seed = StarterChannels.buildSeedData()
            dao.replaceCatalog(seed.channels, seed.streams, seed.countries, seed.categories)

            assertEquals(seed.channels.size, dao.getChannelCount())

            val newsOnly = dao.observeFilteredChannels(
                httpsOnly = true,
                country = "",
                category = "news",
                query = "",
                limit = 100
            ).first()
            assertTrue(newsOnly.isNotEmpty())
            assertTrue(newsOnly.all { it.primaryCategory == "news" })

            val targetId = seed.channels.first().id
            dao.addFavorite(FavoriteEntity(targetId))
            assertTrue(dao.isFavorite(targetId))
            assertEquals(1, dao.observeFavoriteChannels().first().size)

            dao.upsertRecent(RecentEntity(targetId))
            assertEquals(1, dao.observeRecentChannels().first().size)
        } finally {
            db.close()
        }
    }
}
