/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.model

/** Where Freeway's dictation is, which decides what the composer's microphone button shows. */
enum class DictationState {
    /** Speech recognition isn't available on this phone, so there is no microphone button. */
    Unavailable,
    Idle,
    Listening,

    /** The transcript is being tidied up by the Freeway service. */
    Tidying,
}
