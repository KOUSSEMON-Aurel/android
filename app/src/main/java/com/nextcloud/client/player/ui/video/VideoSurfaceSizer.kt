/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import kotlin.math.roundToInt

object VideoSurfaceSizer {
    private const val ASPECT_16_9_WIDTH = 16f
    private const val ASPECT_16_9_HEIGHT = 9f
    private const val ASPECT_4_3_WIDTH = 4f
    private const val ASPECT_4_3_HEIGHT = 3f
    private const val ASPECT_16_9 = ASPECT_16_9_WIDTH / ASPECT_16_9_HEIGHT
    private const val ASPECT_4_3 = ASPECT_4_3_WIDTH / ASPECT_4_3_HEIGHT

    fun compute(
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        mode: VideoResizeMode
    ): SurfaceDimensions? {
        val invalidContainer = containerWidth <= 0 || containerHeight <= 0
        val invalidVideo = videoWidth <= 0 || videoHeight <= 0
        if (invalidContainer || invalidVideo) {
            return null
        }

        return when (mode) {
            VideoResizeMode.FIT -> fitAspectRatio(
                containerWidth,
                containerHeight,
                videoWidth.toFloat() / videoHeight.toFloat()
            )

            VideoResizeMode.FILL -> fillAspectRatio(
                containerWidth,
                containerHeight,
                videoWidth.toFloat() / videoHeight.toFloat()
            )

            VideoResizeMode.STRETCH -> SurfaceDimensions(containerWidth, containerHeight)

            VideoResizeMode.RATIO_16_9 -> fitAspectRatio(containerWidth, containerHeight, ASPECT_16_9)

            VideoResizeMode.RATIO_4_3 -> fitAspectRatio(containerWidth, containerHeight, ASPECT_4_3)
        }
    }

    private fun fitAspectRatio(containerWidth: Int, containerHeight: Int, targetAspect: Float): SurfaceDimensions {
        val containerAspect = containerWidth.toFloat() / containerHeight.toFloat()
        return if (containerAspect < targetAspect) {
            SurfaceDimensions(
                width = containerWidth,
                height = (containerWidth.toFloat() / targetAspect).roundToInt().coerceAtLeast(1)
            )
        } else {
            SurfaceDimensions(
                width = (containerHeight.toFloat() * targetAspect).roundToInt().coerceAtLeast(1),
                height = containerHeight
            )
        }
    }

    private fun fillAspectRatio(containerWidth: Int, containerHeight: Int, targetAspect: Float): SurfaceDimensions {
        val containerAspect = containerWidth.toFloat() / containerHeight.toFloat()
        return if (containerAspect > targetAspect) {
            SurfaceDimensions(
                width = containerWidth,
                height = (containerWidth.toFloat() / targetAspect).roundToInt().coerceAtLeast(1)
            )
        } else {
            SurfaceDimensions(
                width = (containerHeight.toFloat() * targetAspect).roundToInt().coerceAtLeast(1),
                height = containerHeight
            )
        }
    }
}
