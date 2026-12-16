/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import android.Manifest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import dev.zacsweers.metro.Inject
import io.element.android.features.startchat.api.StartDMAction
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.freeway.FreewayUsernames
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.MatrixPatterns
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.permissions.api.PermissionsEvent
import io.element.android.libraries.permissions.api.PermissionsPresenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Inject
class ScanContactPresenter(
    permissionsPresenterFactory: PermissionsPresenter.Factory,
    private val matrixClient: MatrixClient,
    private val startDMAction: StartDMAction,
) : Presenter<ScanContactState> {
    private val cameraPermissionPresenter = permissionsPresenterFactory.create(Manifest.permission.CAMERA)

    @Composable
    override fun present(): ScanContactState {
        val coroutineScope = rememberCoroutineScope()
        val cameraPermissionState = cameraPermissionPresenter.present()
        val openChatAction: MutableState<AsyncAction<RoomId>> = remember { mutableStateOf(AsyncAction.Uninitialized) }

        LaunchedEffect(Unit) {
            if (!cameraPermissionState.permissionGranted) {
                cameraPermissionState.eventSink(PermissionsEvent.RequestPermissions)
            }
        }

        fun handleEvent(event: ScanContactEvent) {
            when (event) {
                is ScanContactEvent.OpenContact -> if (openChatAction.value.isUninitialized()) {
                    coroutineScope.openChat(event.text, openChatAction)
                }
                ScanContactEvent.RequestCameraPermission -> cameraPermissionState.eventSink(PermissionsEvent.RequestPermissions)
                ScanContactEvent.ClearError -> openChatAction.value = AsyncAction.Uninitialized
            }
        }

        return ScanContactState(
            cameraPermissionState = cameraPermissionState,
            openChatAction = openChatAction.value,
            eventSink = ::handleEvent,
        )
    }

    /** Opens the existing chat with the contact, or starts one: the same as picking them in Start chat. */
    private fun CoroutineScope.openChat(text: String, action: MutableState<AsyncAction<RoomId>>) = launch {
        action.value = AsyncAction.Loading
        val userId = FreewayUsernames.usernameFromLink(text)
            ?.let { FreewayUsernames.userId(it) }
            ?.takeIf { MatrixPatterns.isUserId(it) && !matrixClient.isMe(UserId(it)) }
        if (userId == null) {
            action.value = AsyncAction.Failure(InvalidContactException())
            return@launch
        }
        startDMAction.execute(
            matrixUser = MatrixUser(UserId(userId)),
            createIfDmDoesNotExist = true,
            actionState = action,
        )
    }
}
