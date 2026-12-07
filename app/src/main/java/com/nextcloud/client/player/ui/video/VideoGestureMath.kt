/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import com.nextcloud.utils.AppConstants.MILLIS_PER_SECOND
import com.nextcloud.utils.AppConstants.MINUTES_PER_HOUR
import com.nextcloud.utils.AppConstants.SECONDS_PER_MINUTE
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object VideoGestureMath {
    const val DOUBLE_TAP_SEEK_MS = 10_000L
    const val MIN_SCALE = 1.0f
    const val MAX_SCALE = 4.0f
    const val ZOOMED_THRESHOLD = 1.01f
    const val SPEED_BOOST_MULTIPLIER = 2.0f
    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 3.0f
    const val DEFAULT_SPEED = 1.0f

    private const val MAX_FULL_WIDTH_SEEK_MS = 90_000L
    private const val MIN_SCRUB_RANGE_MS = 15_000L
    private const val LEFT_ZONE_RATIO = 0.35f
    private const val RIGHT_ZONE_RATIO = 0.65f
    private const val MILLIS_IN_HOUR = MILLIS_PER_SECOND * SECONDS_PER_MINUTE * MINUTES_PER_HOUR
    private const val HALF_DIVISOR = 2f
    private const val SPEED_FORMAT_TOLERANCE = 0.01f

    fun calculateSeekDeltaMs(dragDistancePx: Float, viewWidthPx: Int, durationMs: Long): Long {
        if (viewWidthPx <= 0) return 0L
        val effectiveRange = if (durationMs > 0L) {
            durationMs.coerceIn(MIN_SCRUB_RANGE_MS, MAX_FULL_WIDTH_SEEK_MS)
        } else {
            MAX_FULL_WIDTH_SEEK_MS
        }
        return ((dragDistancePx / viewWidthPx.toFloat()) * effectiveRange.toFloat()).roundToLong()
    }

    fun clampPositionMs(positionMs: Long, durationMs: Long): Long = if (durationMs > 0L) {
        positionMs.coerceIn(0L, durationMs)
    } else {
        positionMs.coerceAtLeast(0L)
    }

    fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    fun clampTranslation(translation: Float, contentSize: Float, containerSize: Float, scale: Float): Float {
        if (contentSize <= 0f || containerSize <= 0f) return 0f
        val maxOffset = ((contentSize * scale - containerSize) / HALF_DIVISOR).coerceAtLeast(0f)
        return translation.coerceIn(-maxOffset, maxOffset)
    }

    fun resolveDoubleTapZone(tapX: Float, viewWidth: Int): DoubleTapZone {
        if (viewWidth <= 0) return DoubleTapZone.CENTER
        val ratio = tapX / viewWidth.toFloat()
        return when {
            ratio < LEFT_ZONE_RATIO -> DoubleTapZone.LEFT
            ratio > RIGHT_ZONE_RATIO -> DoubleTapZone.RIGHT
            else -> DoubleTapZone.CENTER
        }
    }

    fun formatTimestamp(positionMs: Long, durationMs: Long): String {
        val safePosition = positionMs.coerceAtLeast(0L)
        val totalSeconds = safePosition / MILLIS_PER_SECOND
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        val minutes = (totalSeconds / SECONDS_PER_MINUTE) % MINUTES_PER_HOUR
        val hours = totalSeconds / (SECONDS_PER_MINUTE * MINUTES_PER_HOUR)
        val showHours = durationMs >= MILLIS_IN_HOUR || hours > 0
        return if (showHours) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSeekDelta(deltaMs: Long): String {
        val absSeconds = abs(deltaMs) / MILLIS_PER_SECOND
        val minutes = absSeconds / SECONDS_PER_MINUTE
        val seconds = absSeconds % SECONDS_PER_MINUTE
        val sign = if (deltaMs >= 0L) "+" else "-"
        return String.format(Locale.US, "%s%02d:%02d", sign, minutes, seconds)
    }

    fun formatSpeed(speed: Float): String {
        val whole = speed.toInt()
        if (abs(speed - whole) < SPEED_FORMAT_TOLERANCE) {
            return whole.toString()
        }
        val formatted = String.format(Locale.US, "%.2f", speed)
        return formatted.trimEnd('0').trimEnd('.')
    }
}
