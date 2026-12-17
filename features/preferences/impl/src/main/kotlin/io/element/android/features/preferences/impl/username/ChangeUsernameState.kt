/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.username

import androidx.annotation.StringRes
import io.element.android.libraries.architecture.AsyncAction

data class ChangeUsernameState(
    val username: String,
    /** A problem with the typed username, shown under the field. */
    @StringRes val problem: Int?,
    /** True when the name is valid, free and different from the current one. */
    val canSave: Boolean,
    val saveAction: AsyncAction<Unit>,
    val eventSink: (ChangeUsernameEvent) -> Unit,
)
