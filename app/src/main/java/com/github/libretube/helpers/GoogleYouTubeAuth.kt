package com.github.libretube.helpers

import com.github.libretube.constants.PreferenceKeys
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Holds a short-lived Google access token for the current app process and remembers which
 * channel it belongs to.
 *
 * The token itself is deliberately never written to SharedPreferences: it expires within an
 * hour, and Google Play services can silently re-issue it. Only the channel name is persisted,
 * so the UI can show the connection state after a restart.
 */
object GoogleYouTubeAuth {
    const val YOUTUBE_READ_ONLY_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"

    @Volatile
    private var accessToken: String? = null

    fun setAccessToken(token: String) {
        accessToken = token
    }

    fun getAccessToken(): String? = accessToken

    fun isConnected(): Boolean = accessToken != null

    fun channelTitle(): String? = PreferenceHelper
        .getString(PreferenceKeys.GOOGLE_YOUTUBE_CHANNEL, "")
        .takeIf { it.isNotBlank() }

    fun setChannelTitle(title: String?) {
        if (title.isNullOrBlank()) {
            PreferenceHelper.remove(PreferenceKeys.GOOGLE_YOUTUBE_CHANNEL)
        } else {
            PreferenceHelper.putString(PreferenceKeys.GOOGLE_YOUTUBE_CHANNEL, title)
        }
    }

    fun clear() {
        accessToken = null
        setChannelTitle(null)
    }

    /**
     * Verifies that the granted token can read the user's YouTube channel.
     * Returns the channel title, or null when the account has no channel.
     */
    fun fetchMyChannelTitle(token: String): String? {
        val connection = (URL(
            "https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true"
        ).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }

        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IOException("YouTube API request failed ($status): ${detail.orEmpty()}")
            }

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val items = JSONObject(response).optJSONArray("items") ?: return null
            if (items.length() == 0) return null
            return items.optJSONObject(0)
                ?.optJSONObject("snippet")
                ?.optString("title")
                ?.takeIf { it.isNotBlank() }
        } finally {
            connection.disconnect()
        }
    }
}
