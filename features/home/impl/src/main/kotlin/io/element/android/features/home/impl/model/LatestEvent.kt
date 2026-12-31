/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface LatestEvent {
    data object None : LatestEvent

    data class Synced(
        val content: CharSequence?,
        /** Set when the event is only a notice like "X joined": its timestamp, so the last real message is shown instead. */
        val chatChangeTimestamp: Long? = null,
        /** Whether the message was sent by the user: their own messages are shown as written, never translated. */
        val isOwn: Boolean = false,
    ) : LatestEvent

    data class Sending(
        val content: CharSequence?,
    ) : LatestEvent

    data object Error : LatestEvent

    /** Whether the preview is the user's own message (sent or still sending), which is never translated. */
    fun isOwnMessage(): Boolean {
        return when (this) {
            is Synced -> isOwn
            is Sending -> true
            is None, is Error -> false
        }
    }

    fun content(): CharSequence? {
        return when (this) {
            is None -> null
            is Synced -> content
            is Sending -> content
            is Error -> null
        }
    }
}
