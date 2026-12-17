/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.username

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.freeway.R as FreewayR

class ChangeUsernameStatePreviewParam : PreviewParameterProvider<ChangeUsernameState> {
    override val values: Sequence<ChangeUsernameState>
        get() = sequenceOf(
            aChangeUsernameState(),
            aChangeUsernameState(username = "1a", problem = FreewayR.string.freeway_username_invalid, canSave = false),
            aChangeUsernameState(saveAction = AsyncAction.Loading, canSave = false),
            aChangeUsernameState(saveAction = AsyncAction.Failure(Exception("Unavailable"))),
            aChangeUsernameState(username = "maria", problem = FreewayR.string.freeway_username_taken, canSave = false),
        )
}

fun aChangeUsernameState(
    username: String = "maria.4821",
    problem: Int? = null,
    canSave: Boolean = true,
    saveAction: AsyncAction<Unit> = AsyncAction.Uninitialized,
    eventSink: (ChangeUsernameEvent) -> Unit = {},
) = ChangeUsernameState(
    username = username,
    problem = problem,
    canSave = canSave,
    saveAction = saveAction,
    eventSink = eventSink,
)
