/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.permissions.api.PermissionsState

data class ScanContactState(
    val cameraPermissionState: PermissionsState,
    /** Opening the chat with the scanned or pasted contact. */
    val openChatAction: AsyncAction<RoomId>,
    val eventSink: (ScanContactEvent) -> Unit,
) {
    val isScanning = cameraPermissionState.permissionGranted && openChatAction.isUninitialized()
}

/** The scanned or pasted text isn't a Freeway contact, or nobody has that username. */
class InvalidContactException : Exception()
