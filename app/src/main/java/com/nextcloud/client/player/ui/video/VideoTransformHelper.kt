/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import android.view.TextureView
import android.view.View
import com.nextcloud.client.player.model.state.VideoSize
import kotlin.math.abs

class VideoTransformHelper(private val textureView: TextureView, private val gestureView: VideoPlayerGestureView) {
    companion object {
        private const val SCALE_RESET_EPSILON = 0.001f
    }

    var resizeMode: VideoResizeMode = VideoResizeMode.FIT
        private set

    var currentScale: Float = VideoGestureMath.MIN_SCALE
        private set

    private var panX = 0f
    private var panY = 0f

    fun cycleResizeMode(): VideoResizeMode {
        resizeMode = resizeMode.next()
        reset()
        return resizeMode
    }

    fun applyVideoSize(videoSize: VideoSize) {
        val container = textureView.parent as? View ?: return
        val dims = VideoSurfaceSizer.compute(
            containerWidth = container.width,
            containerHeight = container.height,
            videoWidth = videoSize.width,
            videoHeight = videoSize.height,
            mode = resizeMode
        ) ?: return

        val params = textureView.layoutParams
        if (params.width != dims.width || params.height != dims.height) {
            params.width = dims.width
            params.height = dims.height
            textureView.layoutParams = params
        }
        clampAndApplyTransform()
    }

    fun scaleBy(scaleFactor: Float): Float {
        currentScale = VideoGestureMath.clampScale(currentScale * scaleFactor)
        gestureView.isZoomed = currentScale > VideoGestureMath.ZOOMED_THRESHOLD
        if (abs(currentScale - VideoGestureMath.MIN_SCALE) < SCALE_RESET_EPSILON) {
            panX = 0f
            panY = 0f
        }
        clampAndApplyTransform()
        return currentScale
    }

    fun panBy(dx: Float, dy: Float) {
        if (currentScale <= VideoGestureMath.ZOOMED_THRESHOLD) return
        panX += dx
        panY += dy
        clampAndApplyTransform()
    }

    fun reset() {
        currentScale = VideoGestureMath.MIN_SCALE
        panX = 0f
        panY = 0f
        gestureView.isZoomed = false
        textureView.scaleX = VideoGestureMath.MIN_SCALE
        textureView.scaleY = VideoGestureMath.MIN_SCALE
        textureView.translationX = 0f
        textureView.translationY = 0f
    }

    private fun clampAndApplyTransform() {
        val container = textureView.parent as? View
        val containerWidth = container?.width?.toFloat() ?: 0f
        val containerHeight = container?.height?.toFloat() ?: 0f
        val contentWidth = textureView.width.toFloat()
        val contentHeight = textureView.height.toFloat()

        panX = VideoGestureMath.clampTranslation(panX, contentWidth, containerWidth, currentScale)
        panY = VideoGestureMath.clampTranslation(panY, contentHeight, containerHeight, currentScale)

        textureView.scaleX = currentScale
        textureView.scaleY = currentScale
        textureView.translationX = panX
        textureView.translationY = panY
    }
}
