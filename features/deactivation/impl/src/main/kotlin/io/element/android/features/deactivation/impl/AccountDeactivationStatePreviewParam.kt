/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */


package io.element.android.features.deactivation.impl

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.architecture.AsyncAction

open class AccountDeactivationStatePreviewParam : PreviewParameterProvider<AccountDeactivationState> {
    override val values: Sequence<AccountDeactivationState>
        get() = sequenceOf(
            anAccountDeactivationState(),
            anAccountDeactivationState(
                accountDeactivationAction = AsyncAction.Loading
            ),
            anAccountDeactivationState(
                accountDeactivationAction = AsyncAction.Failure(Exception("Failed to deactivate account"))
            ),
        )
}

internal fun anAccountDeactivationState(
    accountDeactivationAction: AsyncAction<Unit> = AsyncAction.ConfirmingNoParams,
    eventSink: (AccountDeactivationEvent) -> Unit = {},
) = AccountDeactivationState(
    accountDeactivationAction = accountDeactivationAction,
    eventSink = eventSink,
)
