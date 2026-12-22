package com.example.data.remote

import android.util.JsonReader
import android.util.JsonToken
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.data.model.CountryEntity
import com.example.data.model.StreamEntity
import com.example.data.model.countryCodeToFlag
import com.example.data.model.normalizeChannelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class CatalogPayload(
    val channels: List<ChannelEntity>,
    val streams: List<StreamEntity>,
    val countries: List<CountryEntity>,
    val categories: List<CategoryEntity>
)

private data class RawChannelMeta(
    val id: String,
    val name: String,
    val country: String,
    val network: String,
    val categories: List<String>,
    val isNsfw: Boolean,
    val closed: Boolean,
    val website: String?
)

private data class RawStream(
    val channelId: String,
    val title: String?,
    val url: String,
    val quality: String?,
    val referrer: String?,
    val userAgent: String?
)

class IptvApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val baseUrl = "https://iptv-org.github.io/api"

    private val featuredKeywords = listOf(
        "france 24", "dw ", "deutsche welle", "nhk world", "al jazeera",
        "bloomberg", "bbc news", "euronews", "sky news", "abc news live",
        "cbs news", "nbc news", "reuters", "nasa tv", "red bull tv",
        "arirang", "cgtn", "rai news", "rtve", "cbc news", "sbs ",
        "pbs ", "franceinfo", "cna", "wion", "trt world", "i24news",
        "pluto tv", "samsung tv", "rakuten", "plex", "lg channels",
        "tagesschau", "canal 24", "tvp world", "telesur", "cnbc",
        "cnn", "fox weather", "accuweather", "global news", "ctv news",
        "abc australia", "rfi", "tv5monde", "rtp ", "nrk ", "svt ",
        "yle ", "arte", "zdf", "das erste", "servustv", "kbs world"
    )

    suspend fun fetchWorldwideCatalog(
        onProgress: (String, Float) -> Unit
    ): CatalogPayload = withContext(Dispatchers.IO) {
        onProgress("Fetching global country index…", 0.1f)
        val countriesMap = fetchCountries()

        onProgress("Fetching category directory…", 0.25f)
        val categoriesMap = fetchCategories()

        onProgress("Fetching live stream directory…", 0.45f)
        val streamsByChannel = fetchStreams()

        onProgress("Fetching worldwide channel logos…", 0.65f)
        val logosMap = fetchLogos(streamsByChannel.keys)

        onProgress("Merging worldwide broadcast lineup…", 0.82f)
        val channelMetas = fetchChannels(streamsByChannel.keys)

        val mergedChannels = ArrayList<ChannelEntity>(channelMetas.size)
        val mergedStreams = ArrayList<StreamEntity>(channelMetas.size * 2)
        val countryCounts = HashMap<String, Int>()
        val categoryCounts = HashMap<String, Int>()

        val sortedMetas = channelMetas.sortedWith(
            compareByDescending<RawChannelMeta> { meta ->
                val lower = meta.name.lowercase()
                val isFeatured = featuredKeywords.any { lower.contains(it) }
                val hasLogo = logosMap.containsKey(meta.id)
                val streams = streamsByChannel[meta.id].orEmpty()
                val hasHttps = streams.any { it.url.startsWith("https://", ignoreCase = true) }
                val hasHd = streams.any { qualityScore(it.quality) >= 720 }
                (if (isFeatured) 100 else 0) +
                    (if (hasHttps) 40 else 0) +
                    (if (hasLogo) 25 else 0) +
                    (if (hasHd) 15 else 0) +
                    (if (meta.categories.contains("news")) 10 else 0)
            }.thenBy { it.name.lowercase() }
        )

        var channelNumber = 1
        for (meta in sortedMetas) {
            val rawStreams = streamsByChannel[meta.id].orEmpty()
            if (rawStreams.isEmpty()) continue

            val sortedStreams = rawStreams.sortedWith(
                compareByDescending<RawStream> { it.url.startsWith("https://", ignoreCase = true) }
                    .thenByDescending { it.url.contains(".m3u8", ignoreCase = true) }
                    .thenByDescending { qualityScore(it.quality) }
            )
            val best = sortedStreams.first()
            val countryCode = meta.country.uppercase().ifBlank { "INT" }
            val countryName = countriesMap[countryCode] ?: if (countryCode == "INT") "International" else countryCode
            val flag = countryCodeToFlag(countryCode)
            val cleanCats = meta.categories
                .map { it.lowercase().trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .ifEmpty { listOf("general") }

            val categoriesCsv = "," + cleanCats.joinToString(",") + ","
            val primaryCat = cleanCats.first()

            mergedChannels.add(
                ChannelEntity(
                    id = meta.id,
                    number = channelNumber++,
                    name = meta.name,
                    normalizedName = normalizeChannelKey(meta.name),
                    country = countryCode,
                    countryName = countryName,
                    flagEmoji = flag,
                    network = meta.network,
                    primaryCategory = primaryCat,
                    categoriesCsv = categoriesCsv,
                    logoUrl = logosMap[meta.id],
                    website = meta.website,
                    streamUrl = best.url,
                    streamQuality = best.quality,
                    streamReferrer = best.referrer,
                    streamUserAgent = best.userAgent,
                    streamCount = sortedStreams.size,
                    isHttps = best.url.startsWith("https://", ignoreCase = true),
                    isCustom = false
                )
            )

            sortedStreams.take(6).forEach { s ->
                mergedStreams.add(
                    StreamEntity(
                        channelId = meta.id,
                        url = s.url,
                        title = s.title,
                        quality = s.quality,
                        referrer = s.referrer,
                        userAgent = s.userAgent,
                        isHttps = s.url.startsWith("https://", ignoreCase = true)
                    )
                )
            }

            countryCounts[countryCode] = (countryCounts[countryCode] ?: 0) + 1
            cleanCats.forEach { cat ->
                categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1
            }
        }

        // Include valid streams whose channel ID was omitted from channels.json (expands global coverage)
        val existingIds = mergedChannels.mapTo(HashSet(mergedChannels.size)) { it.id }
        val extraStreams = streamsByChannel.entries
            .filter { (id, list) -> id !in existingIds && list.isNotEmpty() }
            .sortedBy { it.key.lowercase() }
            .take(1500)
        for ((id, rawList) in extraStreams) {
            val sortedStreams = rawList.sortedWith(
                compareByDescending<RawStream> { it.url.startsWith("https://", ignoreCase = true) }
                    .thenByDescending { it.url.contains(".m3u8", ignoreCase = true) }
                    .thenByDescending { qualityScore(it.quality) }
            )
            val best = sortedStreams.first()
            val derivedName = best.title?.takeIf { it.isNotBlank() }
                ?: id.substringBefore('.').replace(Regex("([a-z])([A-Z])"), "$1 $2").ifBlank { id }
            val guessedCountry = id.substringAfterLast('.', "").uppercase()
                .takeIf { it.length == 2 && it.all { ch -> ch in 'A'..'Z' } } ?: "INT"
            val countryName = countriesMap[guessedCountry] ?: if (guessedCountry == "INT") "International" else guessedCountry

            mergedChannels.add(
                ChannelEntity(
                    id = id,
                    number = channelNumber++,
                    name = derivedName,
                    normalizedName = normalizeChannelKey(derivedName),
                    country = guessedCountry,
                    countryName = countryName,
                    flagEmoji = countryCodeToFlag(guessedCountry),
                    network = "",
                    primaryCategory = "general",
                    categoriesCsv = ",general,",
                    logoUrl = logosMap[id],
                    website = null,
                    streamUrl = best.url,
                    streamQuality = best.quality,
                    streamReferrer = best.referrer,
                    streamUserAgent = best.userAgent,
                    streamCount = sortedStreams.size,
                    isHttps = best.url.startsWith("https://", ignoreCase = true),
                    isCustom = false
                )
            )
            sortedStreams.take(6).forEach { s ->
                mergedStreams.add(
                    StreamEntity(
                        channelId = id,
                        url = s.url,
                        title = s.title,
                        quality = s.quality,
                        referrer = s.referrer,
                        userAgent = s.userAgent,
                        isHttps = s.url.startsWith("https://", ignoreCase = true)
                    )
                )
            }
            countryCounts[guessedCountry] = (countryCounts[guessedCountry] ?: 0) + 1
            categoryCounts["general"] = (categoryCounts["general"] ?: 0) + 1
        }

        val countries = countryCounts.map { (code, count) ->
            CountryEntity(
                code = code,
                name = countriesMap[code] ?: if (code == "INT") "International" else code,
                flag = countryCodeToFlag(code),
                channelCount = count
            )
        }.sortedByDescending { it.channelCount }

        val categories = categoryCounts.map { (id, count) ->
            CategoryEntity(
                id = id,
                name = categoriesMap[id] ?: id.replaceFirstChar { it.uppercaseChar() },
                channelCount = count
            )
        }.sortedByDescending { it.channelCount }

        onProgress("Saving ${mergedChannels.size} channels to guide…", 0.94f)
        CatalogPayload(
            channels = mergedChannels,
            streams = mergedStreams,
            countries = countries,
            categories = categories
        )
    }

    suspend fun fetchCustomM3uPlaylist(
        url: String
    ): Pair<List<ChannelEntity>, List<StreamEntity>> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "WorldCastTV/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Playlist request failed (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty playlist response")
            val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
            parseM3uReader(reader)
        }
    }

    fun parseM3uReader(reader: BufferedReader): Pair<List<ChannelEntity>, List<StreamEntity>> {
        val channels = ArrayList<ChannelEntity>()
        val streams = ArrayList<StreamEntity>()
        var pendingName: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String? = null
        var pendingTvgId: String? = null
        var index = 9000

        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                pendingName = line.substringAfterLast(',', "").trim().ifBlank { "Live Channel" }
                pendingLogo = extractM3uAttr(line, "tvg-logo")
                pendingGroup = extractM3uAttr(line, "group-title")?.lowercase()?.trim()?.ifBlank { "custom" } ?: "custom"
                pendingTvgId = extractM3uAttr(line, "tvg-id")
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                if (line.startsWith("https://", ignoreCase = true) || line.startsWith("http://", ignoreCase = true)) {
                    val name = pendingName ?: "Stream ${index - 8999}"
                    val id = pendingTvgId?.ifBlank { null } ?: "custom_${line.hashCode()}"
                    val cat = pendingGroup ?: "custom"
                    val isHttps = line.startsWith("https://", ignoreCase = true)
                    channels.add(
                        ChannelEntity(
                            id = id,
                            number = index++,
                            name = name,
                            normalizedName = normalizeChannelKey(name),
                            country = "INT",
                            countryName = "Custom Playlist",
                            flagEmoji = "📡",
                            network = "Custom M3U",
                            primaryCategory = cat,
                            categoriesCsv = ",$cat,custom,",
                            logoUrl = pendingLogo?.takeIf { it.startsWith("http") },
                            website = null,
                            streamUrl = line,
                            streamQuality = null,
                            streamReferrer = null,
                            streamUserAgent = null,
                            streamCount = 1,
                            isHttps = isHttps,
                            isCustom = true
                        )
                    )
                    streams.add(
                        StreamEntity(
                            channelId = id,
                            url = line,
                            title = name,
                            quality = null,
                            referrer = null,
                            userAgent = null,
                            isHttps = isHttps
                        )
                    )
                }
                pendingName = null
                pendingLogo = null
                pendingGroup = null
                pendingTvgId = null
            }
        }
        return channels to streams
    }

    private fun extractM3uAttr(line: String, attr: String): String? {
        val regex = Regex("""$attr="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private fun fetchCountries(): Map<String, String> {
        val result = HashMap<String, String>()
        executeJsonStream("$baseUrl/countries.json") { reader ->
            reader.beginArray()
            while (reader.hasNext()) {
                var code = ""
                var name = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "code" -> code = reader.nextStringOrNull().orEmpty().uppercase()
                        "name" -> name = reader.nextStringOrNull().orEmpty()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (code.isNotEmpty() && name.isNotEmpty()) {
                    result[code] = name
                }
            }
            reader.endArray()
        }
        return result
    }

    private fun fetchCategories(): Map<String, String> {
        val result = HashMap<String, String>()
        executeJsonStream("$baseUrl/categories.json") { reader ->
            reader.beginArray()
            while (reader.hasNext()) {
                var id = ""
                var name = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "id" -> id = reader.nextStringOrNull().orEmpty().lowercase()
                        "name" -> name = reader.nextStringOrNull().orEmpty()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    result[id] = name
                }
            }
            reader.endArray()
        }
        return result
    }

    private fun fetchStreams(): Map<String, List<RawStream>> {
        val map = HashMap<String, MutableList<RawStream>>(6000)
        executeJsonStream("$baseUrl/streams.json") { reader ->
            reader.beginArray()
            while (reader.hasNext()) {
                var channel: String? = null
                var title: String? = null
                var url: String? = null
                var quality: String? = null
                var referrer: String? = null
                var userAgent: String? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "channel" -> channel = reader.nextStringOrNull()
                        "title" -> title = reader.nextStringOrNull()
                        "url" -> url = reader.nextStringOrNull()
                        "quality" -> quality = reader.nextStringOrNull()
                        "referrer" -> referrer = reader.nextStringOrNull()
                        "user_agent" -> userAgent = reader.nextStringOrNull()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                val isPlayableUrl = !url.isNullOrBlank() &&
                    (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
                if (!channel.isNullOrBlank() && isPlayableUrl) {
                    map.getOrPut(channel) { ArrayList(3) }.add(
                        RawStream(
                            channelId = channel,
                            title = title,
                            url = url!!,
                            quality = quality,
                            referrer = referrer,
                            userAgent = userAgent
                        )
                    )
                }
            }
            reader.endArray()
        }
        return map
    }

    private fun fetchLogos(validChannelIds: Set<String>): Map<String, String> {
        val map = HashMap<String, String>(validChannelIds.size)
        val priority = HashMap<String, Int>(validChannelIds.size)
        executeJsonStream("$baseUrl/logos.json") { reader ->
            reader.beginArray()
            while (reader.hasNext()) {
                var channel: String? = null
                var url: String? = null
                var format: String? = null
                var inUse = false
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "channel" -> channel = reader.nextStringOrNull()
                        "url" -> url = reader.nextStringOrNull()
                        "format" -> format = reader.nextStringOrNull()
                        "in_use" -> inUse = if (reader.peek() == JsonToken.BOOLEAN) reader.nextBoolean() else {
                            reader.skipValue(); false
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (channel != null && channel in validChannelIds && !url.isNullOrBlank() && url.startsWith("https://")) {
                    val fmtScore = when (format?.uppercase()) {
                        "PNG" -> 4
                        "WEBP" -> 3
                        "JPEG", "JPG" -> 2
                        "SVG" -> 0 // Coil default skips SVG without svg decoder
                        else -> 1
                    }
                    if (fmtScore == 0) continue
                    val score = fmtScore + if (inUse) 10 else 0
                    val prev = priority[channel] ?: -1
                    if (score > prev) {
                        priority[channel] = score
                        map[channel] = url
                    }
                }
            }
            reader.endArray()
        }
        return map
    }

    private fun fetchChannels(validChannelIds: Set<String>): List<RawChannelMeta> {
        val result = ArrayList<RawChannelMeta>(validChannelIds.size)
        executeJsonStream("$baseUrl/channels.json") { reader ->
            reader.beginArray()
            while (reader.hasNext()) {
                var id = ""
                var name = ""
                var country = ""
                var network = ""
                val categories = ArrayList<String>(2)
                var isNsfw = false
                var closed = false
                var website: String? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "id" -> id = reader.nextStringOrNull().orEmpty()
                        "name" -> name = reader.nextStringOrNull().orEmpty()
                        "country" -> country = reader.nextStringOrNull().orEmpty()
                        "network" -> network = reader.nextStringOrNull().orEmpty()
                        "website" -> website = reader.nextStringOrNull()
                        "is_nsfw" -> isNsfw = if (reader.peek() == JsonToken.BOOLEAN) reader.nextBoolean() else {
                            reader.skipValue(); false
                        }
                        "closed" -> {
                            closed = reader.peek() != JsonToken.NULL
                            reader.skipValue()
                        }
                        "categories" -> {
                            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    reader.nextStringOrNull()?.let { categories.add(it) }
                                }
                                reader.endArray()
                            } else {
                                reader.skipValue()
                            }
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (id.isNotEmpty() && id in validChannelIds && name.isNotEmpty() && !isNsfw && !closed) {
                    result.add(
                        RawChannelMeta(
                            id = id,
                            name = name,
                            country = country,
                            network = network,
                            categories = categories,
                            isNsfw = false,
                            closed = false,
                            website = website
                        )
                    )
                }
            }
            reader.endArray()
        }
        return result
    }

    private fun executeJsonStream(url: String, parser: (JsonReader) -> Unit) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "WorldCastTV/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to fetch $url (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty body from $url")
            JsonReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                parser(reader)
            }
        }
    }

    private fun JsonReader.nextStringOrNull(): String? {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                null
            }
            JsonToken.STRING -> nextString()
            JsonToken.NUMBER -> nextString()
            JsonToken.BOOLEAN -> nextBoolean().toString()
            else -> {
                skipValue()
                null
            }
        }
    }

    private fun qualityScore(quality: String?): Int {
        if (quality.isNullOrBlank()) return 0
        return Regex("(\\d{3,4})").find(quality)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }
}
