/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoGestureMathTest {

    @Test
    fun calculateSeekDeltaCapsLongVideoScrubRange() {
        val delta = VideoGestureMath.calculateSeekDeltaMs(
            dragDistancePx = 500f,
            viewWidthPx = 1000,
            durationMs = 600_000L
        )
        assertEquals(45_000L, delta)
    }

    @Test
    fun calculateSeekDeltaUsesMinimumRangeForShortClips() {
        val delta = VideoGestureMath.calculateSeekDeltaMs(
            dragDistancePx = -500f,
            viewWidthPx = 1000,
            durationMs = 5_000L
        )
        assertEquals(-7_500L, delta)
    }

    @Test
    fun clampPositionBoundsBetweenZeroAndDuration() {
        assertEquals(0L, VideoGestureMath.clampPositionMs(-500L, 10_000L))
        assertEquals(10_000L, VideoGestureMath.clampPositionMs(25_000L, 10_000L))
        assertEquals(4_000L, VideoGestureMath.clampPositionMs(4_000L, 10_000L))
        assertEquals(0L, VideoGestureMath.clampPositionMs(-100L, -1L))
    }

    @Test
    fun clampScaleRespectsBounds() {
        assertEquals(VideoGestureMath.MIN_SCALE, VideoGestureMath.clampScale(0.5f), 0.0001f)
        assertEquals(VideoGestureMath.MAX_SCALE, VideoGestureMath.clampScale(8.0f), 0.0001f)
        assertEquals(2.5f, VideoGestureMath.clampScale(2.5f), 0.0001f)
    }

    @Test
    fun clampTranslationPreventsPanningPastVideoEdges() {
        assertEquals(0f, VideoGestureMath.clampTranslation(200f, 1000f, 1000f, 1f), 0.0001f)
        assertEquals(500f, VideoGestureMath.clampTranslation(900f, 1000f, 1000f, 2f), 0.0001f)
        assertEquals(-500f, VideoGestureMath.clampTranslation(-900f, 1000f, 1000f, 2f), 0.0001f)
    }

    @Test
    fun resolveDoubleTapZoneSplitsLeftCenterRight() {
        assertEquals(DoubleTapZone.LEFT, VideoGestureMath.resolveDoubleTapZone(100f, 1000))
        assertEquals(DoubleTapZone.CENTER, VideoGestureMath.resolveDoubleTapZone(500f, 1000))
        assertEquals(DoubleTapZone.RIGHT, VideoGestureMath.resolveDoubleTapZone(900f, 1000))
    }

    @Test
    fun formatsTimestampsAndDeltasAndSpeeds() {
        assertEquals("01:05", VideoGestureMath.formatTimestamp(65_000L, 120_000L))
        assertEquals("01:02:03", VideoGestureMath.formatTimestamp(3_723_000L, 4_000_000L))
        assertEquals("+00:15", VideoGestureMath.formatSeekDelta(15_000L))
        assertEquals("-01:10", VideoGestureMath.formatSeekDelta(-70_000L))
        assertEquals("1", VideoGestureMath.formatSpeed(1.0f))
        assertEquals("1.25", VideoGestureMath.formatSpeed(1.25f))
        assertEquals("1.5", VideoGestureMath.formatSpeed(1.5f))
        assertEquals("2", VideoGestureMath.formatSpeed(2.0f))
    }
}
