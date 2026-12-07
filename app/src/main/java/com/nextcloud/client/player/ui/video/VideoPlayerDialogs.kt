/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import android.content.Context
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.owncloud.android.R
import kotlin.math.abs

object VideoPlayerDialogs {
    private const val SPEED_QUARTER = 0.25f
    private const val SPEED_HALF = 0.5f
    private const val SPEED_THREE_QUARTERS = 0.75f
    private const val SPEED_NORMAL = 1.0f
    private const val SPEED_ONE_QUARTER = 1.25f
    private const val SPEED_ONE_HALF = 1.5f
    private const val SPEED_ONE_THREE_QUARTERS = 1.75f
    private const val SPEED_DOUBLE = 2.0f
    private const val SPEED_TWO_HALF = 2.5f
    private const val SPEED_TRIPLE = 3.0f

    private val SPEED_PRESETS = listOf(
        SPEED_QUARTER,
        SPEED_HALF,
        SPEED_THREE_QUARTERS,
        SPEED_NORMAL,
        SPEED_ONE_QUARTER,
        SPEED_ONE_HALF,
        SPEED_ONE_THREE_QUARTERS,
        SPEED_DOUBLE,
        SPEED_TWO_HALF,
        SPEED_TRIPLE
    )

    fun showSpeedDialog(context: Context, currentSpeed: Float, onSelected: (Float) -> Unit, onDismiss: () -> Unit) {
        val labels = SPEED_PRESETS.map { speed ->
            context.getString(R.string.player_speed_label, VideoGestureMath.formatSpeed(speed))
        }.toTypedArray()

        val selectedIndex = SPEED_PRESETS.indices.minByOrNull { abs(SPEED_PRESETS[it] - currentSpeed) } ?: 0

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.player_speed_dialog_title)
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                onSelected(SPEED_PRESETS[which])
                dialog.dismiss()
            }
            .setOnDismissListener { onDismiss() }
            .show()
    }

    fun showAudioTrackDialog(
        context: Context,
        options: List<VideoTrackOption>,
        onSelected: (VideoTrackOption) -> Unit,
        onDismiss: () -> Unit
    ) {
        if (options.isEmpty()) {
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.player_audio_track_dialog_title)
                .setMessage(R.string.player_no_audio_tracks)
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener { onDismiss() }
                .show()
            return
        }

        val labels = options.map { it.label }.toTypedArray()
        val selectedIndex = options.indexOfFirst { it.isSelected }.coerceAtLeast(0)

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.player_audio_track_dialog_title)
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                onSelected(options[which])
                dialog.dismiss()
            }
            .setOnDismissListener { onDismiss() }
            .show()
    }

    fun showSubtitleDialog(
        context: Context,
        options: List<VideoTrackOption>,
        isDisabled: Boolean,
        onSelected: (VideoTrackOption) -> Unit,
        onDisable: () -> Unit,
        onDismiss: () -> Unit
    ) {
        if (options.isEmpty()) {
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.player_subtitles_dialog_title)
                .setMessage(R.string.player_no_subtitles)
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener { onDismiss() }
                .show()
            return
        }

        val labels = (listOf(context.getString(R.string.player_track_off)) + options.map { it.label }).toTypedArray()
        val selectedTrackIndex = options.indexOfFirst { it.isSelected }
        val checkedItem = if (isDisabled || selectedTrackIndex < 0) 0 else selectedTrackIndex + 1

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.player_subtitles_dialog_title)
            .setSingleChoiceItems(labels, checkedItem) { dialog, which ->
                if (which == 0) {
                    onDisable()
                } else {
                    onSelected(options[which - 1])
                }
                dialog.dismiss()
            }
            .setOnDismissListener { onDismiss() }
            .show()
    }
}
