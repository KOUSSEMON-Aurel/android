/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.media3

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.text.CueGroup
import com.nextcloud.client.player.util.PeriodicAction
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class PlaybackModelPlayerListenerTest {

    @Test
    fun notifiesUpdateOnSpeedAndSeekDiscontinuityAndForwardsCues() {
        var updates = 0
        var receivedCues: CueGroup? = null
        val periodicAction: PeriodicAction = mock()
        val listener = PlaybackModelPlayerListener(
            checkProgressPeriodicAction = periodicAction,
            onPlaybackUpdate = { updates++ },
            onPlaybackError = {},
            onPlaylistChanged = {},
            onCuesChanged = { receivedCues = it }
        )

        listener.onPlaybackParametersChanged(PlaybackParameters(1.5f))
        listener.onPositionDiscontinuity(
            Player.PositionInfo(null, 0, null, null, 0, 0L, 0L, -1, -1),
            Player.PositionInfo(null, 0, null, null, 0, 10_000L, 10_000L, -1, -1),
            Player.DISCONTINUITY_REASON_SEEK
        )
        listener.onCues(CueGroup.EMPTY_TIME_ZERO)

        assertEquals(2, updates)
        assertEquals(CueGroup.EMPTY_TIME_ZERO, receivedCues)
    }
}
