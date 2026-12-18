/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.topbars

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.zacsweers.metro.Inject
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.leaveroom.api.LeaveRoomEvent
import io.element.android.features.leaveroom.api.LeaveRoomRenderer
import io.element.android.features.leaveroom.api.LeaveRoomState
import io.element.android.features.userprofile.api.UserProfileEvent
import io.element.android.features.userprofile.api.UserProfilePresenterFactory
import io.element.android.features.userprofile.api.UserProfileState
import io.element.android.features.userprofile.shared.R as UserProfileR
import io.element.android.features.userprofile.shared.blockuser.BlockUserDialogs
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.designsystem.theme.components.DropdownMenu
import io.element.android.libraries.designsystem.theme.components.DropdownMenuItem
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.notificationsettings.NotificationSettingsService
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.api.room.roomNotificationSettings
import io.element.android.libraries.matrix.ui.room.getDirectRoomMember
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * The ⋯ menu in the chat header, which Freeway has instead of call buttons: mute or unmute, block the other person
 * (one-to-one chats), report the chat and leave it, using Element's own actions and confirmation dialogs.
 */
data class FreewayChatMenuState(
    val roomId: RoomId,
    val isMuted: Boolean?,
    val canReportRoom: Boolean,
    val dmUserProfileState: UserProfileState?,
    val leaveRoomState: LeaveRoomState,
    val eventSink: (FreewayChatMenuEvent) -> Unit,
)

sealed interface FreewayChatMenuEvent {
    data object ToggleMute : FreewayChatMenuEvent
}

@Inject
class FreewayChatMenuPresenter(
    private val client: MatrixClient,
    private val room: JoinedRoom,
    private val notificationSettingsService: NotificationSettingsService,
    private val leaveRoomPresenter: Presenter<LeaveRoomState>,
    private val userProfilePresenterFactory: UserProfilePresenterFactory,
    private val dispatchers: CoroutineDispatchers,
) : Presenter<FreewayChatMenuState> {
    @Composable
    override fun present(): FreewayChatMenuState {
        val scope = rememberCoroutineScope()
        val leaveRoomState = leaveRoomPresenter.present()
        val roomInfo by room.roomInfoFlow.collectAsState()
        val membersState by room.membersStateFlow.collectAsState()
        val dmMember by room.getDirectRoomMember(membersState)
        val dmUserId = dmMember?.userId
        val dmUserProfilePresenter = remember(dmUserId) { dmUserId?.let { userProfilePresenterFactory.create(it) } }
        val dmUserProfileState = dmUserProfilePresenter?.present()

        LaunchedEffect(Unit) {
            room.updateRoomNotificationSettings()
            notificationSettingsService.notificationSettingsChangeFlow
                .onEach { room.updateRoomNotificationSettings() }
                .launchIn(this)
        }
        val roomNotificationSettingsState by room.roomNotificationSettingsStateFlow.collectAsState()
        val isMuted = roomNotificationSettingsState.roomNotificationSettings()?.let { it.mode == RoomNotificationMode.MUTE }
        val canReportRoom by produceState(false) { value = client.canReportRoom() }

        fun handleEvent(event: FreewayChatMenuEvent) {
            when (event) {
                FreewayChatMenuEvent.ToggleMute -> scope.launch(dispatchers.io) {
                    if (isMuted == true) {
                        notificationSettingsService.unmuteRoom(room.roomId, roomInfo.isEncrypted == true, room.isDm())
                    } else {
                        notificationSettingsService.muteRoom(room.roomId)
                    }
                }
            }
        }

        return FreewayChatMenuState(
            roomId = room.roomId,
            isMuted = isMuted,
            canReportRoom = canReportRoom,
            dmUserProfileState = dmUserProfileState,
            leaveRoomState = leaveRoomState,
            eventSink = ::handleEvent,
        )
    }
}

@Composable
internal fun FreewayChatMenu(
    state: FreewayChatMenuState,
    leaveRoomRenderer: LeaveRoomRenderer,
    onReportRoomClick: () -> Unit,
    onSelectNewOwners: (RoomId) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMenu by remember { mutableStateOf(false) }

    IconButton(onClick = { showMenu = !showMenu }, modifier = modifier) {
        Icon(CompoundIcons.OverflowHorizontal(), stringResource(CommonStrings.a11y_user_menu))
    }
    DropdownMenu(
        expanded = showMenu,
        onDismissRequest = { showMenu = false },
    ) {
        // Close the menu before each action, otherwise it stays open during the transition.
        state.isMuted?.let { isMuted ->
            DropdownMenuItem(
                text = { Text(stringResource(if (isMuted) CommonStrings.common_unmute else CommonStrings.common_mute)) },
                leadingIcon = {
                    Icon(if (isMuted) CompoundIcons.Notifications() else CompoundIcons.NotificationsOff(), contentDescription = null)
                },
                onClick = {
                    showMenu = false
                    state.eventSink(FreewayChatMenuEvent.ToggleMute)
                },
            )
        }
        state.dmUserProfileState?.let { dmUserProfileState ->
            val isBlocked = dmUserProfileState.isBlocked.dataOrNull() == true
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (isBlocked) UserProfileR.string.screen_dm_details_unblock_user else UserProfileR.string.screen_dm_details_block_user
                        )
                    )
                },
                leadingIcon = { Icon(CompoundIcons.Block(), contentDescription = null) },
                onClick = {
                    showMenu = false
                    val event = if (isBlocked) {
                        UserProfileEvent.UnblockUser(needsConfirmation = true)
                    } else {
                        UserProfileEvent.BlockUser(needsConfirmation = true)
                    }
                    dmUserProfileState.eventSink(event)
                },
            )
        }
        if (state.canReportRoom) {
            DropdownMenuItem(
                text = { Text(stringResource(CommonStrings.action_report_room)) },
                leadingIcon = { Icon(CompoundIcons.ChatProblem(), contentDescription = null) },
                onClick = {
                    showMenu = false
                    onReportRoomClick()
                },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(CommonStrings.action_leave_room)) },
            leadingIcon = { Icon(CompoundIcons.Leave(), contentDescription = null) },
            onClick = {
                showMenu = false
                state.leaveRoomState.eventSink(LeaveRoomEvent.LeaveRoom(state.roomId, needsConfirmation = true))
            },
        )
    }

    state.dmUserProfileState?.let { BlockUserDialogs(it) }
    leaveRoomRenderer.Render(
        state = state.leaveRoomState,
        onSelectNewOwners = onSelectNewOwners,
        modifier = Modifier,
    )
}
