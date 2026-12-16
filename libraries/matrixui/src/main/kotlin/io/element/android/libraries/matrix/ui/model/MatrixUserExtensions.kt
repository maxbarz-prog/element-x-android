/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.ui.model

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.freeway.FreewayNames
import io.element.android.libraries.matrix.api.user.MatrixUser

fun MatrixUser.getAvatarData(size: AvatarSize) = AvatarData(
    id = userId.value,
    name = displayName,
    url = avatarUrl,
    size = size,
    thumbnail = avatarThumbnail,
)

fun MatrixUser.getBestName(): String {
    // Freeway never shows full user IDs.
    return displayName?.takeIf { it.isNotEmpty() } ?: FreewayNames.localpart(userId.value)
}

// Freeway never shows full user IDs, so this is the best name only.
@Composable
@ReadOnlyComposable
fun MatrixUser.getFullName(): String {
    return getBestName()
}
