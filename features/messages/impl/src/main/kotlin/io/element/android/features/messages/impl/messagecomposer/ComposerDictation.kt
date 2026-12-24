/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import android.text.SpannableStringBuilder
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.element.android.libraries.freeway.FreewayDictation
import io.element.android.libraries.textcomposer.model.DictationState
import io.element.android.libraries.textcomposer.model.MarkdownTextEditorState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Freeway's dictation in the composer: shows what the user says in the text field as they speak, after anything already typed,
 * then has the Freeway service tidy it up using the chat's recent messages.
 */
@Stable
internal class ComposerDictation(
    private val textState: MarkdownTextEditorState,
    private val scope: CoroutineScope,
    private val recentMessages: suspend () -> List<FreewayDictation.ContextMessage>,
) {
    var state by mutableStateOf(if (FreewayDictation.isAvailable()) DictationState.Idle else DictationState.Unavailable)
        private set

    private val dictation = FreewayDictation(onTranscript = ::show, onEnded = ::finish)

    /** Where the dictated text starts in the composer, and how long it is now. */
    private var start = 0
    private var length = 0
    private var addedSpace = false
    private var tidyJob: Job? = null

    fun start() {
        if (state != DictationState.Idle) return
        val current = textState.text.value()
        addedSpace = current.isNotEmpty() && !current.last().isWhitespace()
        start = current.length + if (addedSpace) 1 else 0
        length = 0
        if (addedSpace) {
            textState.text.update(SpannableStringBuilder(current).append(' '), true)
        }
        state = DictationState.Listening
        dictation.start()
    }

    /** Stops listening and tidies up what was said. */
    fun finish() {
        if (state != DictationState.Listening) return
        val transcript = dictation.stop()
        if (transcript.isBlank()) {
            replaceDictated("")
            if (addedSpace) removeAddedSpace()
            state = DictationState.Idle
            return
        }
        replaceDictated(transcript)
        state = DictationState.Tidying
        tidyJob = scope.launch {
            // On any failure the raw transcript stays, for the user to edit.
            FreewayDictation.tidy(transcript, recentMessages())?.let(::replaceDictated)
            state = DictationState.Idle
        }
    }

    /** Stops without tidying, e.g. when the message is sent or the composer goes away. */
    fun cancel() {
        dictation.stop()
        tidyJob?.cancel()
        tidyJob = null
        if (state != DictationState.Unavailable) state = DictationState.Idle
    }

    private fun show(transcript: String) {
        if (state == DictationState.Listening) replaceDictated(transcript)
    }

    private fun replaceDictated(text: String) {
        val current = SpannableStringBuilder(textState.text.value())
        val from = start.coerceIn(0, current.length)
        val to = (start + length).coerceIn(from, current.length)
        current.replace(from, to, text)
        textState.text.update(current, true)
        length = text.length
        val cursor = from + text.length
        textState.selection = cursor..cursor
    }

    private fun removeAddedSpace() {
        val current = SpannableStringBuilder(textState.text.value())
        val spaceIndex = start - 1
        if (spaceIndex in 0 until current.length && current[spaceIndex] == ' ') {
            current.delete(spaceIndex, spaceIndex + 1)
            textState.text.update(current, true)
            textState.selection = spaceIndex..spaceIndex
        }
    }
}
