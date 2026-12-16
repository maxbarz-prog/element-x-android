/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.language

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.freeway.FreewayLanguages
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun LanguageView(
    state: LanguageState,
    onBackClick: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    fun select(language: String) {
        state.eventSink(LanguageEvent.Select(language))
        onDone()
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                titleStr = stringResource(FreewayR.string.freeway_translation_language),
                navigationIcon = { BackButton(onClick = onBackClick) },
            )
        },
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            item {
                LanguageItem(
                    name = stringResource(FreewayR.string.freeway_translation_language_automatic),
                    isSelected = state.selected == FreewayLanguages.AUTOMATIC,
                    onClick = { select(FreewayLanguages.AUTOMATIC) },
                )
            }
            items(state.languages) { language ->
                LanguageItem(
                    name = FreewayLanguages.flaggedName(language),
                    isSelected = state.selected == language,
                    onClick = { select(language) },
                )
            }
        }
    }
}

@Composable
private fun LanguageItem(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        content = { Text(name) },
        trailingContent = if (isSelected) ListItemContent.Icon(IconSource.Vector(CompoundIcons.Check())) else null,
        onClick = onClick,
    )
}

@PreviewsDayNight
@Composable
internal fun LanguageViewPreview(@PreviewParameter(LanguageStatePreviewParam::class) state: LanguageState) =
    ElementPreview {
        LanguageView(
            state = state,
            onBackClick = {},
            onDone = {},
        )
    }
