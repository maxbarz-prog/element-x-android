/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.logout.impl

import app.cash.molecule.RecompositionMode
import app.cash.molecule.moleculeFlow
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.test.AN_EXCEPTION
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.workmanager.api.WorkManagerRequestType
import io.element.android.libraries.workmanager.test.FakeWorkManagerScheduler
import io.element.android.tests.testutils.WarmUpRule
import io.element.android.tests.testutils.lambda.lambdaRecorder
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class LogoutPresenterTest {
    @get:Rule
    val warmUpRule = WarmUpRule()

    @Test
    fun `present - initial state is a plain confirmation`() = runTest {
        val matrixClient = FakeMatrixClient()
        val presenter = createLogoutPresenter(matrixClient = matrixClient)
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            val initialState = awaitItem()
            assertThat(initialState.confirmation).isEqualTo(LogoutConfirmation.SignOut)
            assertThat(initialState.logoutAction).isEqualTo(AsyncAction.Uninitialized)
            assertThat(initialState.currentUser).isEqualTo(matrixClient.userProfile.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - logout`() = runTest {
        val cancelWorkManagerJobsLambda = lambdaRecorder<SessionId, WorkManagerRequestType?, Unit> { _, _ -> }
        val presenter = createLogoutPresenter(workManagerScheduler = FakeWorkManagerScheduler(cancelLambda = cancelWorkManagerJobsLambda))
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            awaitItem().eventSink(LogoutEvent.Logout(ignoreSdkError = false))
            awaitState { it.logoutAction is AsyncAction.Loading }
            awaitState { it.logoutAction is AsyncAction.Success }
            cancelWorkManagerJobsLambda.assertions().isCalledOnce()
        }
    }

    @Test
    fun `present - logout with error then cancel`() = runTest {
        val matrixClient = FakeMatrixClient().apply {
            logoutLambda = { _, _ -> throw AN_EXCEPTION }
        }
        val presenter = createLogoutPresenter(matrixClient = matrixClient)
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            awaitItem().eventSink(LogoutEvent.Logout(ignoreSdkError = false))
            awaitState { it.logoutAction is AsyncAction.Loading }
            val errorState = awaitState { it.logoutAction is AsyncAction.Failure }
            assertThat(errorState.logoutAction).isEqualTo(AsyncAction.Failure(AN_EXCEPTION))
            errorState.eventSink(LogoutEvent.CloseDialogs)
            awaitState { it.logoutAction == AsyncAction.Uninitialized }
        }
    }

    @Test
    fun `present - logout with error then force`() = runTest {
        val matrixClient = FakeMatrixClient().apply {
            logoutLambda = { ignoreSdkError, _ ->
                if (!ignoreSdkError) {
                    throw AN_EXCEPTION
                }
            }
        }
        val presenter = createLogoutPresenter(matrixClient = matrixClient)
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            awaitItem().eventSink(LogoutEvent.Logout(ignoreSdkError = false))
            awaitState { it.logoutAction is AsyncAction.Loading }
            val errorState = awaitState { it.logoutAction is AsyncAction.Failure }
            assertThat(errorState.logoutAction).isEqualTo(AsyncAction.Failure(AN_EXCEPTION))
            errorState.eventSink(LogoutEvent.Logout(ignoreSdkError = true))
            awaitState { it.logoutAction is AsyncAction.Loading }
            awaitState { it.logoutAction is AsyncAction.Success }
        }
    }

    private suspend fun ReceiveTurbine<LogoutState>.awaitState(predicate: (LogoutState) -> Boolean): LogoutState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }
}

internal fun createLogoutPresenter(
    matrixClient: MatrixClient = FakeMatrixClient(),
    workManagerScheduler: FakeWorkManagerScheduler = FakeWorkManagerScheduler(cancelLambda = { _, _ -> }),
): LogoutPresenter = LogoutPresenter(
    removeOnceKeysAreBackedUp = false,
    matrixClient = matrixClient,
    workManagerScheduler = workManagerScheduler,
)
