/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import java.util.Locale

/** The reading language the user picked, and the languages offered. */
object FreewayLanguages {
    private const val LANGUAGE_KEY = "freewayTranslationLanguage"

    /** Stored when the user wants messages in their phone's language. */
    const val AUTOMATIC = ""

    /** The languages offered in settings, as BCP-47 codes. The server's AI translator handles any of these. */
    val all = listOf(
        "af", "sq", "am", "ar", "hy", "az", "eu", "be", "bn", "bs", "bg", "my", "yue", "ca",
        "zh-Hans", "zh-Hant", "hr", "cs", "da", "nl", "en", "et", "fil", "fi", "fr", "gl", "ka",
        "de", "el", "gu", "ha", "he", "hi", "hu", "is", "ig", "id", "ga", "it", "ja", "kn", "kk",
        "km", "ko", "ky", "lo", "lv", "lt", "mk", "ms", "ml", "mt", "mr", "mn", "ne", "nb", "ps",
        "fa", "pl", "pt", "pa", "ro", "ru", "sr", "si", "sk", "sl", "so", "es", "sw", "sv", "tg",
        "ta", "te", "th", "tr", "tk", "uk", "ur", "uz", "vi", "cy", "xh", "yo", "zu",
    )

    /** What the user picked: a language code, or [AUTOMATIC]. */
    var stored: String
        get() = Freeway.preferences.getString(LANGUAGE_KEY, AUTOMATIC) ?: AUTOMATIC
        set(value) {
            Freeway.preferences.edit().putString(LANGUAGE_KEY, value).apply()
            FreewayTranslator.registerReadingLanguage()
        }

    val deviceLanguage: String
        get() = Locale.getDefault().toLanguageTag().ifEmpty { "en" }

    /** The language messages are translated into. */
    val target: String
        get() = stored.ifEmpty { deviceLanguage }

    /** A language's name written in that language, e.g. "ไทย". */
    fun name(language: String): String {
        val locale = Locale.forLanguageTag(language)
        val name = locale.getDisplayName(locale)
        return if (name.isBlank() || name == language) language else name.replaceFirstChar { it.titlecase(locale) }
    }

    /** The name with the flag of the country most associated with the language, e.g. "🇹🇭 ไทย". */
    fun flaggedName(language: String): String {
        val region = flagRegions[language] ?: return name(language)
        val flag = region.uppercase().map { String(Character.toChars(127_397 + it.code)) }.joinToString("")
        return "$flag ${name(language)}"
    }

    private val flagRegions = mapOf(
        "af" to "ZA", "sq" to "AL", "am" to "ET", "ar" to "SA", "hy" to "AM", "az" to "AZ", "eu" to "ES", "be" to "BY",
        "bn" to "BD", "bs" to "BA", "bg" to "BG", "my" to "MM", "yue" to "HK", "ca" to "AD", "zh-Hans" to "CN",
        "zh-Hant" to "TW", "hr" to "HR", "cs" to "CZ", "da" to "DK", "nl" to "NL", "en" to "GB", "et" to "EE",
        "fil" to "PH", "fi" to "FI", "fr" to "FR", "gl" to "ES", "ka" to "GE", "de" to "DE", "el" to "GR", "gu" to "IN",
        "ha" to "NG", "he" to "IL", "hi" to "IN", "hu" to "HU", "is" to "IS", "ig" to "NG", "id" to "ID", "ga" to "IE",
        "it" to "IT", "ja" to "JP", "kn" to "IN", "kk" to "KZ", "km" to "KH", "ko" to "KR", "ky" to "KG", "lo" to "LA",
        "lv" to "LV", "lt" to "LT", "mk" to "MK", "ms" to "MY", "ml" to "IN", "mt" to "MT", "mr" to "IN", "mn" to "MN",
        "ne" to "NP", "nb" to "NO", "ps" to "AF", "fa" to "IR", "pl" to "PL", "pt" to "BR", "pa" to "IN", "ro" to "RO",
        "ru" to "RU", "sr" to "RS", "si" to "LK", "sk" to "SK", "sl" to "SI", "so" to "SO", "es" to "ES", "sw" to "TZ",
        "sv" to "SE", "tg" to "TJ", "ta" to "IN", "te" to "IN", "th" to "TH", "tr" to "TR", "tk" to "TM", "uk" to "UA",
        "ur" to "PK", "uz" to "UZ", "vi" to "VN", "cy" to "GB", "xh" to "ZA", "yo" to "NG", "zu" to "ZA",
    )
}
