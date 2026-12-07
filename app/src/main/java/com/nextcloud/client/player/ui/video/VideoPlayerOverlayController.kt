/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import android.content.res.ColorStateList
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import com.nextcloud.client.player.media3.PlaybackModel
import com.nextcloud.client.player.model.state.PlaybackState
import com.nextcloud.client.player.model.state.PlayerState
import com.nextcloud.client.player.model.state.VideoSize
import com.nextcloud.client.player.util.PlayerUtil.isPictureInPictureAllowed
import com.nextcloud.utils.extensions.setVisibilityWithAnimation
import com.owncloud.android.R
import com.owncloud.android.databinding.PreviewPlaybackFragmentBinding
import com.owncloud.android.ui.preview.media.PreviewMediaActivity
import com.owncloud.android.utils.theme.ViewThemeUtils
import kotlin.math.abs
import kotlin.math.max

@OptIn(UnstableApi::class)
class VideoPlayerOverlayController(
    private val fragment: Fragment,
    private val binding: PreviewPlaybackFragmentBinding,
    private val playbackModel: PlaybackModel,
    private val viewThemeUtils: ViewThemeUtils,
    private val activityProvider: () -> PreviewMediaActivity?,
    private val isCurrentItemProvider: () -> Boolean
) : VideoPlayerGestureListener {

    companion object {
        private const val CONTROLS_AUTO_HIDE_MS = 3500L
        private const val SUBTITLE_PADDING_WITH_CONTROLS = 0.22f
        private const val SUBTITLE_PADDING_FULLSCREEN = 0.06f
        private const val SPEED_COMPARE_EPSILON = 0.01f
    }

    private val context = fragment.requireContext()
    private val handler = Handler(Looper.getMainLooper())
    private val systemControls = VideoSystemControlHelper(context)
    private val transform = VideoTransformHelper(binding.textureView, binding.gestureView)
    private val hud = VideoGestureHud(binding) { accumulatedDoubleTapMs = 0L }

    private val serverPrimaryTint: ColorStateList by lazy {
        ColorStateList.valueOf(viewThemeUtils.getScheme(context).sourceColorArgb)
    }
    private val defaultIconTint: ColorStateList by lazy {
        ColorStateList.valueOf(ContextCompat.getColor(context, R.color.player_default_icon_color))
    }

    private var isLocked = false
    private var isPlaying = false
    private var isScrubbing = false
    private var isDialogOpen = false
    private var currentPositionMs = 0L
    private var currentDurationMs = 0L
    private var currentSpeed = VideoGestureMath.DEFAULT_SPEED
    private var speedBeforeBoost: Float? = null
    private var seekStartPositionMs = 0L
    private var accumulatedDoubleTapMs = 0L
    private var lastDoubleTapForward: Boolean? = null

    private val autoHideRunnable = Runnable {
        if (!canAutoHide()) return@Runnable
        setControlsVisible(visible = false, animated = true)
        activityProvider()?.setFullScreen(true)
    }

    init {
        setupViews()
    }

    private fun setupViews() {
        binding.videoActionBar.isVisible = true
        binding.subtitleView.isVisible = true
        binding.subtitleView.setUserDefaultStyle()
        binding.subtitleView.setUserDefaultTextSize()
        binding.btnPip.isVisible = context.isPictureInPictureAllowed()
        binding.gestureView.listener = this
        binding.gestureView.isGesturesEnabled = true

        binding.btnLock.setOnClickListener { toggleLock(true) }
        binding.unlockButton.setOnClickListener { toggleLock(false) }
        binding.btnSpeed.setOnClickListener { openSpeedDialog() }
        binding.btnAudioTrack.setOnClickListener { openAudioTrackDialog() }
        binding.btnSubtitles.setOnClickListener { openSubtitleDialog() }
        binding.btnResizeMode.setOnClickListener { cycleResizeMode() }
        binding.btnRotate.setOnClickListener {
            activityProvider()?.toggleVideoOrientation()
            scheduleAutoHide()
        }
        binding.btnPip.setOnClickListener {
            cancelAutoHide()
            activityProvider()?.enterPictureInPicture()
        }

        binding.playerControlView.onUserInteraction = { scheduleAutoHide() }
        binding.playerControlView.onScrubbingChanged = { scrubbing ->
            isScrubbing = scrubbing
            if (scrubbing) cancelAutoHide() else scheduleAutoHide()
        }

        updateSpeedButton(VideoGestureMath.DEFAULT_SPEED)
        updateSubtitleButton(playbackModel.currentTracks, playbackModel.trackSelectionParameters)
    }

    fun onStart() {
        onCues(playbackModel.currentCues)
    }

    fun onPause() {
        cancelAutoHide()
        restoreSpeedAfterBoost()
        systemControls.restoreBrightness(fragment.activity?.window)
        hud.hideAll()
    }

    fun onDestroyView() {
        cancelAutoHide()
        restoreSpeedAfterBoost()
        systemControls.restoreBrightness(fragment.activity?.window)
        hud.hideAll()
        binding.gestureView.listener = null
        binding.playerControlView.onUserInteraction = null
        binding.playerControlView.onScrubbingChanged = null
    }

    fun onPictureInPictureChanged(inPipMode: Boolean) {
        if (inPipMode) {
            cancelAutoHide()
            isLocked = false
            binding.gestureView.isLocked = false
            transform.reset()
            hud.hideAll()
        }
        val showControls = !inPipMode && !isLocked && activityProvider()?.isActionBarVisible == true
        setControlsVisible(visible = showControls, animated = false)
    }

    fun onCues(cueGroup: CueGroup) {
        binding.subtitleView.setCues(cueGroup.cues)
    }

    fun render(state: PlaybackState?, isCurrentItem: Boolean, inPipMode: Boolean) {
        val itemState = state?.currentItemState?.takeIf { isCurrentItem }
        binding.bufferingIndicator.isVisible = isCurrentItem && itemState?.isBuffering == true
        isPlaying = itemState?.playerState == PlayerState.PLAYING
        currentDurationMs = itemState?.maxTimeInMilliseconds ?: 0L
        currentPositionMs = itemState?.currentTimeInMilliseconds ?: 0L
        currentSpeed = itemState?.playbackSpeed ?: VideoGestureMath.DEFAULT_SPEED

        binding.gestureView.isGesturesEnabled = isCurrentItem && !inPipMode
        val barsHidden = activityProvider()?.isActionBarVisible == false
        val canScrub = isPlaying || currentPositionMs > 0L || barsHidden
        binding.gestureView.isHorizontalSeekEnabled = isCurrentItem && canScrub

        if (!isCurrentItem) {
            cancelAutoHide()
            restoreSpeedAfterBoost()
            transform.reset()
            hud.hideAll()
            return
        }

        updateSpeedButton(currentSpeed)
        updateSubtitleButton(playbackModel.currentTracks, playbackModel.trackSelectionParameters)
        syncControlsVisibility(inPipMode)
    }

    fun applyVideoSize(videoSize: VideoSize) = transform.applyVideoSize(videoSize)

    fun syncControlsVisibility(inPipMode: Boolean) {
        if (inPipMode || isLocked) {
            setControlsVisible(visible = false, animated = false)
            return
        }
        if (activityProvider()?.isActionBarVisible == true) {
            setControlsVisible(visible = true, animated = false)
            scheduleAutoHide()
        }
    }

    override fun onSingleTap() {
        val activity = activityProvider() ?: return
        val nextShow = !activity.isActionBarVisible
        setControlsVisible(visible = nextShow, animated = true)
        activity.setFullScreen(!nextShow)
        if (nextShow) scheduleAutoHide() else cancelAutoHide()
    }

    override fun onLockedTap() = hud.showUnlockButton()

    override fun onDoubleTapSeek(deltaMs: Long, isForward: Boolean) {
        if (!isCurrentItemProvider()) return
        accumulatedDoubleTapMs = if (lastDoubleTapForward == isForward) accumulatedDoubleTapMs + deltaMs else deltaMs
        lastDoubleTapForward = isForward
        playbackModel.seekBy(deltaMs)
        hud.showDoubleTap(accumulatedDoubleTapMs, isForward)
        scheduleAutoHide()
    }

    override fun onDoubleTapCenter() {
        if (!isCurrentItemProvider()) return
        playbackModel.togglePlayPause()
        scheduleAutoHide()
    }

    override fun onSeekStart() {
        cancelAutoHide()
        seekStartPositionMs = currentPositionMs
    }

    override fun onSeekDrag(dragDistancePx: Float, viewWidthPx: Int) {
        val delta = VideoGestureMath.calculateSeekDeltaMs(dragDistancePx, viewWidthPx, currentDurationMs)
        val target = VideoGestureMath.clampPositionMs(seekStartPositionMs + delta, currentDurationMs)
        hud.showSeekPreview(target - seekStartPositionMs, target, currentDurationMs)
    }

    override fun onSeekCommit(dragDistancePx: Float, viewWidthPx: Int) {
        val delta = VideoGestureMath.calculateSeekDeltaMs(dragDistancePx, viewWidthPx, currentDurationMs)
        val target = VideoGestureMath.clampPositionMs(seekStartPositionMs + delta, currentDurationMs)
        playbackModel.seekToPosition(target)
        hud.hideSeekPreview()
        scheduleAutoHide()
    }

    override fun onSeekCancel() {
        hud.hideSeekPreview()
        scheduleAutoHide()
    }

    override fun onBrightnessDrag(deltaFraction: Float) {
        cancelAutoHide()
        hud.showBrightness(systemControls.adjustBrightness(fragment.activity?.window, deltaFraction))
    }

    override fun onVolumeDrag(deltaFraction: Float) {
        cancelAutoHide()
        hud.showVolume(systemControls.adjustVolume(deltaFraction))
    }

    override fun onScaleChanged(scaleFactor: Float) {
        cancelAutoHide()
        val scale = transform.scaleBy(scaleFactor)
        hud.showInfoToast(context.getString(R.string.player_zoom_label, scale))
    }

    override fun onPan(dx: Float, dy: Float) = transform.panBy(dx, dy)

    override fun onSpeedBoostStart() {
        if (!isCurrentItemProvider()) return
        cancelAutoHide()
        if (speedBeforeBoost == null) speedBeforeBoost = currentSpeed
        playbackModel.setPlaybackSpeed(max(VideoGestureMath.SPEED_BOOST_MULTIPLIER, currentSpeed))
        hud.showSpeedBoost(true)
    }

    override fun onSpeedBoostEnd() {
        restoreSpeedAfterBoost()
        hud.showSpeedBoost(false)
        scheduleAutoHide()
    }

    override fun onGestureEnd() {
        systemControls.endGesture()
        hud.scheduleHideLevelHud()
        scheduleAutoHide()
    }

    private fun toggleLock(lock: Boolean) {
        isLocked = lock
        binding.gestureView.isLocked = lock
        if (lock) {
            cancelAutoHide()
            setControlsVisible(visible = false, animated = false)
            activityProvider()?.setFullScreen(true)
            hud.showUnlockButton()
        } else {
            hud.hideUnlockButton()
            setControlsVisible(visible = true, animated = true)
            activityProvider()?.setFullScreen(false)
            scheduleAutoHide()
        }
    }

    private fun openSpeedDialog() {
        cancelAutoHide()
        isDialogOpen = true
        VideoPlayerDialogs.showSpeedDialog(context, currentSpeed, playbackModel::setPlaybackSpeed) {
            isDialogOpen = false
            scheduleAutoHide()
        }
    }

    private fun openAudioTrackDialog() {
        cancelAutoHide()
        isDialogOpen = true
        val tracks = playbackModel.currentTracks
        val options = VideoTrackSelector.extractTracks(tracks, C.TRACK_TYPE_AUDIO) { index ->
            context.getString(R.string.player_track_audio_fallback, index)
        }
        VideoPlayerDialogs.showAudioTrackDialog(
            context,
            options,
            onSelected = { option ->
                val params = playbackModel.trackSelectionParameters ?: return@showAudioTrackDialog
                playbackModel.setTrackSelectionParameters(
                    VideoTrackSelector.selectTrack(params, tracks, C.TRACK_TYPE_AUDIO, option)
                )
            },
            onDismiss = {
                isDialogOpen = false
                scheduleAutoHide()
            }
        )
    }

    private fun openSubtitleDialog() {
        cancelAutoHide()
        isDialogOpen = true
        val tracks = playbackModel.currentTracks
        val options = VideoTrackSelector.extractTracks(tracks, C.TRACK_TYPE_TEXT) { index ->
            context.getString(R.string.player_track_subtitle_fallback, index)
        }
        val isDisabled = playbackModel.trackSelectionParameters?.disabledTrackTypes?.contains(C.TRACK_TYPE_TEXT) == true
        VideoPlayerDialogs.showSubtitleDialog(
            context,
            options,
            isDisabled,
            onSelected = { option ->
                val params = playbackModel.trackSelectionParameters ?: return@showSubtitleDialog
                playbackModel.setTrackSelectionParameters(
                    VideoTrackSelector.selectTrack(params, tracks, C.TRACK_TYPE_TEXT, option)
                )
            },
            onDisable = {
                val params = playbackModel.trackSelectionParameters ?: return@showSubtitleDialog
                playbackModel.setTrackSelectionParameters(
                    VideoTrackSelector.disableTrackType(params, C.TRACK_TYPE_TEXT)
                )
            },
            onDismiss = {
                isDialogOpen = false
                scheduleAutoHide()
            }
        )
    }

    private fun cycleResizeMode() {
        val nextMode = transform.cycleResizeMode()
        playbackModel.state?.currentItemState?.videoSize?.let(::applyVideoSize)
        hud.showInfoToast(context.getString(nextMode.labelRes))
        scheduleAutoHide()
    }

    private fun updateSpeedButton(speed: Float) {
        binding.btnSpeed.text = context.getString(R.string.player_speed_label, VideoGestureMath.formatSpeed(speed))
        val isCustomSpeed = abs(speed - VideoGestureMath.DEFAULT_SPEED) > SPEED_COMPARE_EPSILON
        val tint = if (isCustomSpeed) serverPrimaryTint else defaultIconTint
        binding.btnSpeed.setTextColor(tint)
        binding.btnSpeed.iconTint = tint
    }

    private fun updateSubtitleButton(tracks: Tracks, params: TrackSelectionParameters?) {
        val hasTextTracks = tracks.groups.any { it.type == C.TRACK_TYPE_TEXT }
        val isDisabled = params?.disabledTrackTypes?.contains(C.TRACK_TYPE_TEXT) == true
        val hasSelected = tracks.groups.any { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
        binding.btnSubtitles.iconTint = if (hasTextTracks && !isDisabled && hasSelected) {
            serverPrimaryTint
        } else {
            defaultIconTint
        }
    }

    private fun setControlsVisible(visible: Boolean, animated: Boolean) {
        binding.bottomControlsContainer.animate().cancel()
        binding.topScrim.animate().cancel()
        if (animated) {
            binding.bottomControlsContainer.setVisibilityWithAnimation(visible)
            binding.topScrim.setVisibilityWithAnimation(visible)
        } else {
            binding.bottomControlsContainer.alpha = 1f
            binding.topScrim.alpha = 1f
            binding.bottomControlsContainer.isVisible = visible
            binding.topScrim.isVisible = visible
        }
        val subtitlePadding = if (visible) SUBTITLE_PADDING_WITH_CONTROLS else SUBTITLE_PADDING_FULLSCREEN
        binding.subtitleView.setBottomPaddingFraction(subtitlePadding)
    }

    private fun restoreSpeedAfterBoost() {
        val previous = speedBeforeBoost ?: return
        speedBeforeBoost = null
        playbackModel.setPlaybackSpeed(previous)
    }

    private fun canAutoHide(): Boolean = isPlaying &&
        !isLocked &&
        !isScrubbing &&
        !isDialogOpen &&
        fragment.activity?.isInPictureInPictureMode != true &&
        activityProvider()?.isActionBarVisible == true

    private fun scheduleAutoHide() {
        cancelAutoHide()
        if (canAutoHide()) {
            handler.postDelayed(autoHideRunnable, CONTROLS_AUTO_HIDE_MS)
        }
    }

    private fun cancelAutoHide() {
        handler.removeCallbacks(autoHideRunnable)
    }
}
