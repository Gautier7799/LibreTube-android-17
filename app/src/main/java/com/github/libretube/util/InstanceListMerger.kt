package com.github.libretube.util

import com.github.libretube.api.obj.PipedInstance
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Builds the list shown by the instance chooser.
 *
 * User-defined instances take precedence over the bundled and remotely fetched ones, and the
 * endpoint that is currently in use always stays visible, even when no list mentions it anymore.
 */
object InstanceListMerger {
    fun merge(
        custom: List<PipedInstance>,
        bundled: List<PipedInstance>,
        fetched: List<PipedInstance>,
        selectedApiUrl: String
    ): List<PipedInstance> {
        val merged = ArrayList<PipedInstance>(custom.size + bundled.size + fetched.size + 1)
        val seen = HashSet<String>()

        (custom + bundled + fetched).forEach { instance ->
            if (seen.add(instance.apiUrl.normalized())) merged += instance
        }

        if (selectedApiUrl.isNotBlank() && seen.add(selectedApiUrl.normalized())) {
            merged += PipedInstance(
                name = selectedApiUrl.toHttpUrlOrNull()?.host ?: selectedApiUrl,
                apiUrl = selectedApiUrl,
                isCurrentlyDown = true
            )
        }

        return merged.sortedBy { it.name.lowercase() }
    }

    private fun String.normalized() = trim().trimEnd('/').lowercase()
}
