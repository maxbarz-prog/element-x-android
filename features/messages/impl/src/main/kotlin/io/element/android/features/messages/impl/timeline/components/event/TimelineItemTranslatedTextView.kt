/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components.event

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.messages.impl.freeway.LocalFreewayTranslationToggles
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemEmoteContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextContent
import io.element.android.libraries.androidutils.text.LinkifyHelper
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.utils.LocalUiTestMode
import io.element.android.libraries.freeway.FreewayDisplay
import io.element.android.libraries.freeway.FreewayTranslator
import io.element.android.libraries.freeway.R as FreewayR
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.ui.common.layout.ContentAvoidingLayout
import io.element.android.libraries.ui.common.layout.ContentAvoidingLayoutData
import io.element.android.wysiwyg.link.Link

/**
 * Shows an incoming text message in the reader's language: "Translating…" while its translation is on the way, then
 * the translation. A tap on the bubble reveals a link to switch between the translation and the original.
 */
@Composable
internal fun TimelineItemTranslatedTextView(
    eventId: EventId?,
    content: TimelineItemTextBasedContent,
    onLinkClick: (Link) -> Unit,
    onLinkLongClick: (Link) -> Unit,
    onContentLayoutChange: (ContentAvoidingLayoutData) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Emotes carry the sender's name in their body, so they are shown as written.
    if (eventId == null || content is TimelineItemEmoteContent || LocalInspectionMode.current || LocalUiTestMode.current) {
        TimelineItemTextView(content, onLinkClick, onLinkLongClick, modifier, onContentLayoutChange)
        return
    }
    val body = content.body
    LaunchedEffect(body) {
        // The Freeway services aren't set up when the app runs without them (e.g. in tests): show the original then.
        runCatching { FreewayTranslator.translateWithRetries(body) }
    }
    val version by FreewayTranslator.version.collectAsState()
    val display = remember(body, version) {
        runCatching { FreewayTranslator.display(body) }.getOrDefault(FreewayDisplay.Original)
    }
    when (display) {
        FreewayDisplay.Original -> TimelineItemTextView(content, onLinkClick, onLinkLongClick, modifier, onContentLayoutChange)
        FreewayDisplay.Pending -> Text(
            text = stringResource(FreewayR.string.freeway_translation_in_progress),
            modifier = modifier,
            style = ElementTheme.typography.fontBodyLgRegular,
            fontStyle = FontStyle.Italic,
            color = ElementTheme.colors.textSecondary,
            onTextLayout = ContentAvoidingLayout.measureLastTextLine(onContentLayoutChange = onContentLayoutChange),
        )
        is FreewayDisplay.Translated -> {
            val toggles = LocalFreewayTranslationToggles.current
            val key = eventId.value
            val showOriginal = toggles.isShowingOriginal(key)
            val translatedText = display.translation.text
            val translatedContent = remember(translatedText, content.isEdited) {
                TimelineItemTextContent(
                    body = translatedText,
                    htmlDocument = null,
                    formattedBody = LinkifyHelper.linkify(translatedText),
                    isEdited = content.isEdited,
                )
            }
            val shownContent = if (showOriginal) content else translatedContent
            if (toggles.isRevealed(key)) {
                Column(modifier) {
                    TimelineItemTextView(shownContent, onLinkClick, onLinkLongClick)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (showOriginal) FreewayR.string.freeway_translation_show_translation else FreewayR.string.freeway_translation_show_original
                        ),
                        modifier = Modifier.clickable { toggles.toggleOriginal(key) },
                        style = ElementTheme.typography.fontBodySmMedium,
                        color = ElementTheme.colors.textActionAccent,
                        // The link is the last line, so the timestamp avoids it.
                        onTextLayout = ContentAvoidingLayout.measureLastTextLine(onContentLayoutChange = onContentLayoutChange),
                    )
                }
            } else {
                TimelineItemTextView(shownContent, onLinkClick, onLinkLongClick, modifier, onContentLayoutChange)
            }
        }
    }
}
