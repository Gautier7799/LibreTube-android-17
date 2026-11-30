package com.github.libretube.api

import com.github.libretube.api.obj.PipedInstance
import com.github.libretube.helpers.PreferenceHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

/**
 * Source of the public Piped instances offered by the instance chooser.
 *
 * The bundled endpoints keep the chooser usable on a fresh install or when the remote list is
 * unreachable; the last successful download is cached so a dead list endpoint does not empty it.
 */
object PipedInstanceDirectory {
    private const val INSTANCES_LIST_URL = "https://piped-instances.kavin.rocks/"
    private const val CACHE_KEY = "piped_instances_cache"

    /** Endpoints verified to answer the Piped streams API at the time of writing. */
    val bundled = listOf(
        PipedInstance("ducks.party", "https://pipedapi.ducks.party", "🇳🇱"),
        PipedInstance("private.coffee", "https://api.piped.private.coffee", "🇦🇹")
    )

    private val client by lazy { RetrofitInstance.buildClient() }

    fun cached(): List<PipedInstance> {
        val raw = PreferenceHelper.getString(CACHE_KEY, "")
        if (raw.isBlank()) return emptyList()
        return runCatching { JsonHelper.json.decodeFromString<List<PipedInstance>>(raw) }
            .getOrDefault(emptyList())
    }

    /**
     * Downloads the public list. Returns an empty list on any failure so callers keep the
     * bundled and cached entries.
     */
    suspend fun refresh(): List<PipedInstance> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(INSTANCES_LIST_URL)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body.string()
                val instances = JsonHelper.json.decodeFromString<List<PipedInstance>>(body)
                    .filter { it.apiUrl.startsWith("https://") }
                if (instances.isNotEmpty()) PreferenceHelper.putString(CACHE_KEY, body)
                instances
            }
        }.getOrDefault(emptyList())
    }
}
