/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.username

sealed interface ChangeUsernameEvent {
    data class UpdateUsername(val username: String) : ChangeUsernameEvent
    data object Save : ChangeUsernameEvent
    data object CloseDialog : ChangeUsernameEvent
}
