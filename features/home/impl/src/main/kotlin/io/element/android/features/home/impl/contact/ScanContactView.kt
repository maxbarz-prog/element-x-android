/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.atomic.pages.FlowStepPage
import io.element.android.libraries.designsystem.components.BigIcon
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.modifiers.cornerBorder
import io.element.android.libraries.designsystem.modifiers.squareSize
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.OutlinedButton
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.permissions.api.PermissionsView
import io.element.android.libraries.qrcode.QrCodeCameraView
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun ScanContactView(
    state: ScanContactState,
    onBackClick: () -> Unit,
    onOpenProfile: (UserId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    FlowStepPage(
        modifier = modifier,
        onBackClick = onBackClick,
        iconStyle = BigIcon.Style.Default(CompoundIcons.QrCode()),
        title = stringResource(FreewayR.string.freeway_contact_qr_scan_title),
        subTitle = stringResource(FreewayR.string.freeway_contact_qr_scan_message),
        content = { Content(state = state) },
        buttons = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!state.cameraPermissionState.permissionGranted) {
                    Button(
                        text = stringResource(CommonStrings.action_continue),
                        onClick = { state.eventSink(ScanContactEvent.RequestCameraPermission) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedButton(
                    text = stringResource(FreewayR.string.freeway_contact_link_paste),
                    leadingIcon = IconSource.Vector(CompoundIcons.Link()),
                    onClick = {
                        val text = context.getSystemService(ClipboardManager::class.java)
                            ?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                            .orEmpty()
                        state.eventSink(ScanContactEvent.OpenContact(text))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )

    PermissionsView(state = state.cameraPermissionState)

    AsyncActionView(
        async = state.openProfileAction,
        onSuccess = onOpenProfile,
        onErrorDismiss = { state.eventSink(ScanContactEvent.ClearError) },
        errorMessage = { error ->
            if (error is InvalidContactException) {
                stringResource(FreewayR.string.freeway_contact_qr_invalid)
            } else {
                stringResource(CommonStrings.error_unknown)
            }
        },
    )
}

@Composable
private fun Content(state: ScanContactState) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val modifier = if (constraints.maxWidth > constraints.maxHeight) {
            Modifier.fillMaxHeight()
        } else {
            Modifier.fillMaxWidth()
        }.then(
            Modifier
                .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 32.dp)
                .squareSize()
                .cornerBorder(
                    strokeWidth = 4.dp,
                    color = ElementTheme.colors.textPrimary,
                    cornerSizeDp = 42.dp,
                )
        )
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            if (state.cameraPermissionState.permissionGranted) {
                QrCodeCameraView(
                    modifier = Modifier.fillMaxSize(),
                    onScanQrCode = { state.eventSink(ScanContactEvent.OpenContact(it.decodeToString())) },
                    isScanning = state.isScanning,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ElementTheme.colors.bgSubtleSecondary),
                )
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun ScanContactViewPreview(@PreviewParameter(ScanContactStatePreviewParam::class) state: ScanContactState) = ElementPreview {
    ScanContactView(
        state = state,
        onBackClick = {},
        onOpenProfile = {},
    )
}
