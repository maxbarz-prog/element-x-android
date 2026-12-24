/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import timber.log.Timber
import java.util.Locale

/**
 * Speech-to-text for the message composer, in the phone's language, preferring the phone's own recogniser.
 *
 * Android's recogniser stops after a pause in speech, so it is restarted until [stop] is called, keeping what was said so far.
 * Use it from the main thread only, once [Freeway.init] has run.
 *
 * @param onTranscript receives everything heard so far, each time it changes.
 * @param onEnded called when listening stops by itself because the recogniser failed.
 */
class FreewayDictation(
    private val onTranscript: (String) -> Unit,
    private val onEnded: () -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null
    private var isListening = false
    private var useOnDevice = Freeway.appContext?.let(::canUseOnDevice) ?: false

    /** What was said before the recogniser's last restart. */
    private var finished = ""

    /** What is being said now, which the recogniser may still revise. */
    private var partial = ""

    val transcript: String
        get() = join(finished, partial)

    fun start() {
        if (isListening || Freeway.appContext == null) return
        isListening = true
        finished = ""
        partial = ""
        listen()
    }

    /** Stops listening and returns everything heard. */
    fun stop(): String {
        isListening = false
        release()
        return transcript
    }

    private fun listen() {
        release()
        val context = Freeway.appContext ?: return
        val newRecognizer = if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer = newRecognizer
        newRecognizer.setRecognitionListener(listener)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, useOnDevice)
        newRecognizer.startListening(intent)
    }

    private fun release() {
        recognizer?.let {
            it.setRecognitionListener(null)
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    /** Keeps what was heard in the session that just finished, and starts a new one while the user is still dictating. */
    private fun finishSegment(segment: String?) {
        finished = join(finished, segment?.takeIf { it.isNotBlank() } ?: partial)
        partial = ""
        onTranscript(transcript)
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
            if (!isListening || text.isBlank()) return
            partial = text
            onTranscript(transcript)
        }

        override fun onResults(results: Bundle?) {
            if (!isListening) return
            finishSegment(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
            listen()
        }

        override fun onError(error: Int) {
            if (!isListening) return
            when (error) {
                // The user paused: carry on listening.
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    finishSegment(null)
                    listen()
                }
                // The phone's own recogniser lacks this language: use the regular one instead.
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> if (useOnDevice) {
                    useOnDevice = false
                    finishSegment(null)
                    listen()
                } else {
                    end()
                }
                else -> {
                    Timber.w("Dictation stopped: recogniser error $error")
                    end()
                }
            }
        }

        private fun end() {
            finishSegment(null)
            isListening = false
            release()
            onEnded()
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /** A message in the chat, given to the tidying service so it can match names, terms and tone. */
    @Serializable
    data class ContextMessage(val sender: String, val text: String)

    @Serializable
    private data class TidyRequest(val text: String, val language: String, val context: List<ContextMessage>)

    @Serializable
    private data class TidyResponse(val text: String)

    companion object {
        private const val TIDY_TIMEOUT_MS = 8_000L

        /** The phone's language, as a BCP-47 code. */
        val language: String
            get() = Locale.getDefault().toLanguageTag().ifEmpty { "en" }

        /** Whether the phone can turn speech into text; when it can't, the composer has no microphone. */
        fun isAvailable(): Boolean = Freeway.appContext?.let { SpeechRecognizer.isRecognitionAvailable(it) } ?: false

        private fun canUseOnDevice(context: Context): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        }

        private fun join(first: String, second: String): String = listOf(first, second).filter { it.isNotBlank() }.joinToString(" ").trim()

        /**
         * Asks the Freeway service to turn a raw [transcript] into a well-written message, using the chat's recent messages, oldest first.
         * Returns `null` when the service can't help in time; the caller then keeps the transcript.
         */
        suspend fun tidy(transcript: String, context: List<ContextMessage>): String? {
            val body = Freeway.json.encodeToString(TidyRequest(text = transcript, language = language, context = context.takeLast(5)))
            return withTimeoutOrNull(TIDY_TIMEOUT_MS) {
                val reply = Freeway.send("${Freeway.TRANSLATE_BASE_URL}/tidy", "POST", body) ?: return@withTimeoutOrNull null
                if (reply.status != 200) {
                    Timber.w("Tidying failed: HTTP ${reply.status}")
                    return@withTimeoutOrNull null
                }
                runCatching { Freeway.json.decodeFromString<TidyResponse>(reply.body).text }.getOrNull()?.takeIf { it.isNotBlank() }
            }
        }
    }
}
