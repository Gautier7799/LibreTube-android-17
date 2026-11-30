package com.github.libretube.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copies the subscriptions of the connected YouTube account into the active subscription store,
 * which is the local database unless a sync server is configured.
 */
object YouTubeSubscriptionImporter {
    data class Result(val imported: Int, val skipped: Int, val failed: Int)

    suspend fun import(token: String): Result = withContext(Dispatchers.IO) {
        val channels = YouTubeSubscriptionsApi.fetchAll(token)
        var imported = 0
        var skipped = 0
        var failed = 0

        channels.forEach { channel ->
            runCatching {
                if (SubscriptionHelper.isSubscribed(channel.channelId) == true) {
                    skipped++
                } else {
                    SubscriptionHelper.subscribe(
                        channelId = channel.channelId,
                        name = channel.name,
                        uploaderAvatar = channel.avatar,
                        verified = false
                    )
                    imported++
                }
            }.onFailure { failed++ }
        }

        Result(imported, skipped, failed)
    }
}
