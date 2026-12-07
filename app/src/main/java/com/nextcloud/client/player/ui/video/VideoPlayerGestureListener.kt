/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

interface VideoPlayerGestureListener {
    fun onSingleTap()
    fun onLockedTap()
    fun onDoubleTapSeek(deltaMs: Long, isForward: Boolean)
    fun onDoubleTapCenter()
    fun onSeekStart()
    fun onSeekDrag(dragDistancePx: Float, viewWidthPx: Int)
    fun onSeekCommit(dragDistancePx: Float, viewWidthPx: Int)
    fun onSeekCancel()
    fun onBrightnessDrag(deltaFraction: Float)
    fun onVolumeDrag(deltaFraction: Float)
    fun onScaleChanged(scaleFactor: Float)
    fun onPan(dx: Float, dy: Float)
    fun onSpeedBoostStart()
    fun onSpeedBoostEnd()
    fun onGestureEnd()
}
