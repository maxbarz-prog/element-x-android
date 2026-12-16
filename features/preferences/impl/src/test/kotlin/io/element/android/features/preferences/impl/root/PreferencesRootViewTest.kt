/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.preferences.impl.root

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.emoji.api.picker.NoOpEmojiPickerRenderer
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.test.A_USER_ID_2
import io.element.android.libraries.matrix.ui.components.aMatrixUser
import io.element.android.libraries.matrix.ui.components.switchaccount.anOtherAccount
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.EnsureNeverCalled
import io.element.android.tests.testutils.EnsureNeverCalledWithParam
import io.element.android.tests.testutils.EventsRecorder
import io.element.android.tests.testutils.assertNoNodeWithText
import io.element.android.tests.testutils.assertNodeWithTextIsDisplayed
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.ensureCalledOnce
import io.element.android.tests.testutils.ensureCalledOnceWithParam
import io.element.android.tests.testutils.pressBack
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test

class PreferencesRootViewTest : RobolectricTest() {
    @Test
    fun `clicking on back invokes back callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    eventSink = eventsRecorder
                ),
                onBackClick = callback,
            )
            pressBack()
        }
    }

    @Test
    fun `click on the user row invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        val user = aMatrixUser()
        ensureCalledOnceWithParam(user) { callback ->
            setView(
                aPreferencesRootState(
                    myUser = user,
                    eventSink = eventsRecorder,
                ),
                onEditProfileClick = callback,
            )
            onNodeWithText("Alice").performClick()
        }
    }

    @Test
    fun `clicking on other session invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnceWithParam(A_USER_ID_2) { callback ->
            setView(
                aPreferencesRootState(
                    isMultiAccountEnabled = true,
                    isOtherAccountsSectionExpanded = true,
                    otherSessions = listOf(
                        anOtherAccount(
                            user = aMatrixUser(
                                id = A_USER_ID_2.value,
                                displayName = "Bob",
                            ),
                        )
                    ),
                    eventSink = eventsRecorder,
                ),
                onSwitchToSession = callback,
            )
            onNodeWithText("Bob").performClick()
        }
    }

    @Test
    fun `unread count of other session is displayed`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        setView(
            aPreferencesRootState(
                isMultiAccountEnabled = true,
                isOtherAccountsSectionExpanded = true,
                otherSessions = listOf(
                    anOtherAccount(
                        user = aMatrixUser(
                            id = A_USER_ID_2.value,
                            displayName = "Bob",
                        ),
                        unreadCount = 42,
                    )
                ),
                eventSink = eventsRecorder,
            ),
        )
        onNodeWithText("42").assertExists()
    }

    @Test
    fun `clicking on Switch accounts sends a ToggleOtherAccountsExpanded`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>()
        setView(
            aPreferencesRootState(
                isMultiAccountEnabled = true,
                isOtherAccountsSectionExpanded = false,
                otherSessions = listOf(
                    anOtherAccount(
                        user = aMatrixUser(
                            id = A_USER_ID_2.value,
                            displayName = "Bob",
                        ),
                    )
                ),
                eventSink = eventsRecorder,
            ),
        )
        clickOn(CommonStrings.common_switch_accounts)
        eventsRecorder.assertSingle(PreferencesRootEvent.ToggleOtherAccountsExpanded)
    }

    @Test
    fun `when the other accounts section is collapsed, other sessions and add account are not shown`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        setView(
            aPreferencesRootState(
                isMultiAccountEnabled = true,
                isOtherAccountsSectionExpanded = false,
                otherSessions = listOf(
                    anOtherAccount(
                        user = aMatrixUser(
                            id = A_USER_ID_2.value,
                            displayName = "Bob",
                        ),
                    )
                ),
                eventSink = eventsRecorder,
            ),
        )
        assertNodeWithTextIsDisplayed(CommonStrings.common_switch_accounts)
        onNodeWithText("Bob").assertDoesNotExist()
        assertNoNodeWithText(CommonStrings.common_add_another_account)
    }

    @Test
    fun `click on Add account of the expanded section invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    isMultiAccountEnabled = true,
                    isOtherAccountsSectionExpanded = true,
                    otherSessions = listOf(
                        anOtherAccount(
                            user = aMatrixUser(
                                id = A_USER_ID_2.value,
                                displayName = "Bob",
                            ),
                        )
                    ),
                    eventSink = eventsRecorder,
                ),
                onAddAccountClick = callback,
            )
            clickOn(CommonStrings.common_add_another_account)
        }
    }

    @Test
    fun `click on Add account invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    isMultiAccountEnabled = true,
                    eventSink = eventsRecorder,
                ),
                onAddAccountClick = callback,
            )
            clickOn(CommonStrings.common_add_another_account)
        }
    }

    @Test
    fun `when multi account is not enabled, item is not shown`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        setView(
            aPreferencesRootState(
                isMultiAccountEnabled = false,
                eventSink = eventsRecorder,
            ),
        )
        onNodeWithText(activity!!.getString(CommonStrings.common_add_another_account)).assertDoesNotExist()
    }

    @Test
    fun `clicking on another theme emits the expected event`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>()
        setView(
            aPreferencesRootState(
                eventSink = eventsRecorder,
            ),
        )
        val appearance = activity!!.getString(CommonStrings.common_appearance)
        onNode(hasText(appearance) and hasClickAction()).performScrollTo().performClick()
        clickOn(R.string.theme_dark)
        eventsRecorder.assertSingle(PreferencesRootEvent.SetTheme(ThemeOption.Dark))
    }

    @Test
    fun `black theme is shown when available`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        setView(
            aPreferencesRootState(
                availableThemeOptions = ThemeOption.entries.toImmutableList(),
                eventSink = eventsRecorder,
            ),
        )
        val appearance = activity!!.getString(CommonStrings.common_appearance)
        onNode(hasText(appearance) and hasClickAction()).performScrollTo().performClick()
        assertNodeWithTextIsDisplayed(R.string.theme_black)
    }

    @Test
    fun `black theme is hidden when unavailable`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        setView(
            aPreferencesRootState(
                availableThemeOptions = ThemeOption.entries.filterNot { it == ThemeOption.Black }.toImmutableList(),
                eventSink = eventsRecorder,
            ),
        )
        val appearance = activity!!.getString(CommonStrings.common_appearance)
        onNode(hasText(appearance) and hasClickAction()).performScrollTo().performClick()
        assertNoNodeWithText(R.string.theme_black)
    }

    @Test
    fun `click on Media upload quality invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    eventSink = eventsRecorder,
                ),
                onOpenMediaSettings = callback,
            )
            val text = activity!!.getString(CommonStrings.common_media_upload_quality)
            onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        }
    }

    @Test
    fun `click on Screen lock invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    eventSink = eventsRecorder,
                ),
                onOpenLockScreenSettings = callback,
            )
            val text = activity!!.getString(CommonStrings.common_screen_lock)
            onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        }
    }

    @Test
    fun `click on Location sharing invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    eventSink = eventsRecorder,
                ),
                onOpenLocationSettings = callback,
            )
            val text = activity!!.getString(CommonStrings.common_location_sharing)
            onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        }
    }

    @Test
    fun `click on About invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setView(
                aPreferencesRootState(
                    eventSink = eventsRecorder,
                ),
                onOpenAbout = callback,
            )
            val text = activity!!.getString(CommonStrings.common_about)
            onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        }
    }

    @Test
    fun `when userStatusState is null, the status section is not shown`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<PreferencesRootEvent>(expectEvents = false)
        setView(
            aPreferencesRootState(
                userStatusState = null,
                eventSink = eventsRecorder,
            ),
        )
        assertNoNodeWithText(R.string.screen_settings_user_status_placeholder)
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setView(
    state: PreferencesRootState,
    onBackClick: () -> Unit = EnsureNeverCalled(),
    onAddAccountClick: () -> Unit = EnsureNeverCalled(),
    onSwitchToSession: (SessionId) -> Unit = EnsureNeverCalledWithParam(),
    onOpenLockScreenSettings: () -> Unit = EnsureNeverCalled(),
    onOpenAbout: () -> Unit = EnsureNeverCalled(),
    onOpenMediaSettings: () -> Unit = EnsureNeverCalled(),
    onOpenLocationSettings: () -> Unit = EnsureNeverCalled(),
    onOpenMessageTextSize: () -> Unit = EnsureNeverCalled(),
    onEditProfileClick: (MatrixUser) -> Unit = EnsureNeverCalledWithParam(),
    onUsernameClick: () -> Unit = EnsureNeverCalled(),
    onLanguageClick: () -> Unit = EnsureNeverCalled(),
    onModerationAndSafetyClick: () -> Unit = EnsureNeverCalled(),
    onOpenNotificationSettings: () -> Unit = EnsureNeverCalled(),
    onSignOutClick: () -> Unit = EnsureNeverCalled(),
    onDeactivateClick: () -> Unit = EnsureNeverCalled(),
) {
    setContent {
        PreferencesRootView(
            state = state,
            emojiPickerRenderer = NoOpEmojiPickerRenderer,
            onBackClick = onBackClick,
            onAddAccountClick = onAddAccountClick,
            onSwitchToSession = onSwitchToSession,
            onOpenMessageTextSize = onOpenMessageTextSize,
            onOpenLockScreenSettings = onOpenLockScreenSettings,
            onOpenAbout = onOpenAbout,
            onOpenMediaSettings = onOpenMediaSettings,
            onOpenLocationSettings = onOpenLocationSettings,
            onEditProfileClick = onEditProfileClick,
            onUsernameClick = onUsernameClick,
            onLanguageClick = onLanguageClick,
            onModerationAndSafetyClick = onModerationAndSafetyClick,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onSignOutClick = onSignOutClick,
            onDeactivateClick = onDeactivateClick,
        )
    }
}
