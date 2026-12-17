/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import android.Manifest
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.permissions.api.aPermissionsState

open class ScanContactStatePreviewParam : PreviewParameterProvider<ScanContactState> {
    override val values: Sequence<ScanContactState>
        get() = sequenceOf(
            aScanContactState(),
            aScanContactState(permissionGranted = false),
            aScanContactState(openProfileAction = AsyncAction.Loading),
            aScanContactState(openProfileAction = AsyncAction.Failure(InvalidContactException())),
        )
}

private fun aScanContactState(
    permissionGranted: Boolean = true,
    openProfileAction: AsyncAction<UserId> = AsyncAction.Uninitialized,
) = ScanContactState(
    cameraPermissionState = aPermissionsState(
        showDialog = false,
        permission = Manifest.permission.CAMERA,
        permissionGranted = permissionGranted,
    ),
    openProfileAction = openProfileAction,
    eventSink = {},
)
