package com.github.libretube.ui.preferences

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import com.github.libretube.BuildConfig
import com.github.libretube.R
import com.github.libretube.helpers.PreferenceHelper
import com.github.libretube.ui.base.BasePreferenceFragment
import com.github.libretube.ui.dialogs.ErrorDialog
import com.github.libretube.util.UpdateChecker
import com.google.android.material.color.MaterialColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainSettings : BasePreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.settings, rootKey)

        val update = findPreference<Preference>("update")
        update?.summary = "v${BuildConfig.VERSION_NAME}"

        // check app update manually
        update?.setOnPreferenceClickListener {
            lifecycleScope.launch(Dispatchers.IO) {
                UpdateChecker(requireContext()).checkUpdate(true)
            }

            true
        }

        val crashlog = findPreference<Preference>("crashlog")
        crashlog?.isVisible = PreferenceHelper.getErrorLog().isNotEmpty() && BuildConfig.DEBUG
        crashlog?.setOnPreferenceClickListener {
            ErrorDialog().show(childFragmentManager, null)
            crashlog.isVisible = false
            true
        }

        listOf(
            "general" to R.id.action_global_generalSettings,
            "account" to R.id.action_global_instanceSettings,
            "appearance" to R.id.action_global_appearanceSettings,
            "sponsorblock" to R.id.action_global_sponsorBlockSettings,
            "player" to R.id.action_global_playerSettings,
            "audio_video" to R.id.action_global_audioVideoSettings,
            "notifications" to R.id.action_global_notificationSettings,
            "backup_restore" to R.id.action_global_backupRestoreSettings
        ).forEach { (preferenceKey, actionId) ->
            findPreference<Preference>(preferenceKey)?.setOnPreferenceClickListener {
                findNavController().navigate(actionId)
                true
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val horizontalInset = (16 * resources.displayMetrics.density).toInt()
        val verticalInset = (8 * resources.displayMetrics.density).toInt()
        listView.clipToPadding = false
        listView.updatePadding(
            left = 0,
            top = verticalInset,
            right = 0
        )
        listView.addItemDecoration(SettingsCardDecoration(horizontalInset))
    }

    /**
     * Gives each top-level settings destination its own Material You surface,
     * while leaving PreferenceCategory headings and all preference behavior intact.
     */
    private class SettingsCardDecoration(
        private val horizontalInset: Int
    ) : RecyclerView.ItemDecoration() {
        private val density = 1f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bounds = RectF()

        override fun getItemOffsets(
            outRect: android.graphics.Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            val adapter = parent.adapter as? PreferenceGroupAdapter ?: return
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION || adapter.getItem(position) is PreferenceCategory) return

            val gap = (6 * view.resources.displayMetrics.density).toInt()
            outRect.set(horizontalInset, gap, horizontalInset, gap)
        }

        override fun onDraw(
            canvas: Canvas,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            val adapter = parent.adapter as? PreferenceGroupAdapter ?: return
            val color = MaterialColors.getColor(
                parent,
                com.google.android.material.R.attr.colorSurfaceContainerLow,
                MaterialColors.getColor(parent, com.google.android.material.R.attr.colorSurfaceVariant)
            )
            paint.color = color
            val radius = 20f * parent.resources.displayMetrics.density

            for (index in 0 until parent.childCount) {
                val child = parent.getChildAt(index)
                val position = parent.getChildAdapterPosition(child)
                if (position == RecyclerView.NO_POSITION || adapter.getItem(position) is PreferenceCategory) continue

                bounds.set(
                    child.left.toFloat(),
                    child.top.toFloat(),
                    child.right.toFloat(),
                    child.bottom.toFloat()
                )
                canvas.drawRoundRect(bounds, radius, radius, paint)
            }
        }
    }
}
