/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoSurfaceSizerTest {

    @Test
    fun returnsNullForInvalidDimensions() {
        assertNull(VideoSurfaceSizer.compute(0, 1080, 1920, 1080, VideoResizeMode.FIT))
        assertNull(VideoSurfaceSizer.compute(1080, 0, 1920, 1080, VideoResizeMode.FIT))
        assertNull(VideoSurfaceSizer.compute(1080, 1920, 0, 1080, VideoResizeMode.FIT))
        assertNull(VideoSurfaceSizer.compute(1080, 1920, 1920, -1, VideoResizeMode.FIT))
    }

    @Test
    fun fitLetterboxesLandscapeVideoInPortraitContainer() {
        val result = VideoSurfaceSizer.compute(1080, 1920, 1920, 1080, VideoResizeMode.FIT)
        assertEquals(SurfaceDimensions(1080, 608), result)
    }

    @Test
    fun fitPillarboxesPortraitVideoInLandscapeContainer() {
        val result = VideoSurfaceSizer.compute(1920, 1080, 1080, 1920, VideoResizeMode.FIT)
        assertEquals(SurfaceDimensions(608, 1080), result)
    }

    @Test
    fun fillCropsLandscapeVideoInPortraitContainer() {
        val result = VideoSurfaceSizer.compute(1080, 1920, 1920, 1080, VideoResizeMode.FILL)
        assertEquals(SurfaceDimensions(3413, 1920), result)
    }

    @Test
    fun stretchMatchesContainerDimensions() {
        val result = VideoSurfaceSizer.compute(1080, 1920, 1280, 720, VideoResizeMode.STRETCH)
        assertEquals(SurfaceDimensions(1080, 1920), result)
    }

    @Test
    fun ratio16By9ForcesWidescreenInsideSquareContainer() {
        val result = VideoSurfaceSizer.compute(1000, 1000, 400, 300, VideoResizeMode.RATIO_16_9)
        assertEquals(SurfaceDimensions(1000, 563), result)
    }

    @Test
    fun ratio4By3ForcesClassicAspectInsideLandscapeContainer() {
        val result = VideoSurfaceSizer.compute(1920, 1080, 1920, 1080, VideoResizeMode.RATIO_4_3)
        assertEquals(SurfaceDimensions(1440, 1080), result)
    }

    @Test
    fun resizeModeCyclesInOrder() {
        var mode = VideoResizeMode.FIT
        val visited = mutableListOf<VideoResizeMode>()
        repeat(VideoResizeMode.entries.size) {
            visited.add(mode)
            mode = mode.next()
        }
        assertEquals(VideoResizeMode.entries, visited)
        assertEquals(VideoResizeMode.FIT, mode)
    }
}
