package com.github.libretube.util

import android.content.Context
import com.github.libretube.constants.PreferenceKeys
import com.github.libretube.helpers.NetworkHelper
import com.github.libretube.helpers.PreferenceHelper

object DataSaverMode {
    const val MAX_VIDEO_RESOLUTION = 480

    /**
     * Apply the data-saver playback cap without lowering a user-selected resolution
     * that is already below the cap. A missing preference means automatic quality.
     */
    fun limitVideoResolution(preferredResolution: Int?): Int {
        return minOf(preferredResolution ?: MAX_VIDEO_RESOLUTION, MAX_VIDEO_RESOLUTION)
    }

    fun isEnabled(context: Context): Boolean {
        val pref = PreferenceHelper.getString(PreferenceKeys.DATA_SAVER_MODE, "disabled")
        return when (pref) {
            "enabled" -> true
            "disabled" -> false
            "metered" -> NetworkHelper.isNetworkMetered(context)
            else -> throw IllegalArgumentException()
        }
    }
}
