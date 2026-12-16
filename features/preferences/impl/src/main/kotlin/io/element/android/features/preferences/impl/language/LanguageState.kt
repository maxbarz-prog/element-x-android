/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.language

import kotlinx.collections.immutable.ImmutableList

data class LanguageState(
    /** The chosen language code, or an empty string for the phone's language. */
    val selected: String,
    val languages: ImmutableList<String>,
    val eventSink: (LanguageEvent) -> Unit,
)
