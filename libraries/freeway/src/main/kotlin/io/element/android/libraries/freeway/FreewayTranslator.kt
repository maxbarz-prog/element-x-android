/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import android.os.Build
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** A message as the reader should see it. */
@Serializable
data class FreewayTranslation(
    val text: String,
    /** The message was already in the reader's language, so it is shown as written. */
    val isSameLanguage: Boolean,
)

/** What a message view should show for an incoming message right now. */
sealed interface FreewayDisplay {
    /** The message as written: it is in the reader's language, or no translation can be had. */
    data object Original : FreewayDisplay
    data class Translated(val translation: FreewayTranslation) : FreewayDisplay
    /** The message is in another language and its translation is on the way; the original stays hidden. */
    data object Pending : FreewayDisplay
}

/**
 * Translates incoming messages through the Freeway translation service and remembers the results.
 *
 * Views read [version] so they redraw the moment a translation arrives, then ask [display] what to show.
 */
object FreewayTranslator {
    private const val MAXIMUM_LENGTH = 4000
    private const val MAXIMUM_STORED = 5000
    private const val RETRY_DELAY_AFTER_FAILURE_MS = 5_000L
    private const val RETRY_FAILED_AFTER_MS = 30_000L
    private const val RETRY_ATTEMPTS = 6
    private const val RETRY_INTERVAL_MS = 31_000L

    @Serializable
    private data class Key(val text: String, val language: String)

    @Serializable
    private data class StoredEntry(val key: Key, val translation: FreewayTranslation)

    @Serializable
    private data class RequestBody(val text: String, val target: String)

    @Serializable
    private data class ResponseBody(
        val translation: String,
        @SerialName("same_language") val sameLanguage: Boolean? = null,
    )

    @Serializable
    private data class LanguageBody(val language: String)

    @Serializable
    private data class AnnounceBody(@SerialName("room_id") val roomId: String, val text: String)

    private val lock = Mutex()
    private val cache = LinkedHashMap<Key, FreewayTranslation>()
    private val failedAt = HashMap<Key, Long>()
    private val foreign = HashMap<Key, Boolean?>()
    private val inFlight = HashMap<Key, CompletableDeferred<FreewayTranslation?>>()
    private var lastFailure = 0L
    private var saveJob: Job? = null

    private val _version = MutableStateFlow(0)

    /** Changes whenever a translation arrives or fails, so views know to look again. */
    val version: StateFlow<Int> = _version.asStateFlow()

    private val storeFile: File get() = File(Freeway.cacheDir, "FreewayTranslations.json")

    /** Read straight away (the file is small), so saved translations show from the very first frame, as on iPhone. */
    internal fun load() {
        val entries = runCatching {
            Freeway.json.decodeFromString(ListSerializer(StoredEntry.serializer()), storeFile.readText())
        }.getOrNull() ?: return
        synchronized(cache) { entries.forEach { cache[it.key] = it.translation } }
        _version.value++
    }

    /**
     * What to show for an incoming message right now. Decided at once, so a clearly foreign message shows "Translating…"
     * from its first frame instead of flashing its original. The language check runs once per message.
     */
    fun display(text: String, language: String = FreewayLanguages.target): FreewayDisplay {
        val key = Key(text, language)
        synchronized(cache) {
            cache[key]?.let { return if (it.isSameLanguage) FreewayDisplay.Original else FreewayDisplay.Translated(it) }
            if (!isTranslatable(text) || failedAt[key] != null) return FreewayDisplay.Original
        }
        return if (isForeign(key) == true) FreewayDisplay.Pending else FreewayDisplay.Original
    }

    /**
     * Fetches the translation of an incoming message if it isn't known yet. Returns `null` when the message doesn't
     * need translating or the service can't be reached; the view then shows the original.
     */
    suspend fun translate(text: String, language: String = FreewayLanguages.target): FreewayTranslation? {
        if (!isTranslatable(text)) return null
        val key = Key(text, language)
        val now = System.currentTimeMillis()
        var running: CompletableDeferred<FreewayTranslation?>? = null
        val mine = CompletableDeferred<FreewayTranslation?>()
        lock.withLock {
            synchronized(cache) { cache[key] }?.let { return it }
            running = inFlight[key]
            if (running == null) {
                if (now - lastFailure < RETRY_DELAY_AFTER_FAILURE_MS) {
                    // After a failure, messages are shown untranslated for a while instead of each one waiting on a dead service.
                    synchronized(cache) { failedAt.putIfAbsent(key, now) }
                    _version.value++
                    return null
                }
                synchronized(cache) { failedAt[key] }?.let { failed -> if (now - failed < RETRY_FAILED_AFTER_MS) return null }
                inFlight[key] = mine
            }
        }
        running?.let { return it.await() }

        val translation = request(key)
        lock.withLock {
            inFlight.remove(key)
            synchronized(cache) {
                if (translation != null) {
                    cache[key] = translation
                    failedAt.remove(key)
                } else {
                    failedAt[key] = System.currentTimeMillis()
                    lastFailure = System.currentTimeMillis()
                }
            }
        }
        mine.complete(translation)
        _version.value++
        if (translation != null) scheduleSave()
        return translation
    }

    /**
     * [translate], tried again when it fails, as on iPhone: up to 6 attempts about 31 s apart, so a brief outage doesn't leave
     * the message untranslated. Text that is clearly already in the reader's language isn't sent at all.
     */
    suspend fun translateWithRetries(text: String, language: String = FreewayLanguages.target): FreewayTranslation? {
        if (!isTranslatable(text) || isForeign(Key(text, language)) == false) return null
        repeat(RETRY_ATTEMPTS) { attempt ->
            translate(text, language)?.let { return it }
            if (attempt < RETRY_ATTEMPTS - 1) delay(RETRY_INTERVAL_MS)
        }
        return null
    }

    /** Tells the service which language this user reads in, so messages sent to them are translated before they open the chat. */
    fun registerReadingLanguage() {
        val body = Freeway.json.encodeToString(LanguageBody.serializer(), LanguageBody(FreewayLanguages.target))
        Freeway.scope.launch { Freeway.send("${Freeway.TRANSLATE_BASE_URL}/language", "PUT", body) }
    }

    /** Announces a message the user just sent, so the service can translate it for the chat's other members straight away. */
    fun announceOutgoingMessage(text: String, roomId: String) {
        if (!isTranslatable(text)) return
        val body = Freeway.json.encodeToString(AnnounceBody.serializer(), AnnounceBody(roomId, text))
        Freeway.scope.launch { Freeway.send("${Freeway.TRANSLATE_BASE_URL}/announce", "POST", body) }
    }

    /** Whether there is anything in the text worth sending for translation. */
    fun isTranslatable(text: String): Boolean = text.length <= MAXIMUM_LENGTH && text.any { it.isLetter() }

    /** [detectForeign], remembered per message so it runs only once. */
    private fun isForeign(key: Key): Boolean? {
        synchronized(cache) { if (foreign.containsKey(key)) return foreign[key] }
        val verdict = detectForeign(key.text, key.language)
        synchronized(cache) {
            if (foreign.size >= MAXIMUM_STORED) foreign.clear()
            foreign[key] = verdict
        }
        return verdict
    }

    /**
     * Checked on the phone, with no request: `true` when the text is clearly in another language, `false` when it is
     * clearly in the reader's, and `null` when it is too short or mixed to tell, or the phone can't tell.
     */
    private fun detectForeign(text: String, language: String): Boolean? {
        if (text.length < 12 || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val manager = Freeway.textClassificationManager ?: return null
        return runCatching {
            val result = manager.textClassifier.detectLanguage(TextLanguage.Request.Builder(text).build())
            if (result.localeHypothesisCount == 0) return null
            val locale = result.getLocale(0)
            if (result.getConfidenceScore(locale) < 0.8f) return null
            baseLanguage(locale.toLanguageTag()) != baseLanguage(language)
        }.getOrNull()
    }

    private fun baseLanguage(code: String) = code.substringBefore('-').lowercase()

    private suspend fun request(key: Key): FreewayTranslation? {
        val body = Freeway.json.encodeToString(RequestBody.serializer(), RequestBody(key.text, key.language))
        val reply = Freeway.send("${Freeway.TRANSLATE_BASE_URL}/translate", "POST", body) ?: return null
        if (reply.status != 200) return null
        val decoded = runCatching { Freeway.json.decodeFromString(ResponseBody.serializer(), reply.body) }.getOrNull() ?: return null
        return FreewayTranslation(decoded.translation, decoded.sameLanguage ?: false)
    }

    /** Writes the saved translations shortly after the last change, so a burst of new ones costs a single write. */
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = Freeway.scope.launch {
            delay(2_000)
            val entries = synchronized(cache) { cache.entries.toList().takeLast(MAXIMUM_STORED).map { StoredEntry(it.key, it.value) } }
            runCatching { storeFile.writeText(Freeway.json.encodeToString(ListSerializer(StoredEntry.serializer()), entries)) }
        }
    }
}

private val Freeway.textClassificationManager: TextClassificationManager?
    get() = appContext?.getSystemService(TextClassificationManager::class.java)
