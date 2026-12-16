/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.logout.impl

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.architecture.runCatchingUpdatingState
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.workmanager.api.WorkManagerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Freeway has no encryption, so there are no keys to save or back up before signing out: the user is only asked to confirm.
 */
@AssistedInject
class LogoutPresenter(
    // Only used by Element's recovery key flow, which Freeway never enters.
    @Suppress("UNUSED_PARAMETER")
    @Assisted removeOnceKeysAreBackedUp: Boolean,
    private val matrixClient: MatrixClient,
    private val workManagerScheduler: WorkManagerScheduler,
) : Presenter<LogoutState> {
    @AssistedFactory
    interface Factory {
        /**
         * @param removeOnceKeysAreBackedUp whether the user has just finished with their recovery key, so that the device
         * is removed as soon as the room keys are backed up, instead of asking again.
         */
        fun create(removeOnceKeysAreBackedUp: Boolean): LogoutPresenter
    }

    @Composable
    override fun present(): LogoutState {
        val localCoroutineScope = rememberCoroutineScope()
        val logoutAction: MutableState<AsyncAction<Unit>> = remember {
            mutableStateOf(AsyncAction.Uninitialized)
        }

        val currentUser by matrixClient.userProfile.collectAsState()

        fun handleEvent(event: LogoutEvent) {
            when (event) {
                is LogoutEvent.Logout -> localCoroutineScope.logout(logoutAction, event.ignoreSdkError)
                LogoutEvent.CloseDialogs -> {
                    logoutAction.value = AsyncAction.Uninitialized
                }
            }
        }

        return LogoutState(
            currentUser = currentUser,
            confirmation = LogoutConfirmation.SignOut,
            logoutAction = logoutAction.value,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.logout(
        logoutAction: MutableState<AsyncAction<Unit>>,
        ignoreSdkError: Boolean,
    ) = launch {
        suspend {
            // Cancel any pending work (e.g. notification sync)
            workManagerScheduler.cancel(matrixClient.sessionId)

            matrixClient.logout(userInitiated = true, ignoreSdkError)
        }.runCatchingUpdatingState(logoutAction)
    }
}
