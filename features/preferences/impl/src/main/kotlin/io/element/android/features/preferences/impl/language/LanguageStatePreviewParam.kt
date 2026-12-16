/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.language

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import kotlinx.collections.immutable.persistentListOf

class LanguageStatePreviewParam : PreviewParameterProvider<LanguageState> {
    override val values: Sequence<LanguageState>
        get() = sequenceOf(
            aLanguageState(),
            aLanguageState(selected = "fr"),
        )
}

fun aLanguageState(
    selected: String = "",
    eventSink: (LanguageEvent) -> Unit = {},
) = LanguageState(
    selected = selected,
    languages = persistentListOf("en", "es", "fr", "th", "zh-Hans"),
    eventSink = eventSink,
)
