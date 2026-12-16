/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.root

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.impl.R
import io.element.android.features.preferences.impl.account.PreferencesAccountView
import io.element.android.features.preferences.impl.user.UserPreferences
import io.element.android.features.preferences.impl.userstatus.UserStatusState
import io.element.android.features.preferences.impl.userstatus.UserStatusView
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.coverage.ExcludeFromCoverage
import io.element.android.libraries.designsystem.components.async.AsyncActionIndicator
import io.element.android.libraries.designsystem.components.async.AsyncIndicator
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferenceDropdown
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.preview.ElementPreviewDark
import io.element.android.libraries.designsystem.preview.ElementPreviewLight
import io.element.android.libraries.designsystem.preview.PreviewWithLargeHeight
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.utils.CommonDrawables
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.emoji.api.picker.EmojiPickerRenderer
import io.element.android.libraries.emoji.api.picker.NoOpEmojiPickerRenderer
import io.element.android.libraries.freeway.FreewayLanguages
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.components.switchaccount.AccountSwitchSection
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun PreferencesRootView(
    state: PreferencesRootState,
    emojiPickerRenderer: EmojiPickerRenderer,
    onBackClick: () -> Unit,
    onAddAccountClick: () -> Unit,
    onSwitchToSession: (SessionId) -> Unit,
    onOpenMessageTextSize: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenMediaSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onEditProfileClick: (MatrixUser) -> Unit,
    onUsernameClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onModerationAndSafetyClick: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onSignOutClick: () -> Unit,
    onDeactivateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)

    Box(modifier = modifier) {
        // Include pref from other modules
        PreferencePage(
            onBackClick = onBackClick,
            title = stringResource(id = CommonStrings.common_settings),
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) {
            UserPreferences(
                modifier = Modifier
                    .testTag(TestTags.settingsUserProfile)
                    .clickable {
                        onEditProfileClick(state.myUser)
                    },
                matrixUser = state.myUser,
                username = state.username,
            )
            if (state.userStatusState != null) {
                UserStatusSection(
                    userStatusState = state.userStatusState,
                    emojiPickerRenderer = emojiPickerRenderer,
                )
            }
            if (state.isMultiAccountEnabled) {
                MultiAccountSection(
                    state = state,
                    onAddAccountClick = onAddAccountClick,
                    onSwitchToSession = onSwitchToSession,
                )
            }
            HorizontalDivider(
                thickness = 8.dp,
                color = ElementTheme.colors.bgSubtleSecondary,
            )
            FreewaySection(
                state = state,
                onUsernameClick = onUsernameClick,
                onLanguageClick = onLanguageClick,
            )
            // Account settings section
            PreferencesAccountView(
                state = state.preferencesAccountState,
                onModerationAndSafetyClick = onModerationAndSafetyClick,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onSignOutClick = onSignOutClick,
                onDeactivateClick = onDeactivateClick,
            )
            // 'App settings' section
            AppSettingsSection(
                state = state,
                onOpenMessageTextSize = onOpenMessageTextSize,
                onOpenLockScreenSettings = onOpenLockScreenSettings,
                onOpenMediaSettings = onOpenMediaSettings,
                onOpenLocationSettings = onOpenLocationSettings,
            )
            // General section
            GeneralSection(
                onOpenAbout = onOpenAbout,
            )
            // Version
            Footer(
                version = state.version,
            )
        }
        state.userStatusState?.let {
            UserStatusUpdateIndicator(it.updateStatusAction)
        }
    }
}

@Composable
private fun BoxScope.UserStatusUpdateIndicator(updateStatusAction: AsyncAction<Unit>) {
    AsyncActionIndicator(
        asyncAction = updateStatusAction,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding(),
        loading = { AsyncIndicator.Loading(text = stringResource(CommonStrings.common_saving)) },
        failure = { _ -> AsyncIndicator.Failure(text = stringResource(CommonStrings.common_failed)) },
    )
}

@Composable
private fun ColumnScope.UserStatusSection(
    userStatusState: UserStatusState,
    emojiPickerRenderer: EmojiPickerRenderer,
) {
    HorizontalDivider(
        thickness = 1.dp,
        color = ElementTheme.colors.bgSubtleSecondary,
    )
    UserStatusView(
        state = userStatusState,
        emojiPickerRenderer = emojiPickerRenderer,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ColumnScope.MultiAccountSection(
    state: PreferencesRootState,
    onAddAccountClick: () -> Unit,
    onSwitchToSession: (SessionId) -> Unit,
) {
    HorizontalDivider(
        thickness = 8.dp,
        color = ElementTheme.colors.bgSubtleSecondary,
    )
    AccountSwitchSection(
        otherAccounts = state.otherSessions,
        isExpanded = state.isOtherAccountsSectionExpanded,
        canAddAccount = true,
        onToggleExpand = { state.eventSink(PreferencesRootEvent.ToggleOtherAccountsExpanded) },
        onSelectAccount = onSwitchToSession,
        onAddAccountClick = onAddAccountClick,
    )
}

@Composable
private fun AppSettingsSection(
    state: PreferencesRootState,
    onOpenMessageTextSize: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenMediaSettings: () -> Unit,
) {
    PreferenceCategory(
        title = stringResource(CommonStrings.common_app_settings),
    ) {
        PreferenceDropdown(
            icon = CompoundIcons.DarkMode(),
            dropDownIcon = CompoundIcons.ChevronUpDown(),
            title = stringResource(id = CommonStrings.common_appearance),
            selectedOption = state.theme,
            options = state.availableThemeOptions,
            onSelectOption = { themeOption ->
                state.eventSink(PreferencesRootEvent.SetTheme(themeOption))
            }
        )
        ListItem(
            content = { Text(stringResource(id = R.string.screen_settings_message_text_size_title)) },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.TextFormatting())),
            trailingContent = ListItemContent.Text(state.messageTextSize.toString()),
            onClick = onOpenMessageTextSize,
        )
        ListItem(
            content = { Text(stringResource(id = CommonStrings.common_media_upload_quality)) },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Image())),
            onClick = onOpenMediaSettings,
        )
        ListItem(
            content = { Text(stringResource(id = CommonStrings.common_screen_lock)) },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Lock())),
            onClick = onOpenLockScreenSettings,
        )
        if (state.showLocationSettings) {
            ListItem(
                content = { Text(stringResource(id = CommonStrings.common_location_sharing)) },
                leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.LocationPin())),
                onClick = onOpenLocationSettings,
            )
        }
    }
}

@Composable
private fun ColumnScope.FreewaySection(
    state: PreferencesRootState,
    onUsernameClick: () -> Unit,
    onLanguageClick: () -> Unit,
) {
    ListItem(
        content = { Text(stringResource(id = FreewayR.string.freeway_username_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.UserProfile())),
        trailingContent = state.username?.let { ListItemContent.Text("@$it") },
        onClick = onUsernameClick,
    )
    ListItem(
        content = { Text(stringResource(id = FreewayR.string.freeway_translation_language)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Translate())),
        trailingContent = ListItemContent.Text(
            if (state.language == FreewayLanguages.AUTOMATIC) {
                stringResource(id = FreewayR.string.freeway_translation_language_automatic)
            } else {
                FreewayLanguages.flaggedName(state.language)
            }
        ),
        onClick = onLanguageClick,
    )
    HorizontalDivider()
}

// Freeway has no analytics, labs or developer options.
@Composable
private fun ColumnScope.GeneralSection(
    onOpenAbout: () -> Unit,
) {
    HorizontalDivider(
        thickness = 1.dp,
        color = ElementTheme.colors.bgSubtleSecondary,
    )
    ListItem(
        content = { Text(stringResource(id = CommonStrings.common_about)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Info())),
        onClick = onOpenAbout,
    )
}

@Composable
private fun ColumnScope.Footer(
    version: String,
) {
    Text(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        textAlign = TextAlign.Center,
        text = version,
        style = ElementTheme.typography.fontBodySmRegular,
        color = ElementTheme.colors.textSecondary,
    )
}

@PreviewWithLargeHeight
@Composable
internal fun PreferencesRootViewLightPreview(@PreviewParameter(PreferencesRootStatePreviewParam::class) state: PreferencesRootState) =
    ElementPreviewLight(
        drawableFallbackForImages = CommonDrawables.sample_avatar,
    ) { ContentToPreview(state) }

@PreviewWithLargeHeight
@Composable
internal fun PreferencesRootViewDarkPreview(@PreviewParameter(PreferencesRootStatePreviewParam::class) state: PreferencesRootState) =
    ElementPreviewDark(
        drawableFallbackForImages = CommonDrawables.sample_avatar,
    ) { ContentToPreview(state) }

@ExcludeFromCoverage
@Composable
private fun ContentToPreview(state: PreferencesRootState) {
    PreferencesRootView(
        state = state,
        emojiPickerRenderer = NoOpEmojiPickerRenderer,
        onBackClick = {},
        onAddAccountClick = {},
        onSwitchToSession = {},
        onOpenLocationSettings = {},
        onOpenMediaSettings = {},
        onOpenAbout = {},
        onOpenMessageTextSize = {},
        onOpenLockScreenSettings = {},
        onEditProfileClick = {},
        onUsernameClick = {},
        onLanguageClick = {},
        onModerationAndSafetyClick = {},
        onOpenNotificationSettings = {},
        onSignOutClick = {},
        onDeactivateClick = {},
    )
}
