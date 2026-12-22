package com.example.data.model

/**
 * Verified public free-to-air international HLS broadcast streams seeded immediately
 * on first launch so users can start watching live TV before the full iptv-org
 * catalog finishes downloading over Wi-Fi/cellular.
 */
object StarterChannels {

    private data class SeedChannel(
        val id: String,
        val name: String,
        val country: String,
        val countryName: String,
        val category: String,
        val network: String,
        val urls: List<String>,
        val quality: String,
        val referrer: String? = null
    )

    private val seeds = listOf(
        SeedChannel(
            id = "DWEnglish.de",
            name = "DW English",
            country = "DE",
            countryName = "Germany",
            category = "news",
            network = "Deutsche Welle",
            urls = listOf(
                "https://dwamdstream107.akamaized.net/hls/live/2017968/dwstream107/stream05/streamPlaylist.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "France24English.fr",
            name = "France 24 English",
            country = "FR",
            countryName = "France",
            category = "news",
            network = "France Médias Monde",
            urls = listOf(
                "https://live.france24.com/hls/live/2037218/F24_EN_HI_HLS/master_5000.m3u8",
                "https://amg00106-france24-france24-samsunguk-qvpp8.amagi.tv/playlist/amg00106-france24-france24-samsunguk/playlist.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "NHKWorldJapan.jp",
            name = "NHK World-Japan",
            country = "JP",
            countryName = "Japan",
            category = "news",
            network = "NHK",
            urls = listOf(
                "https://master.nhkworld.jp/nhkworld-tv/playlist/live.m3u8",
                "https://media-tyo.hls.nhkworld.jp/hls/w/live/master.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "AlJazeeraEnglish.qa",
            name = "Al Jazeera English",
            country = "QA",
            countryName = "Qatar",
            category = "news",
            network = "Al Jazeera Media Network",
            urls = listOf(
                "https://live-hls-web-aje.getaj.net/AJE/index.m3u8"
            ),
            quality = "1080p",
            referrer = "https://www.aljazeera.com/"
        ),
        SeedChannel(
            id = "NASATV.us",
            name = "NASA TV Public",
            country = "US",
            countryName = "United States",
            category = "science",
            network = "NASA",
            urls = listOf(
                "https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master_2000.m3u8"
            ),
            quality = "720p"
        ),
        SeedChannel(
            id = "BloombergTV.us",
            name = "Bloomberg TV",
            country = "US",
            countryName = "United States",
            category = "business",
            network = "Bloomberg",
            urls = listOf(
                "https://www.bloomberg.com/media-manifest/streams/phoenix-us.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "RedBullTV.at",
            name = "Red Bull TV",
            country = "AT",
            countryName = "Austria",
            category = "sports",
            network = "Red Bull Media House",
            urls = listOf(
                "https://769a97d9.wurl.com/master/f36d25e7e52f1ba8d7e56eb859c636563214f541/UmFrd_VlbFlTVi1ldV9SZWRCdWxsVl9ITFM/playlist.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "DWDeutsch.de",
            name = "DW Deutsch",
            country = "DE",
            countryName = "Germany",
            category = "news",
            network = "Deutsche Welle",
            urls = listOf(
                "https://dwamdstream111.akamaized.net/hls/live/2017972/dwstream111/stream05/streamPlaylist.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "DWDeutschPlus.de",
            name = "DW Deutsch+",
            country = "DE",
            countryName = "Germany",
            category = "general",
            network = "Deutsche Welle",
            urls = listOf(
                "https://dwamdstream110.akamaized.net/hls/live/2017971/dwstream110/stream05/streamPlaylist.m3u8"
            ),
            quality = "1080p"
        ),
        SeedChannel(
            id = "DWEspanol.de",
            name = "DW Español",
            country = "DE",
            countryName = "Germany",
            category = "news",
            network = "Deutsche Welle",
            urls = listOf(
                "https://dwamdstream109.akamaized.net/hls/live/2017970/dwstream109/stream05/streamPlaylist.m3u8"
            ),
            quality = "1080p"
        )
    )

    fun buildSeedData(): SeedPayload {
        val channels = ArrayList<ChannelEntity>(seeds.size)
        val streams = ArrayList<StreamEntity>(seeds.size * 2)
        val countryCounts = HashMap<String, Pair<String, Int>>()
        val catCounts = HashMap<String, Int>()

        seeds.forEachIndexed { index, seed ->
            channels.add(
                ChannelEntity(
                    id = seed.id,
                    number = index + 1,
                    name = seed.name,
                    normalizedName = normalizeChannelKey(seed.name),
                    country = seed.country,
                    countryName = seed.countryName,
                    flagEmoji = countryCodeToFlag(seed.country),
                    network = seed.network,
                    primaryCategory = seed.category,
                    categoriesCsv = ",${seed.category},",
                    logoUrl = null,
                    website = null,
                    streamUrl = seed.urls.first(),
                    streamQuality = seed.quality,
                    streamReferrer = seed.referrer,
                    streamUserAgent = null,
                    streamCount = seed.urls.size,
                    isHttps = true,
                    isCustom = false
                )
            )
            seed.urls.forEach { url ->
                streams.add(
                    StreamEntity(
                        channelId = seed.id,
                        url = url,
                        title = seed.name,
                        quality = seed.quality,
                        referrer = seed.referrer,
                        userAgent = null,
                        isHttps = url.startsWith("https://", ignoreCase = true)
                    )
                )
            }
            val prevCountry = countryCounts[seed.country]
            countryCounts[seed.country] = seed.countryName to ((prevCountry?.second ?: 0) + 1)
            catCounts[seed.category] = (catCounts[seed.category] ?: 0) + 1
        }

        val countries = countryCounts.map { (code, pair) ->
            CountryEntity(
                code = code,
                name = pair.first,
                flag = countryCodeToFlag(code),
                channelCount = pair.second
            )
        }.sortedByDescending { it.channelCount }

        val categories = catCounts.map { (id, count) ->
            CategoryEntity(
                id = id,
                name = id.replaceFirstChar { it.uppercaseChar() },
                channelCount = count
            )
        }.sortedByDescending { it.channelCount }

        return SeedPayload(channels, streams, countries, categories)
    }

    data class SeedPayload(
        val channels: List<ChannelEntity>,
        val streams: List<StreamEntity>,
        val countries: List<CountryEntity>,
        val categories: List<CategoryEntity>
    )
}
