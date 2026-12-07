/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import kotlin.math.roundToInt

class VideoSystemControlHelper(context: Context) {
    companion object {
        private const val MIN_BRIGHTNESS = 0.01f
        private const val MAX_BRIGHTNESS = 1.0f
        private const val DEFAULT_BRIGHTNESS = 0.5f
        private const val SYSTEM_MAX_BRIGHTNESS = 255f
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val contentResolver = context.contentResolver
    private var volumeAccumulator: Float? = null
    private var brightnessModified = false

    fun adjustBrightness(window: Window?, deltaFraction: Float): Float {
        if (window == null) return DEFAULT_BRIGHTNESS
        val attributes = window.attributes
        val current = if (attributes.screenBrightness >= 0f) {
            attributes.screenBrightness
        } else {
            readSystemBrightnessFraction()
        }
        val next = (current + deltaFraction).coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        attributes.screenBrightness = next
        window.attributes = attributes
        brightnessModified = true
        return next
    }

    fun restoreBrightness(window: Window?) {
        if (!brightnessModified || window == null) return
        val attributes = window.attributes
        attributes.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = attributes
        brightnessModified = false
    }

    fun adjustVolume(deltaFraction: Float): Float {
        val manager = audioManager ?: return 0f
        val maxVolume = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxVolume <= 0) return 0f

        val base = volumeAccumulator ?: (manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
        val next = (base + deltaFraction).coerceIn(0f, 1f)
        volumeAccumulator = next
        val targetStep = (next * maxVolume).roundToInt().coerceIn(0, maxVolume)
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        return next
    }

    fun endGesture() {
        volumeAccumulator = null
    }

    private fun readSystemBrightnessFraction(): Float {
        val raw = Settings.System.getInt(
            contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            (DEFAULT_BRIGHTNESS * SYSTEM_MAX_BRIGHTNESS).roundToInt()
        )
        return (raw / SYSTEM_MAX_BRIGHTNESS).coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
    }
}
