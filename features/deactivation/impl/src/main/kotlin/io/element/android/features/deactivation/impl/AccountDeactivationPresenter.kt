/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */


package io.element.android.features.deactivation.impl

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.architecture.runCatchingUpdatingState
import io.element.android.libraries.freeway.FreewayAccountDeletion
import io.element.android.libraries.matrix.api.MatrixClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Freeway deletes the account through its sign-in service, which needs no password, after a single confirmation.
 */
@Inject
class AccountDeactivationPresenter(
    private val matrixClient: MatrixClient,
) : Presenter<AccountDeactivationState> {
    @Composable
    override fun present(): AccountDeactivationState {
        val localCoroutineScope = rememberCoroutineScope()
        // The screen is only the confirmation, so it starts by asking.
        val action: MutableState<AsyncAction<Unit>> = remember {
            mutableStateOf(AsyncAction.ConfirmingNoParams)
        }

        fun handleEvent(event: AccountDeactivationEvent) {
            when (event) {
                is AccountDeactivationEvent.DeactivateAccount ->
                    if (action.value.isConfirming() || event.isRetry) {
                        localCoroutineScope.deleteAccount(action)
                    } else {
                        action.value = AsyncAction.ConfirmingNoParams
                    }
                AccountDeactivationEvent.CloseDialogs -> {
                    action.value = AsyncAction.Uninitialized
                }
            }
        }

        return AccountDeactivationState(
            accountDeactivationAction = action.value,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.deleteAccount(
        action: MutableState<AsyncAction<Unit>>,
    ) = launch {
        suspend {
            // On success, the local session is cleared as after Element's account deactivation.
            matrixClient.deleteAccountWith {
                if (!FreewayAccountDeletion.deleteAccount(eraseData = true)) {
                    error("The Freeway sign-in service could not delete the account")
                }
            }.getOrThrow()
        }.runCatchingUpdatingState(action)
    }
}
