/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.logout.impl.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.element.android.libraries.designsystem.components.dialogs.ConfirmationDialog
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun LogoutConfirmationDialog(
    onSubmitClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Freeway has no encryption, so there is nothing to warn about: a plain question is enough.
    ConfirmationDialog(
        title = stringResource(id = FreewayR.string.freeway_sign_out_confirm_title),
        content = "",
        submitText = stringResource(id = FreewayR.string.freeway_sign_out),
        onSubmitClick = onSubmitClick,
        onDismiss = onDismiss,
    )
}
