/*
 * Nextcloud - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.nextcloud.client.player.ui.video

import androidx.annotation.StringRes
import com.owncloud.android.R

enum class VideoResizeMode(@StringRes val labelRes: Int) {
    FIT(R.string.player_resize_mode_fit),
    FILL(R.string.player_resize_mode_fill),
    STRETCH(R.string.player_resize_mode_stretch),
    RATIO_16_9(R.string.player_resize_mode_16_9),
    RATIO_4_3(R.string.player_resize_mode_4_3);

    fun next(): VideoResizeMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}
