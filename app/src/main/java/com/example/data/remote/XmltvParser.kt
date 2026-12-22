package com.example.data.remote

import android.util.Xml
import com.example.data.model.EpgProgramEntity
import com.example.data.model.normalizeChannelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class XmltvParser(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val maxProgramsPerSync = 12_000

    suspend fun fetchAndParseEpg(
        url: String,
        validNormalizedKeys: Set<String>,
        onProgress: (String) -> Unit
    ): List<EpgProgramEntity> = withContext(Dispatchers.IO) {
        onProgress("Downloading EPG schedule…")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "WorldCastTV/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("EPG download failed (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty EPG response")
            val rawStream = BufferedInputStream(body.byteStream(), 16 * 1024)
            val inputStream: InputStream = if (isGzipStream(url, rawStream)) {
                GZIPInputStream(rawStream)
            } else {
                rawStream
            }

            inputStream.use { stream ->
                parseXmltvStream(stream, validNormalizedKeys, onProgress)
            }
        }
    }

    private fun isGzipStream(url: String, stream: BufferedInputStream): Boolean {
        if (url.endsWith(".gz", ignoreCase = true)) return true
        stream.mark(2)
        val b1 = stream.read()
        val b2 = stream.read()
        stream.reset()
        return b1 == 0x1F && b2 == 0x8B
    }

    private fun parseXmltvStream(
        inputStream: InputStream,
        validNormalizedKeys: Set<String>,
        onProgress: (String) -> Unit
    ): List<EpgProgramEntity> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, "UTF-8")

        val nowMs = System.currentTimeMillis()
        val minEndMs = nowMs - (2 * 60 * 60 * 1000L) // Keep past 2h
        val maxStartMs = nowMs + (18 * 60 * 60 * 1000L) // Keep next 18h

        val channelIdToKey = HashMap<String, String>()
        val results = ArrayList<EpgProgramEntity>(2048)

        var eventType = parser.eventType
        var inChannel = false
        var currentXmlChannelId = ""
        var inProgramme = false
        var progChannelId = ""
        var progStart = 0L
        var progEnd = 0L
        var progTitle = ""
        var progDesc: String? = null
        var progCategory: String? = null
        var activeTag = ""

        val dateFormat = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dateFormatNoTz = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        while (eventType != XmlPullParser.END_DOCUMENT && results.size < maxProgramsPerSync) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "channel" -> {
                            inChannel = true
                            currentXmlChannelId = parser.getAttributeValue(null, "id").orEmpty()
                            val key = normalizeChannelKey(currentXmlChannelId.substringBefore('.'))
                            if (key.isNotEmpty() && key in validNormalizedKeys) {
                                channelIdToKey[currentXmlChannelId] = key
                            }
                        }
                        "display-name" -> if (inChannel) activeTag = "display-name"
                        "programme" -> {
                            inProgramme = true
                            progChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                            progStart = parseXmltvTime(parser.getAttributeValue(null, "start"), dateFormat, dateFormatNoTz)
                            progEnd = parseXmltvTime(parser.getAttributeValue(null, "stop"), dateFormat, dateFormatNoTz)
                            progTitle = ""
                            progDesc = null
                            progCategory = null
                        }
                        "title" -> if (inProgramme) activeTag = "title"
                        "desc" -> if (inProgramme) activeTag = "desc"
                        "category" -> if (inProgramme) activeTag = "category"
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when {
                            inChannel && activeTag == "display-name" && currentXmlChannelId.isNotEmpty() -> {
                                if (!channelIdToKey.containsKey(currentXmlChannelId)) {
                                    val key = normalizeChannelKey(text)
                                    if (key.isNotEmpty() && key in validNormalizedKeys) {
                                        channelIdToKey[currentXmlChannelId] = key
                                    }
                                }
                            }
                            inProgramme && activeTag == "title" && progTitle.isEmpty() -> progTitle = text
                            inProgramme && activeTag == "desc" && progDesc == null -> progDesc = text.take(240)
                            inProgramme && activeTag == "category" && progCategory == null -> progCategory = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "channel" -> {
                            inChannel = false
                            currentXmlChannelId = ""
                        }
                        "programme" -> {
                            if (inProgramme && progTitle.isNotEmpty() && progStart > 0L && progEnd > progStart) {
                                if (progEnd >= minEndMs && progStart <= maxStartMs) {
                                    val mappedKey = channelIdToKey[progChannelId]
                                        ?: normalizeChannelKey(progChannelId.substringBefore('.'))
                                    if (mappedKey.isNotEmpty() && mappedKey in validNormalizedKeys) {
                                        results.add(
                                            EpgProgramEntity(
                                                channelKey = mappedKey,
                                                rawChannelId = progChannelId,
                                                title = progTitle,
                                                description = progDesc,
                                                category = progCategory,
                                                startTimeMs = progStart,
                                                endTimeMs = progEnd
                                            )
                                        )
                                        if (results.size % 1000 == 0) {
                                            onProgress("Loaded ${results.size} live guide entries…")
                                        }
                                    }
                                }
                            }
                            inProgramme = false
                        }
                    }
                    activeTag = ""
                }
            }
            eventType = parser.next()
        }
        return results
    }

    private fun parseXmltvTime(
        raw: String?,
        withTz: SimpleDateFormat,
        noTz: SimpleDateFormat
    ): Long = Companion.parseXmltvTimestamp(raw, withTz, noTz)

    companion object {
        fun parseXmltvTimestamp(
            raw: String?,
            withTz: SimpleDateFormat = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            },
            noTz: SimpleDateFormat = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        ): Long {
            if (raw.isNullOrBlank()) return 0L
            return try {
                val cleaned = raw.trim()
                if (cleaned.length >= 19 && (cleaned.contains('+') || cleaned.contains('-'))) {
                    withTz.parse(cleaned)?.time ?: 0L
                } else if (cleaned.length >= 14) {
                    noTz.parse(cleaned.substring(0, 14))?.time ?: 0L
                } else {
                    0L
                }
            } catch (_: Exception) {
                0L
            }
        }
    }
}
