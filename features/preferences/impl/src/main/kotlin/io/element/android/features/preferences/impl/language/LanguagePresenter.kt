/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.freeway.FreewayLanguages
import kotlinx.collections.immutable.toImmutableList

@Inject
class LanguagePresenter : Presenter<LanguageState> {
    @Composable
    override fun present(): LanguageState {
        var selected by remember { mutableStateOf(FreewayLanguages.stored) }
        val languages = remember { FreewayLanguages.all.toImmutableList() }

        fun handleEvent(event: LanguageEvent) {
            when (event) {
                is LanguageEvent.Select -> {
                    FreewayLanguages.stored = event.language
                    selected = event.language
                }
            }
        }

        return LanguageState(
            selected = selected,
            languages = languages,
            eventSink = ::handleEvent,
        )
    }
}
