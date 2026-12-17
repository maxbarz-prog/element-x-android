/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.login.impl.screens.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.login.impl.R
import io.element.android.features.login.impl.login.LoginModeEvent
import io.element.android.features.login.impl.login.LoginModeView
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.designsystem.atomic.atoms.ElementLogoAtom
import io.element.android.libraries.designsystem.atomic.atoms.ElementLogoAtomSize
import io.element.android.libraries.designsystem.atomic.molecules.ButtonColumnMolecule
import io.element.android.libraries.designsystem.atomic.pages.FlowStepPage
import io.element.android.libraries.designsystem.atomic.pages.OnBoardingPage
import io.element.android.libraries.designsystem.components.BigIcon
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.OutlinedButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.freeway.FreewaySignIn
import io.element.android.libraries.matrix.api.accountprovider.freewayAccountProvider
import io.element.android.libraries.matrix.api.auth.OAuthDetails
import io.element.android.libraries.permissions.api.localnetwork.LocalNetworkPermissionDialogView
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.freeway.R as FreewayR

/**
 * Ref: https://www.figma.com/design/pDlJZGBsri47FNTXMnEdXB/Compound-Android-Templates?node-id=41-6503
 *
 * Freeway: the start screen only offers Apple, Google and password sign-in to the Freeway server.
 */
@Composable
fun OnBoardingView(
    state: OnBoardingState,
    onBackClick: () -> Unit,
    onContinueWith: (FreewaySignIn.Provider) -> Unit,
    onOAuthDetails: (OAuthDetails) -> Unit,
    onNeedLoginPassword: () -> Unit,
    onLearnMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loginView = @Composable {
        LoginModeView(
            loginMode = state.loginModeState.loginMode,
            onClearError = {
                state.eventSink(OnBoardingEvent.ClearError)
            },
            onLearnMoreClick = onLearnMoreClick,
            onOAuthDetails = onOAuthDetails,
            onNeedLoginPassword = onNeedLoginPassword,
        )
        LocalNetworkPermissionDialogView(
            dialog = state.loginModeState.localNetworkPermissionDialog,
            onSubmit = {
                state.loginModeState.eventSink(LoginModeEvent.RequestLocalNetworkPermission)
            },
            onDismiss = {
                state.loginModeState.eventSink(LoginModeEvent.DismissLocalNetworkPermission)
            }
        )
        AsyncActionView(
            async = state.freewaySignInAction,
            // On success the app moves on to the signed-in screens, as after a password login.
            onSuccess = {},
            onErrorDismiss = { state.eventSink(OnBoardingEvent.ClearFreewaySignInError) },
            errorMessage = { stringResource(FreewayR.string.freeway_onboarding_sign_in_failed) },
        )
    }
    val buttons = @Composable {
        OnBoardingButtons(
            state = state,
            onContinueWith = onContinueWith,
        )
    }

    if (state.isAddingAccount) {
        AddOtherAccountScaffold(
            modifier = modifier,
            loginView = loginView,
            buttons = buttons,
            onBackClick = onBackClick,
        )
    } else {
        AddFirstAccountScaffold(
            modifier = modifier,
            state = state,
            loginView = loginView,
            buttons = buttons,
            onBackClick = onBackClick,
        )
    }
}

@Composable
private fun AddFirstAccountScaffold(
    state: OnBoardingState,
    loginView: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnBoardingPage(
        modifier = modifier,
        renderBackground = state.onBoardingLogoResId == null,
        content = {
            Box(
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.onBoardingLogoResId != null) {
                    OnBoardingLogo(
                        onBoardingLogoResId = state.onBoardingLogoResId,
                    )
                } else {
                    OnBoardingContent()
                }
                if (state.showBackButton) {
                    // Add icon button to "navigate back"
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .align(Alignment.TopEnd),
                    ) {
                        Icon(
                            imageVector = CompoundIcons.Close(),
                            contentDescription = stringResource(CommonStrings.action_cancel),
                        )
                    }
                }
            }
            loginView()
        },
        footer = {
            buttons()
        }
    )
}

/**
 * Ref: https://www.figma.com/design/kEAcfun9iSpszeUDvdKZ6b/ER-351--Multi-account-in-EX?node-id=147-34607
 */
@Composable
private fun AddOtherAccountScaffold(
    loginView: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowStepPage(
        modifier = modifier,
        title = stringResource(R.string.screen_onboarding_add_account_title),
        subTitle = stringResource(R.string.screen_onboarding_add_account_subtitle),
        iconStyle = BigIcon.Style.Default(CompoundIcons.Plus()),
        buttons = { buttons() },
        content = loginView,
        onBackClick = onBackClick,
    )
}

@Composable
private fun OnBoardingContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = BiasAlignment(
                horizontalBias = 0f,
                verticalBias = -0.4f
            )
        ) {
            ElementLogoAtom(
                size = ElementLogoAtomSize.Large,
                modifier = Modifier.padding(top = ElementLogoAtomSize.Large.shadowRadius / 2)
            )
        }
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = BiasAlignment(
                horizontalBias = 0f,
                verticalBias = 0.6f
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalAlignment = CenterHorizontally,
            ) {
                Text(
                    text = stringResource(id = FreewayR.string.freeway_onboarding_title),
                    color = ElementTheme.colors.textPrimary,
                    style = ElementTheme.typography.fontHeadingLgBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(id = FreewayR.string.freeway_onboarding_message),
                    color = ElementTheme.colors.textPrimary,
                    style = ElementTheme.typography.fontBodyLgRegular,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun OnBoardingLogo(
    onBoardingLogoResId: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = onBoardingLogoResId),
            contentDescription = null
        )
    }
}

@Composable
private fun OnBoardingButtons(
    state: OnBoardingState,
    onContinueWith: (FreewaySignIn.Provider) -> Unit,
) {
    val isLoading by remember(state.loginModeState.loginMode) {
        derivedStateOf {
            state.loginModeState.loginMode is AsyncData.Loading
        }
    }

    ButtonColumnMolecule {
        Button(
            text = stringResource(id = FreewayR.string.freeway_onboarding_continue_with_apple),
            onClick = { onContinueWith(FreewaySignIn.Provider.APPLE) },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            text = stringResource(id = FreewayR.string.freeway_onboarding_continue_with_google),
            onClick = { onContinueWith(FreewaySignIn.Provider.GOOGLE) },
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            text = stringResource(id = FreewayR.string.freeway_onboarding_sign_in_with_password),
            showProgress = isLoading,
            onClick = {
                // Always the Freeway server: there is no choice of account provider.
                state.eventSink(OnBoardingEvent.OnSignIn(freewayAccountProvider))
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.onBoardingSignIn)
        )
        OnBoardingAgreement()
    }
}

@Composable
private fun OnBoardingAgreement() {
    val terms = stringResource(FreewayR.string.freeway_onboarding_terms)
    val privacy = stringResource(FreewayR.string.freeway_onboarding_privacy)
    val fullText = stringResource(FreewayR.string.freeway_onboarding_agreement, terms, privacy)
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            textDecoration = TextDecoration.Underline,
            color = ElementTheme.colors.textPrimary,
        )
    )
    val text = buildAnnotatedString {
        append(fullText)
        listOf(terms to TERMS_URL, privacy to PRIVACY_URL).forEach { (linkText, url) ->
            val start = fullText.indexOf(linkText)
            if (start >= 0) {
                addLink(LinkAnnotation.Url(url = url, styles = linkStyles), start, start + linkText.length)
            }
        }
    }
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        text = text,
        style = ElementTheme.typography.fontBodySmRegular,
        color = ElementTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
    )
}

private const val TERMS_URL = "https://freewaychat.com/terms"
private const val PRIVACY_URL = "https://freewaychat.com/privacy"

@PreviewsDayNight
@Composable
internal fun OnBoardingViewPreview(
    @PreviewParameter(OnBoardingStatePreviewParam::class) state: OnBoardingState
) = ElementPreview {
    OnBoardingView(
        state = state,
        onBackClick = {},
        onContinueWith = {},
        onOAuthDetails = {},
        onNeedLoginPassword = {},
        onLearnMoreClick = {},
    )
}
