/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import android.os.Handler
import android.os.Looper
import androidx.core.view.isVisible
import com.nextcloud.utils.AppConstants.MILLIS_PER_SECOND
import com.owncloud.android.R
import com.owncloud.android.databinding.PreviewPlaybackFragmentBinding
import kotlin.math.roundToInt

class VideoGestureHud(private val binding: PreviewPlaybackFragmentBinding, private val onDoubleTapTimeout: () -> Unit) {
    companion object {
        private const val DOUBLE_TAP_HUD_TIMEOUT_MS = 750L
        private const val LEVEL_HUD_TIMEOUT_MS = 900L
        private const val INFO_TOAST_TIMEOUT_MS = 900L
        private const val UNLOCK_BUTTON_TIMEOUT_MS = 3000L
        private const val PERCENTAGE_SCALE = 100
    }

    private val handler = Handler(Looper.getMainLooper())

    private val hideDoubleTapRunnable = Runnable {
        binding.doubleTapBackwardHud.isVisible = false
        binding.doubleTapForwardHud.isVisible = false
        onDoubleTapTimeout()
    }

    private val hideLevelHudRunnable = Runnable {
        binding.levelHudContainer.isVisible = false
    }

    private val hideInfoToastRunnable = Runnable {
        binding.infoToastHud.isVisible = false
    }

    private val hideUnlockRunnable = Runnable {
        binding.unlockButton.isVisible = false
    }

    fun showDoubleTap(accumulatedDeltaMs: Long, isForward: Boolean) {
        val context = binding.root.context
        val seconds = (kotlin.math.abs(accumulatedDeltaMs) / MILLIS_PER_SECOND).toInt()
        handler.removeCallbacks(hideDoubleTapRunnable)
        if (isForward) {
            binding.doubleTapBackwardHud.isVisible = false
            binding.doubleTapForwardText.text = context.getString(R.string.player_double_tap_forward, seconds)
            binding.doubleTapForwardHud.isVisible = true
        } else {
            binding.doubleTapForwardHud.isVisible = false
            binding.doubleTapBackwardText.text = context.getString(R.string.player_double_tap_backward, seconds)
            binding.doubleTapBackwardHud.isVisible = true
        }
        handler.postDelayed(hideDoubleTapRunnable, DOUBLE_TAP_HUD_TIMEOUT_MS)
    }

    fun showSeekPreview(deltaMs: Long, targetMs: Long, durationMs: Long) {
        val context = binding.root.context
        binding.seekHudDelta.text = VideoGestureMath.formatSeekDelta(deltaMs)
        binding.seekHudTime.text = context.getString(
            R.string.player_seek_preview,
            VideoGestureMath.formatTimestamp(targetMs, durationMs),
            VideoGestureMath.formatTimestamp(durationMs, durationMs)
        )
        binding.seekHudContainer.isVisible = true
    }

    fun hideSeekPreview() {
        binding.seekHudContainer.isVisible = false
    }

    fun showBrightness(fraction: Float) {
        showLevelHud(R.drawable.player_ic_brightness, fraction)
    }

    fun showVolume(fraction: Float) {
        val iconRes = if (fraction <= 0f) R.drawable.player_ic_volume_off else R.drawable.player_ic_volume_up
        showLevelHud(iconRes, fraction)
    }

    fun scheduleHideLevelHud() {
        handler.removeCallbacks(hideLevelHudRunnable)
        handler.postDelayed(hideLevelHudRunnable, LEVEL_HUD_TIMEOUT_MS)
    }

    fun showSpeedBoost(visible: Boolean) {
        binding.speedBoostHud.isVisible = visible
    }

    fun showInfoToast(text: String) {
        handler.removeCallbacks(hideInfoToastRunnable)
        binding.infoToastHud.text = text
        binding.infoToastHud.isVisible = true
        handler.postDelayed(hideInfoToastRunnable, INFO_TOAST_TIMEOUT_MS)
    }

    fun showUnlockButton() {
        handler.removeCallbacks(hideUnlockRunnable)
        binding.unlockButton.isVisible = true
        handler.postDelayed(hideUnlockRunnable, UNLOCK_BUTTON_TIMEOUT_MS)
    }

    fun hideUnlockButton() {
        handler.removeCallbacks(hideUnlockRunnable)
        binding.unlockButton.isVisible = false
    }

    fun hideAll() {
        release()
        binding.doubleTapBackwardHud.isVisible = false
        binding.doubleTapForwardHud.isVisible = false
        binding.seekHudContainer.isVisible = false
        binding.levelHudContainer.isVisible = false
        binding.speedBoostHud.isVisible = false
        binding.infoToastHud.isVisible = false
        binding.unlockButton.isVisible = false
    }

    fun release() {
        handler.removeCallbacks(hideDoubleTapRunnable)
        handler.removeCallbacks(hideLevelHudRunnable)
        handler.removeCallbacks(hideInfoToastRunnable)
        handler.removeCallbacks(hideUnlockRunnable)
    }

    private fun showLevelHud(iconRes: Int, fraction: Float) {
        handler.removeCallbacks(hideLevelHudRunnable)
        val percent = (fraction * PERCENTAGE_SCALE).roundToInt().coerceIn(0, PERCENTAGE_SCALE)
        binding.levelHudIcon.setImageResource(iconRes)
        binding.levelHudProgress.progress = percent
        binding.levelHudText.text = binding.root.context.getString(R.string.player_percentage_label, percent)
        binding.levelHudContainer.isVisible = true
        handler.postDelayed(hideLevelHudRunnable, LEVEL_HUD_TIMEOUT_MS)
    }
}
