package ai.exelyn.orbit.mediacapture.download

import ai.exelyn.orbit.util.ignoreErrors
import okhttp3.Request
import ai.exelyn.orbit.downloads.DownloadAutoTuner
import ai.exelyn.orbit.downloads.DownloadItem
import ai.exelyn.orbit.downloads.DownloadRetryPolicy
import ai.exelyn.orbit.profiles.WebProfiles

enum class TrackKind { VIDEO, AUDIO }

enum class StreamContainerFormat { HLS, DASH }

const val STREAM_FORMAT_HLS_SUBTITLE = "HLS_SUBTITLE"

data class HlsKeyInfo(
    val keyUri: String,
    val ivHex: String?,
    val method: String
)

data class SegmentSpec(
    val url: String,
    val byteRangeOffset: Long? = null,
    val byteRangeLength: Long? = null,
    val sequenceNumber: Long = 0L,
    val key: HlsKeyInfo? = null
)

data class ResolvedTrack(
    val kind: TrackKind,
    val initSegment: SegmentSpec?,
    val segments: List<SegmentSpec>,
    val durationSeconds: Double? = null,
    val containerHintExtension: String = "ts",
    val isLive: Boolean = false,
    val targetDurationSeconds: Double? = null
)

data class StreamDownloadRequest(
    val format: StreamContainerFormat,
    val videoUrl: String?,
    val audioUrl: String?,
    val subtitleUrl: String?,
    val pageUrl: String,
    val referer: String,
    val cookies: String,
    val userAgent: String,
    val filename: String,
    val headers: Map<String, String> = emptyMap(),
    val estimatedTotalBytes: Long = 0L,
    val speedLimitBytesPerSec: Long = 0L,
    val concurrentSegments: Int = DownloadAutoTuner.AUTO,
    val isLive: Boolean = false,
    val convertTsToMp4: Boolean = false,
    val subtitleOnly: Boolean = false,
    val audioLanguage: String? = null,
    val audioLabel: String? = null
)

object StreamBackoff {
    private const val BASE_MS = 250L
    private const val MAX_MS = 8000L

    suspend fun wait(attempt: Int, isCancelled: () -> Boolean) {
        if (isCancelled()) return
        kotlinx.coroutines.delay(DownloadRetryPolicy.backoffMillis(BASE_MS, attempt + 1, MAX_MS))
    }
}

object StreamRequestHeaders {
    fun of(item: DownloadItem): Map<String, String> = buildMap {
        if (item.referer.isNotBlank()) put("Referer", item.referer)
        if (item.cookies.isNotBlank()) put("Cookie", item.cookies)
        keys.removeAll { name -> item.streamHeaders.keys.any { it.equals(name, ignoreCase = true) } }
        putAll(item.streamHeaders)
    }

    fun apply(
        builder: Request.Builder,
        url: String,
        referer: String,
        cookies: String,
        userAgent: String,
        extraHeaders: Map<String, String>
    ) {
        buildMap(url, referer, cookies, userAgent, extraHeaders).forEach { (key, value) ->
            ignoreErrors { builder.header(key, value) }
        }
    }

    fun buildMap(
        url: String,
        referer: String,
        cookies: String,
        userAgent: String,
        extraHeaders: Map<String, String>
    ): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        if (userAgent.isNotBlank()) result["User-Agent"] = userAgent
        if (referer.isNotBlank()) result["Referer"] = referer
        val cookieHeader = cookies.ifBlank {
            WebProfiles.cookieForHeaders(extraHeaders, url)
        }
        if (cookieHeader.isNotBlank()) result["Cookie"] = cookieHeader
        extraHeaders.forEach { (key, value) ->
            if (!key.equals(WebProfiles.PROFILE_HEADER, ignoreCase = true)) result[key] = value
        }
        return result
    }
}
