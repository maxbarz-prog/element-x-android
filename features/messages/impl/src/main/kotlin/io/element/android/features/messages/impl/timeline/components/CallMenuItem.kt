/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.features.roomcall.api.RoomCallStatePreviewParam
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.ui.strings.CommonStrings

/**
 * Freeway offers voice calls only, like the iPhone app: one voice call button for every chat, which starts a call or
 * joins the ongoing one, and is hidden while the user is in this chat's call.
 */
@Composable
internal fun CallMenuItem(
    roomCallState: RoomCallState,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnabled = when (roomCallState) {
        RoomCallState.Unavailable -> null
        is RoomCallState.StandBy -> roomCallState.canStartCall
        is RoomCallState.OnGoing -> roomCallState.canJoinCall.takeIf { !roomCallState.isUserLocallyInTheCall }
    }
    if (isEnabled == null) {
        Box(modifier)
        return
    }
    IconButton(
        onClick = { onJoinCallClick(true) },
        enabled = isEnabled,
        modifier = modifier,
    ) {
        Icon(
            imageVector = CompoundIcons.VoiceCallSolid(),
            contentDescription = stringResource(CommonStrings.a11y_start_voice_call),
        )
    }
}

@PreviewsDayNight
@Composable
internal fun CallMenuItemPreview(
    @PreviewParameter(RoomCallStatePreviewParam::class) roomCallState: RoomCallState
) = ElementPreview {
    CallMenuItem(
        roomCallState = roomCallState,
        onJoinCallClick = {}
    )
}
