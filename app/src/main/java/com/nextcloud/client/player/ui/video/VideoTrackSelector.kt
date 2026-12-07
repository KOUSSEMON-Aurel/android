/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import java.util.Locale

@OptIn(UnstableApi::class)
object VideoTrackSelector {
    private const val UNDETERMINED_LANGUAGE = "und"

    fun extractTracks(tracks: Tracks, trackType: Int, fallbackLabel: (Int) -> String): List<VideoTrackOption> =
        buildList {
            var displayIndex = 1
            tracks.groups.forEachIndexed { groupIndex, group ->
                if (group.type != trackType) return@forEachIndexed
                for (trackIndex in 0 until group.length) {
                    if (!group.isTrackSupported(trackIndex)) continue
                    val format = group.getTrackFormat(trackIndex)
                    val label = buildTrackLabel(format, trackType, fallbackLabel(displayIndex))
                    add(
                        VideoTrackOption(
                            groupIndex = groupIndex,
                            trackIndex = trackIndex,
                            label = label,
                            isSelected = group.isTrackSelected(trackIndex)
                        )
                    )
                    displayIndex++
                }
            }
        }

    fun selectTrack(
        current: TrackSelectionParameters,
        tracks: Tracks,
        trackType: Int,
        option: VideoTrackOption
    ): TrackSelectionParameters {
        val group = tracks.groups.getOrNull(option.groupIndex) ?: return current
        return current.buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun disableTrackType(current: TrackSelectionParameters, trackType: Int): TrackSelectionParameters =
        current.buildUpon()
            .setTrackTypeDisabled(trackType, true)
            .clearOverridesOfType(trackType)
            .build()

    private fun buildTrackLabel(format: Format, trackType: Int, fallback: String): String {
        val parts = mutableListOf<String>()
        format.label?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        format.language
            ?.takeIf { it.isNotBlank() && it != UNDETERMINED_LANGUAGE }
            ?.let { code ->
                val display = Locale.forLanguageTag(code).displayLanguage
                val langName = display.takeIf { it.isNotBlank() } ?: code
                if (parts.none { it.equals(langName, ignoreCase = true) }) {
                    parts.add(langName)
                }
            }

        if (trackType == C.TRACK_TYPE_AUDIO && format.channelCount > 0) {
            parts.add("${format.channelCount}ch")
        }

        return if (parts.isEmpty()) fallback else parts.joinToString(" • ")
    }
}
