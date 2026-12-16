/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.language

sealed interface LanguageEvent {
    /** [language] is a language code, or [io.element.android.libraries.freeway.FreewayLanguages.AUTOMATIC]. */
    data class Select(val language: String) : LanguageEvent
}
