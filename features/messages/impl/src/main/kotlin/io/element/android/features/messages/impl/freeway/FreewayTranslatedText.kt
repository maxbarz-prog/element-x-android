/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.freeway

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemEmoteContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContent
import io.element.android.libraries.designsystem.utils.LocalUiTestMode
import io.element.android.libraries.freeway.FreewayDisplay
import io.element.android.libraries.freeway.FreewayTranslator
import io.element.android.libraries.freeway.R as FreewayR
import io.element.android.libraries.matrix.api.timeline.item.event.EventContent
import io.element.android.libraries.matrix.api.timeline.item.event.MessageContent
import io.element.android.libraries.matrix.api.timeline.item.event.NoticeMessageType
import io.element.android.libraries.matrix.api.timeline.item.event.TextMessageType

/**
 * Whether Freeway shows this message's text in the reader's language, like the timeline bubble: text messages and
 * notices from someone else. Emotes carry the sender's name in their body, so they are shown as written.
 */
fun EventContent?.isFreewayTranslatable(isMine: Boolean): Boolean =
    !isMine && this is MessageContent && (type is TextMessageType || type is NoticeMessageType)

/** The text Freeway translates for a message: its plain body, as the timeline bubble uses it. */
fun EventContent?.freewayTranslatableBody(): String? = (this as? MessageContent)?.body?.trimEnd()

/**
 * What to show in place of a message from someone else, by the same rules as the timeline bubble: `null` when the
 * original should show (it is in the reader's language, or can't be translated), "Translating…" while its translation
 * is on the way, then the translation. Always `null` when [translate] is false.
 */
@Composable
fun freewayTranslation(text: String, translate: Boolean = true): String? {
    // The Freeway services aren't set up when the app runs without them (e.g. in previews and tests): show the original then.
    if (!translate || LocalInspectionMode.current || LocalUiTestMode.current) return null
    LaunchedEffect(text) {
        runCatching { FreewayTranslator.translateWithRetries(text) }
    }
    val version by FreewayTranslator.version.collectAsState()
    val display = remember(text, version) {
        runCatching { FreewayTranslator.display(text) }.getOrDefault(FreewayDisplay.Original)
    }
    return when (display) {
        FreewayDisplay.Original -> null
        FreewayDisplay.Pending -> stringResource(FreewayR.string.freeway_translation_in_progress)
        is FreewayDisplay.Translated -> display.translation.text
    }
}

/**
 * The bodies of the loaded messages whose bubbles show a translation (someone else's text messages and notices),
 * in the timeline's order, newest first, ready for [FreewayTranslator.prefetch].
 */
internal fun List<TimelineItem>.freewayTranslatableTexts(): List<String> = mapNotNull { item ->
    val event = item as? TimelineItem.Event ?: return@mapNotNull null
    val content = event.content as? TimelineItemTextBasedContent ?: return@mapNotNull null
    content.body.takeIf { !event.isMine && event.eventId != null && content !is TimelineItemEmoteContent }
}
