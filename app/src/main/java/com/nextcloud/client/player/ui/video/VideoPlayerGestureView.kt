/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import android.widget.FrameLayout
import com.owncloud.android.R
import kotlin.math.abs

class VideoPlayerGestureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var listener: VideoPlayerGestureListener? = null
    var isLocked: Boolean = false
    var isGesturesEnabled: Boolean = true
    var isHorizontalSeekEnabled: Boolean = false
    var isZoomed: Boolean = false

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val edgeExclusionPx = resources.getDimension(R.dimen.player_gesture_edge_exclusion)
    private val topExclusionPx = resources.getDimension(R.dimen.player_gesture_top_exclusion)

    private var gestureMode = VideoGestureMode.NONE
    private var startedInExclusionZone = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isLocked) {
                    listener?.onLockedTap()
                } else {
                    listener?.onSingleTap()
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!isGesturesEnabled || isLocked) return false
                when (VideoGestureMath.resolveDoubleTapZone(e.x, width)) {
                    DoubleTapZone.LEFT -> listener?.onDoubleTapSeek(-VideoGestureMath.DOUBLE_TAP_SEEK_MS, false)
                    DoubleTapZone.RIGHT -> listener?.onDoubleTapSeek(VideoGestureMath.DOUBLE_TAP_SEEK_MS, true)
                    DoubleTapZone.CENTER -> listener?.onDoubleTapCenter()
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (!isGesturesEnabled || isLocked || startedInExclusionZone) return
                if (gestureMode != VideoGestureMode.NONE) return
                gestureMode = VideoGestureMode.SPEED_BOOST
                parent?.requestDisallowInterceptTouchEvent(true)
                listener?.onSpeedBoostStart()
            }
        }
    )

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                if (!isGesturesEnabled || isLocked) return false
                if (gestureMode == VideoGestureMode.SEEK) {
                    listener?.onSeekCancel()
                }
                gestureMode = VideoGestureMode.SCALE
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (!isGesturesEnabled || isLocked) return false
                listener?.onScaleChanged(detector.scaleFactor)
                return true
            }
        }
    )

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false

        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        if (isLocked) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                parent?.requestDisallowInterceptTouchEvent(true)
            } else if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> handleActionDown(event)
            MotionEvent.ACTION_MOVE -> handleActionMove(event)
            MotionEvent.ACTION_POINTER_UP -> handlePointerUp(event)
            MotionEvent.ACTION_UP -> handleActionEnd(event, isCancel = false)
            MotionEvent.ACTION_CANCEL -> handleActionEnd(event, isCancel = true)
        }
        return true
    }

    private fun handleActionDown(event: MotionEvent) {
        gestureMode = VideoGestureMode.NONE
        activePointerId = event.getPointerId(0)
        downX = event.x
        downY = event.y
        lastX = downX
        lastY = downY
        startedInExclusionZone = isInExclusionZone(downX, downY)
        if (isZoomed || event.pointerCount > 1) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
    }

    private fun handleActionMove(event: MotionEvent) {
        if (!isGesturesEnabled || startedInExclusionZone || scaleDetector.isInProgress) return
        if (event.pointerCount > 1) {
            parent?.requestDisallowInterceptTouchEvent(true)
            return
        }

        val pointerIndex = event.findPointerIndex(activePointerId)
        if (pointerIndex < 0) return

        val x = event.getX(pointerIndex)
        val y = event.getY(pointerIndex)

        if (gestureMode == VideoGestureMode.NONE) {
            classifyDragMode(x, y)
        }

        dispatchDragMove(x, y)
        lastX = x
        lastY = y
    }

    private fun classifyDragMode(x: Float, y: Float) {
        val totalDx = x - downX
        val totalDy = y - downY
        if (abs(totalDx) < touchSlop && abs(totalDy) < touchSlop) return

        if (abs(totalDx) >= abs(totalDy)) {
            if (isZoomed) {
                gestureMode = VideoGestureMode.PAN
                parent?.requestDisallowInterceptTouchEvent(true)
            } else if (isHorizontalSeekEnabled) {
                gestureMode = VideoGestureMode.SEEK
                parent?.requestDisallowInterceptTouchEvent(true)
                listener?.onSeekStart()
            }
            return
        }

        gestureMode = if (downX < width / 2f) {
            VideoGestureMode.BRIGHTNESS
        } else {
            VideoGestureMode.VOLUME
        }
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    private fun dispatchDragMove(x: Float, y: Float) {
        when (gestureMode) {
            VideoGestureMode.SEEK -> listener?.onSeekDrag(x - downX, width)

            VideoGestureMode.BRIGHTNESS -> {
                val delta = computeVerticalDeltaFraction(y - lastY)
                if (delta != 0f) listener?.onBrightnessDrag(delta)
            }

            VideoGestureMode.VOLUME -> {
                val delta = computeVerticalDeltaFraction(y - lastY)
                if (delta != 0f) listener?.onVolumeDrag(delta)
            }

            VideoGestureMode.PAN -> listener?.onPan(x - lastX, y - lastY)

            VideoGestureMode.NONE, VideoGestureMode.SCALE, VideoGestureMode.SPEED_BOOST -> Unit
        }
    }

    private fun handlePointerUp(event: MotionEvent) {
        val pointerIndex = event.actionIndex
        if (event.getPointerId(pointerIndex) != activePointerId) return
        val newIndex = if (pointerIndex == 0) 1 else 0
        if (newIndex < event.pointerCount) {
            activePointerId = event.getPointerId(newIndex)
            lastX = event.getX(newIndex)
            lastY = event.getY(newIndex)
        }
    }

    private fun handleActionEnd(event: MotionEvent, isCancel: Boolean) {
        when (gestureMode) {
            VideoGestureMode.SEEK -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                val endX = if (pointerIndex >= 0) event.getX(pointerIndex) else lastX
                if (isCancel) {
                    listener?.onSeekCancel()
                } else {
                    listener?.onSeekCommit(endX - downX, width)
                }
            }

            VideoGestureMode.SPEED_BOOST -> listener?.onSpeedBoostEnd()

            else -> Unit
        }

        if (gestureMode != VideoGestureMode.NONE) {
            listener?.onGestureEnd()
        } else if (!isCancel) {
            performClick()
        }

        gestureMode = VideoGestureMode.NONE
        activePointerId = MotionEvent.INVALID_POINTER_ID
        startedInExclusionZone = false
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    private fun computeVerticalDeltaFraction(dy: Float): Float {
        if (height <= 0) return 0f
        return -dy / height.toFloat()
    }

    private fun isInExclusionZone(x: Float, y: Float): Boolean {
        val nearHorizontalEdge = x < edgeExclusionPx || x > width - edgeExclusionPx
        val nearTopEdge = y < topExclusionPx
        return nearHorizontalEdge || nearTopEdge
    }
}
