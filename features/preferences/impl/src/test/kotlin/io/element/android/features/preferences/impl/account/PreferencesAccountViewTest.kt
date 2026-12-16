/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.preferences.impl.account

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.EnsureNeverCalled
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.ensureCalledOnce
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import io.element.android.libraries.freeway.R as FreewayR

class PreferencesAccountViewTest : RobolectricTest() {
    @Test
    fun `click on Notification invokes the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setView(
                aPreferencesAccountState(),
                onOpenNotificationSettings = callback,
            )
            clickOn(R.string.screen_notification_settings_title)
        }
    }

    @Test
    fun `click on Moderation and safety invokes the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setView(
                aPreferencesAccountState(),
                onModerationAndSafetyClick = callback,
            )
            val text = activity!!.getString(CommonStrings.common_moderation_and_safety)
            onNode(hasText(text) and hasClickAction()).performClick()
        }
    }

    @Test
    fun `click on Remove this device invokes the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setView(
                aPreferencesAccountState(),
                onSignOutClick = callback,
            )
            val text = activity!!.getString(FreewayR.string.freeway_sign_out)
            onNode(hasText(text) and hasClickAction()).performClick()
        }
    }

    @Test
    fun `click on Deactivate invokes the expected callback`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setView(
                aPreferencesAccountState(canDeactivateAccount = true),
                onDeactivateClick = callback,
            )
            val text = activity!!.getString(FreewayR.string.freeway_delete_account)
            onNode(hasText(text) and hasClickAction()).performClick()
        }
    }

    @Test
    fun `when canDeactivateAccount is false, item is not shown`() = runAndroidComposeUiTest {
        setView(aPreferencesAccountState(canDeactivateAccount = false))
        onNodeWithText(activity!!.getString(FreewayR.string.freeway_delete_account)).assertDoesNotExist()
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setView(
    state: PreferencesAccountState,
    onModerationAndSafetyClick: () -> Unit = EnsureNeverCalled(),
    onOpenNotificationSettings: () -> Unit = EnsureNeverCalled(),
    onSignOutClick: () -> Unit = EnsureNeverCalled(),
    onDeactivateClick: () -> Unit = EnsureNeverCalled(),
) {
    setContent {
        PreferencesAccountView(
            state = state,
            onModerationAndSafetyClick = onModerationAndSafetyClick,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onSignOutClick = onSignOutClick,
            onDeactivateClick = onDeactivateClick,
        )
    }
}
