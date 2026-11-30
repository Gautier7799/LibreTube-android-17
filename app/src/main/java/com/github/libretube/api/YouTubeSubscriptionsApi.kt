package com.github.libretube.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads the user's YouTube subscriptions using the read-only scope granted by
 * [com.github.libretube.helpers.GoogleYouTubeAuth].
 */
object YouTubeSubscriptionsApi {
    private const val ENDPOINT = "https://www.googleapis.com/youtube/v3/subscriptions"
    private const val PAGE_SIZE = 50

    /** Hard stop so an unexpected endless page token cannot loop forever. */
    private const val MAX_PAGES = 40

    data class YouTubeChannel(val channelId: String, val name: String, val avatar: String?)

    data class Page(val channels: List<YouTubeChannel>, val nextPageToken: String?)

    @Serializable
    private data class PageResponse(
        val items: List<Item> = emptyList(),
        val nextPageToken: String? = null
    ) {
        @Serializable
        data class Item(val snippet: Snippet? = null)

        @Serializable
        data class Snippet(
            val title: String = "",
            val resourceId: ResourceId? = null,
            val thumbnails: Thumbnails? = null
        )

        @Serializable
        data class ResourceId(val channelId: String = "")

        @Serializable
        data class Thumbnails(val default: Thumbnail? = null)

        @Serializable
        data class Thumbnail(val url: String = "")
    }

    /** Parses one `subscriptions.list` response. Entries without a channel id are skipped. */
    fun parsePage(body: String): Page {
        val response = runCatching {
            JsonHelper.json.decodeFromString<PageResponse>(body)
        }.getOrElse { throw IOException("Malformed YouTube subscriptions response") }

        val channels = response.items.mapNotNull { item ->
            val snippet = item.snippet ?: return@mapNotNull null
            val channelId = snippet.resourceId?.channelId.orEmpty()
            if (channelId.isBlank()) return@mapNotNull null

            YouTubeChannel(
                channelId = channelId,
                name = snippet.title.ifBlank { channelId },
                avatar = snippet.thumbnails?.default?.url?.takeIf { it.isNotBlank() }
            )
        }

        return Page(
            channels = channels,
            nextPageToken = response.nextPageToken?.takeIf { it.isNotBlank() }
        )
    }

    /** Follows the pagination until the last page, de-duplicating channels by id. */
    suspend fun fetchAll(token: String): List<YouTubeChannel> = withContext(Dispatchers.IO) {
        val channels = LinkedHashMap<String, YouTubeChannel>()
        var pageToken: String? = null
        var pages = 0

        do {
            val page = requestPage(token, pageToken)
            page.channels.forEach { channels.putIfAbsent(it.channelId, it) }
            pageToken = page.nextPageToken
            pages++
        } while (pageToken != null && pages < MAX_PAGES)

        channels.values.toList()
    }

    private fun requestPage(token: String, pageToken: String?): Page {
        val url = buildString {
            append(ENDPOINT)
            append("?part=snippet&mine=true&maxResults=").append(PAGE_SIZE)
            if (pageToken != null) append("&pageToken=").append(pageToken)
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }

        return try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IOException("YouTube subscriptions request failed ($status): ${detail.orEmpty()}")
            }
            parsePage(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}
