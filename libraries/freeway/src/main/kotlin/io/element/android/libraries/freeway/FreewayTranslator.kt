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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    private const val MAXIMUM_BATCH_SIZE = 50
    private const val BATCH_TIMEOUT_SECONDS = 30L
    private const val BATCH_UNAVAILABLE_RECHECK_MS = 15 * 60_000L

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
    private data class BatchRequestBody(val items: List<RequestBody>)

    /** One result per requested item, in the same order; `null` where that item couldn't be translated. */
    @Serializable
    private data class BatchResponseBody(val results: List<ResponseBody?>)

    private sealed interface BatchOutcome {
        data class Results(val translations: List<FreewayTranslation?>) : BatchOutcome
        /** The service doesn't offer batches yet, so each message is fetched on its own. */
        data object Unavailable : BatchOutcome
        data object Failed : BatchOutcome
    }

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
    // When the service last answered that it has no batch endpoint.
    @Volatile private var batchUnavailableSince = 0L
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

    /**
     * Fetches translations for many incoming messages in as few requests as possible, so they arrive together and the
     * views find them ready. Texts already translated, on the way, recently failed or clearly in the reader's language
     * are skipped; a [translate] call for a text being prefetched waits for the batch instead of asking again.
     * List the most important texts first. Returns at once; the work happens in the background.
     */
    fun prefetch(texts: List<String>) {
        if (texts.isEmpty()) return
        // Fails quietly where Freeway isn't set up, such as in tests.
        val language = runCatching { FreewayLanguages.target }.getOrNull() ?: return
        Freeway.scope.launch {
            runCatching { prefetchNow(texts, language) }
        }
    }

    private suspend fun prefetchNow(texts: List<String>, language: String) {
        val now = System.currentTimeMillis()
        if (now - batchUnavailableSince < BATCH_UNAVAILABLE_RECHECK_MS) return
        Freeway.accessToken() ?: return
        // Claimed first, before the slower language check, so the views' own requests find them already on their way.
        val claimed = mutableListOf<Pair<Key, CompletableDeferred<FreewayTranslation?>>>()
        lock.withLock {
            if (now - lastFailure < RETRY_DELAY_AFTER_FAILURE_MS) return
            for (text in texts.distinct()) {
                if (!isTranslatable(text)) continue
                val key = Key(text, language)
                if (inFlight.containsKey(key)) continue
                val skip = synchronized(cache) {
                    cache.containsKey(key) || failedAt[key]?.let { now - it < RETRY_FAILED_AFTER_MS } == true
                }
                if (skip) continue
                val deferred = CompletableDeferred<FreewayTranslation?>()
                inFlight[key] = deferred
                claimed += key to deferred
            }
        }
        if (claimed.isEmpty()) return

        // Same rule as the views: text clearly in the reader's language is never sent (and the views never wait on it).
        val (native, foreignOrUnsure) = runCatching {
            claimed.partition { (key, _) -> isForeign(key) == false }
        }.getOrElse { claimed to emptyList() }
        if (native.isNotEmpty()) {
            lock.withLock { native.forEach { (key, _) -> inFlight.remove(key) } }
            native.forEach { (_, deferred) -> deferred.complete(null) }
        }
        foreignOrUnsure.chunked(MAXIMUM_BATCH_SIZE).forEach { chunk ->
            Freeway.scope.launch { runCatching { runBatch(chunk) } }
        }
    }

    /** Fetches one batch and stores its results exactly like [translate] does, all at once so the views update together. */
    private suspend fun runBatch(chunk: List<Pair<Key, CompletableDeferred<FreewayTranslation?>>>) {
        var outcome: BatchOutcome = BatchOutcome.Failed
        var results: List<FreewayTranslation?> = List(chunk.size) { null }
        try {
            outcome = requestBatch(chunk.map { it.first })
            results = when (val finished = outcome) {
                is BatchOutcome.Results -> chunk.indices.map { finished.translations.getOrNull(it) }
                BatchOutcome.Unavailable -> coroutineScope { chunk.map { (key, _) -> async { request(key) } }.awaitAll() }
                BatchOutcome.Failed -> results
            }
        } finally {
            // Always released, so no view is left waiting on a batch that went wrong.
            val now = System.currentTimeMillis()
            withContext(NonCancellable) {
                lock.withLock {
                    synchronized(cache) {
                        chunk.forEachIndexed { index, (key, _) ->
                            inFlight.remove(key)
                            val translation = results[index]
                            if (translation != null) {
                                cache[key] = translation
                                failedAt.remove(key)
                            } else {
                                failedAt[key] = now
                            }
                        }
                        if (outcome == BatchOutcome.Failed) lastFailure = now
                    }
                }
            }
            chunk.forEachIndexed { index, (_, deferred) -> deferred.complete(results[index]) }
            _version.value++
            if (results.any { it != null }) scheduleSave()
        }
    }

    private suspend fun requestBatch(keys: List<Key>): BatchOutcome {
        val body = Freeway.json.encodeToString(
            BatchRequestBody.serializer(),
            BatchRequestBody(keys.map { RequestBody(it.text, it.language) }),
        )
        // A batch takes longer than one message, but the reader still shouldn't wait on it forever.
        val reply = Freeway.send("${Freeway.TRANSLATE_BASE_URL}/translate/batch", "POST", body, timeoutSeconds = BATCH_TIMEOUT_SECONDS)
            ?: return BatchOutcome.Failed
        if (reply.status == 404) {
            batchUnavailableSince = System.currentTimeMillis()
            return BatchOutcome.Unavailable
        }
        if (reply.status != 200) return BatchOutcome.Failed
        val decoded = runCatching { Freeway.json.decodeFromString(BatchResponseBody.serializer(), reply.body) }.getOrNull()
            ?: return BatchOutcome.Failed
        return BatchOutcome.Results(decoded.results.map { result -> result?.let { FreewayTranslation(it.translation, it.sameLanguage ?: false) } })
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
