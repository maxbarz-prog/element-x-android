/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.login.impl.screens.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import io.element.android.features.login.impl.login.LoginMode
import io.element.android.features.login.impl.login.aLoginModeState
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.freeway.FreewaySignIn
import io.element.android.libraries.matrix.api.accountprovider.freewayAccountProvider
import io.element.android.libraries.matrix.api.auth.OAuthDetails
import io.element.android.tests.testutils.EnsureNeverCalled
import io.element.android.tests.testutils.EnsureNeverCalledWithParam
import io.element.android.tests.testutils.EventsRecorder
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.ensureCalledOnce
import io.element.android.tests.testutils.ensureCalledOnceWithParam
import io.element.android.tests.testutils.pressBack
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import io.element.android.libraries.freeway.R as FreewayR

class OnboardingViewTest : RobolectricTest() {
    @Test
    fun `clicking on continue with Google calls the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnceWithParam(FreewaySignIn.Provider.GOOGLE) { callback ->
            setOnboardingView(
                state = anOnBoardingState(eventSink = EventsRecorder(expectEvents = false)),
                onContinueWith = callback,
            )
            clickOn(FreewayR.string.freeway_onboarding_continue_with_google)
        }
    }

    @Test
    fun `clicking on continue with Apple calls the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnceWithParam(FreewaySignIn.Provider.APPLE) { callback ->
            setOnboardingView(
                state = anOnBoardingState(eventSink = EventsRecorder(expectEvents = false)),
                onContinueWith = callback,
            )
            clickOn(FreewayR.string.freeway_onboarding_continue_with_apple)
        }
    }

    @Test
    fun `clicking on sign in with a password emits the expected event`() = runAndroidComposeUiTest {
        val eventSink = EventsRecorder<OnBoardingEvent>()
        setOnboardingView(
            state = anOnBoardingState(eventSink = eventSink),
        )
        clickOn(FreewayR.string.freeway_onboarding_sign_in_with_password)
        eventSink.assertSingle(OnBoardingEvent.OnSignIn(freewayAccountProvider))
    }

    @Test
    fun `when can go back - clicking on back calls the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setOnboardingView(
                state = anOnBoardingState(
                    isAddingAccount = true,
                    eventSink = EventsRecorder(expectEvents = false),
                ),
                onBackClick = callback,
            )
            pressBack()
        }
    }

    @Test
    fun `when success PasswordLogin - the expected callback is invoked and the event is received`() = runAndroidComposeUiTest {
        val eventSink = EventsRecorder<OnBoardingEvent>()
        ensureCalledOnce { callback ->
            setOnboardingView(
                state = anOnBoardingState(
                    loginModeState = aLoginModeState(loginMode = AsyncData.Success(LoginMode.PasswordLogin)),
                    eventSink = eventSink,
                ),
                onNeedLoginPassword = callback,
            )
        }
        eventSink.assertSingle(OnBoardingEvent.ClearError)
    }

    @Test
    fun `when success Oidc - the expected callback is invoked and the event is received`() = runAndroidComposeUiTest {
        val eventSink = EventsRecorder<OnBoardingEvent>()
        val oAuthDetails = OAuthDetails("aUrl")
        ensureCalledOnceWithParam(oAuthDetails) { callback ->
            setOnboardingView(
                state = anOnBoardingState(
                    loginModeState = aLoginModeState(loginMode = AsyncData.Success(LoginMode.OAuth(oAuthDetails))),
                    eventSink = eventSink,
                ),
                onOAuthDetails = callback,
            )
        }
        eventSink.assertSingle(OnBoardingEvent.ClearError)
    }

    private fun AndroidComposeUiTest<ComponentActivity>.setOnboardingView(
        state: OnBoardingState,
        onBackClick: () -> Unit = EnsureNeverCalled(),
        onContinueWith: (FreewaySignIn.Provider) -> Unit = EnsureNeverCalledWithParam(),
        onOAuthDetails: (OAuthDetails) -> Unit = EnsureNeverCalledWithParam(),
        onNeedLoginPassword: () -> Unit = EnsureNeverCalled(),
        onLearnMoreClick: () -> Unit = EnsureNeverCalled(),
    ) {
        setContent {
            OnBoardingView(
                state = state,
                onBackClick = onBackClick,
                onContinueWith = onContinueWith,
                onOAuthDetails = onOAuthDetails,
                onNeedLoginPassword = onNeedLoginPassword,
                onLearnMoreClick = onLearnMoreClick,
            )
        }
    }
}
