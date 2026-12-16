/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */


package io.element.android.features.deactivation.impl

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import io.element.android.features.deactivation.impl.ui.AccountDeactivationActionDialog
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight

/**
 * Freeway: deleting the account is a single confirmation dialog, without a password or an option to keep the messages.
 * Leaving the dialog leaves the screen.
 */
@Composable
fun AccountDeactivationView(
    state: AccountDeactivationState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val eventSink = state.eventSink

    Box(modifier = modifier)

    AccountDeactivationActionDialog(
        state.accountDeactivationAction,
        onConfirmClick = {
            eventSink(AccountDeactivationEvent.DeactivateAccount(isRetry = false))
        },
        onRetryClick = {
            eventSink(AccountDeactivationEvent.DeactivateAccount(isRetry = true))
        },
        onDismissDialog = onBackClick,
    )
}

@PreviewsDayNight
@Composable
internal fun AccountDeactivationViewPreview(
    @PreviewParameter(AccountDeactivationStatePreviewParam::class) state: AccountDeactivationState,
) = ElementPreview(fillMaxSize = true) {
    AccountDeactivationView(
        state,
        onBackClick = {},
    )
}
