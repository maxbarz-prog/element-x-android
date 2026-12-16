/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.deactivation.impl

import app.cash.molecule.RecompositionMode
import app.cash.molecule.moleculeFlow
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.test.AN_EXCEPTION
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.tests.testutils.WarmUpRule
import io.element.android.tests.testutils.lambda.lambdaRecorder
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class AccountDeactivationPresenterTest {
    @get:Rule
    val warmUpRule = WarmUpRule()

    @Test
    fun `present - initial state asks for confirmation`() = runTest {
        val presenter = createPresenter()
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            val initialState = awaitItem()
            assertThat(initialState.accountDeactivationAction).isEqualTo(AsyncAction.ConfirmingNoParams)
        }
    }

    @Test
    fun `present - confirm`() = runTest {
        val recorder = lambdaRecorder<Result<Unit>> { Result.success(Unit) }
        val presenter = createPresenter(FakeMatrixClient(deleteAccountWithResult = recorder))
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            awaitItem().eventSink(AccountDeactivationEvent.DeactivateAccount(isRetry = false))
            assertThat(awaitItem().accountDeactivationAction).isEqualTo(AsyncAction.Loading)
            assertThat(awaitItem().accountDeactivationAction).isEqualTo(AsyncAction.Success(Unit))
            recorder.assertions().isCalledOnce()
        }
    }

    @Test
    fun `present - confirm with error and retry`() = runTest {
        val recorder = lambdaRecorder<Result<Unit>> { Result.failure(AN_EXCEPTION) }
        val presenter = createPresenter(FakeMatrixClient(deleteAccountWithResult = recorder))
        moleculeFlow(RecompositionMode.Immediate) {
            presenter.present()
        }.test {
            awaitItem().eventSink(AccountDeactivationEvent.DeactivateAccount(isRetry = false))
            assertThat(awaitItem().accountDeactivationAction).isEqualTo(AsyncAction.Loading)
            val failureState = awaitItem()
            assertThat(failureState.accountDeactivationAction).isEqualTo(AsyncAction.Failure(AN_EXCEPTION))
            failureState.eventSink(AccountDeactivationEvent.DeactivateAccount(isRetry = true))
            assertThat(awaitItem().accountDeactivationAction).isEqualTo(AsyncAction.Loading)
            assertThat(awaitItem().accountDeactivationAction).isEqualTo(AsyncAction.Failure(AN_EXCEPTION))
            recorder.assertions().isCalledExactly(2)
        }
    }
}

internal fun createPresenter(
    matrixClient: MatrixClient = FakeMatrixClient(),
) = AccountDeactivationPresenter(
    matrixClient = matrixClient,
)
