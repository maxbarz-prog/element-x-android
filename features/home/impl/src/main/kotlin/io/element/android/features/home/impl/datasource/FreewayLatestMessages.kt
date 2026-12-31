/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import androidx.compose.ui.text.AnnotatedString
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.home.impl.components.freewayPreviewPrefixEnd
import io.element.android.features.home.impl.model.LatestEvent
import io.element.android.features.home.impl.model.RoomListRoomSummary
import io.element.android.features.home.impl.model.RoomSummaryDisplayType
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.freeway.FreewayLanguages
import io.element.android.libraries.freeway.FreewayTranslator
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.sessionstorage.api.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * The last real message in a chat, for the chat list when the newest event is only a notice such as
 * "X joined" or "X changed their name" (which happens when a chat is joined after someone has already written in it).
 * Like the iOS app, it is fetched from the chat server's `/messages` and kept per chat.
 */
@Inject
@SingleIn(SessionScope::class)
class FreewayLatestMessages(
    private val matrixClient: MatrixClient,
    private val sessionStore: SessionStore,
    private val coroutineDispatchers: CoroutineDispatchers,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) {
    /** A chat's last text message, and whether the user sent it (their own messages are never translated). */
    data class LastMessage(val text: String, val isOwn: Boolean)

    private val _messages = MutableStateFlow<Map<RoomId, LastMessage>>(emptyMap())

    /** The last message of each chat loaded so far. */
    val messages: StateFlow<Map<RoomId, LastMessage>> = _messages.asStateFlow()

    // The notice each chat's message was loaded for, so a newer notice loads it again.
    private val loadedFor = ConcurrentHashMap<RoomId, Long>()

    // The unread state each chat's recent messages were last fetched for, so they're only fetched again when it changes.
    private val prefetchedUnreadStates = ConcurrentHashMap<RoomId, String>()
    private var prefetchJob: Job? = null

    /** Asks the chat server for the chat's last text message, once per notice. */
    fun load(roomId: RoomId, noticeTimestamp: Long) {
        if (loadedFor.put(roomId, noticeTimestamp) == noticeTimestamp) return
        sessionCoroutineScope.launch {
            fetch(roomId).fold(
                onSuccess = { message -> if (message != null) _messages.update { it + (roomId to message) } },
                // Tried again the next time the chat list changes.
                onFailure = { loadedFor.remove(roomId, noticeTimestamp) },
            )
        }
    }

    /**
     * Fetches translations ahead of time, once the chat list has settled for a second: the previews of the listed chats
     * in one batch, then the last few messages of each unread chat, so neither the list nor a freshly opened chat waits on them.
     */
    fun prefetchTranslations(rooms: List<RoomListRoomSummary>) {
        prefetchJob?.cancel()
        prefetchJob = sessionCoroutineScope.launch {
            delay(PREFETCH_DEBOUNCE_MS)
            // Only an optimisation: anything that goes wrong just leaves the views to fetch their own translations.
            runCatching { prefetchTranslationsNow(rooms) }
        }
    }

    private suspend fun prefetchTranslationsNow(rooms: List<RoomListRoomSummary>) {
        // Freeway isn't set up when the app runs without its services (e.g. in tests): nothing to prefetch for then.
        if (runCatching { FreewayLanguages.target }.isFailure) return
        val listed = rooms.filter { it.displayType == RoomSummaryDisplayType.ROOM && !it.isTombstoned }.take(MAX_PREFETCHED_ROOMS)
        // The user's own messages are shown as written, so only others' previews are translated.
        FreewayTranslator.prefetch(
            listed.mapNotNull { room -> (room.latestEvent as? LatestEvent.Synced)?.takeIf { !it.isOwn }?.content?.let(::previewBody) }
        )

        val unread = listed
            .filter { it.numberOfUnreadMessages > 0 || it.numberOfUnreadNotifications > 0 }
            .map { room -> room to "${room.numberOfUnreadMessages}|${room.latestEvent.content()}" }
            .filter { (room, state) -> prefetchedUnreadStates[room.roomId] != state }
            .take(MAX_PREFETCHED_UNREAD_ROOMS)
        if (unread.isEmpty()) return
        val texts = coroutineScope {
            unread.map { (room, state) ->
                async {
                    val limit = room.numberOfUnreadMessages.coerceIn(1L, MAX_PREFETCHED_UNREAD_MESSAGES.toLong()).toInt()
                    fetchMessages(room.roomId, limit).mapCatching { body ->
                        prefetchedUnreadStates[room.roomId] = state
                        recentIncomingTexts(body)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
        // Capped like the previews, so one busy list never sends more than a batch of extra texts.
        FreewayTranslator.prefetch(texts.take(MAX_PREFETCHED_ROOMS))
    }

    // What the chat list translates: the preview without a group's "Name: " prefix.
    private fun previewBody(preview: CharSequence): String? {
        val prefixEnd = (preview as? AnnotatedString)?.let(::freewayPreviewPrefixEnd) ?: 0
        return preview.toString().substring(prefixEnd).takeIf { it.isNotBlank() }
    }

    private suspend fun fetch(roomId: RoomId): Result<LastMessage?> = fetchMessages(roomId, limit = 5).mapCatching(::lastText)

    private suspend fun fetchMessages(roomId: RoomId, limit: Int): Result<String> = withContext(coroutineDispatchers.io) {
        runCatching {
            val session = sessionStore.getSession(matrixClient.sessionId.value) ?: throw IOException("No session")
            val filter = URLEncoder.encode("""{"types":["m.room.message"]}""", "UTF-8")
            val room = URLEncoder.encode(roomId.value, "UTF-8")
            val url = URL("${session.homeserverUrl.trimEnd('/')}/_matrix/client/v3/rooms/$room/messages?dir=b&limit=$limit&filter=$filter")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }.onFailure {
            Timber.w(it, "Couldn't load the last messages of $roomId")
        }
    }

    // The bodies the timeline translates: text messages and notices from others, newest first. Edits arrive as
    // "* new text" events the timeline never shows as written, so they're left out.
    private fun recentIncomingTexts(body: String): List<String> {
        val chunk = Json.parseToJsonElement(body).jsonObject["chunk"]?.jsonArray ?: return emptyList()
        val ownUserId = matrixClient.sessionId.value
        return chunk.mapNotNull { event ->
            val eventObject = event as? JsonObject ?: return@mapNotNull null
            val content = eventObject["content"] as? JsonObject ?: return@mapNotNull null
            val relation = content["m.relates_to"] as? JsonObject
            val isEdit = (relation?.get("rel_type") as? JsonPrimitive)?.content == "m.replace"
            val isMine = (eventObject["sender"] as? JsonPrimitive)?.content == ownUserId
            val msgType = (content["msgtype"] as? JsonPrimitive)?.content
            (content["body"] as? JsonPrimitive)?.content?.takeIf { !isEdit && !isMine && msgType in TRANSLATED_TYPES && it.isNotBlank() }
        }
    }

    // Only text is shown; photos and files keep the empty preview.
    private fun lastText(body: String): LastMessage? {
        val chunk = Json.parseToJsonElement(body).jsonObject["chunk"]?.jsonArray ?: return null
        val ownUserId = matrixClient.sessionId.value
        return chunk.firstNotNullOfOrNull { event ->
            val eventObject = event as? JsonObject ?: return@firstNotNullOfOrNull null
            val content = eventObject["content"] as? JsonObject ?: return@firstNotNullOfOrNull null
            val msgType = content["msgtype"]?.jsonPrimitive?.content
            val text = content["body"]?.jsonPrimitive?.content?.takeIf { msgType in TEXT_TYPES && it.isNotBlank() }
                ?: return@firstNotNullOfOrNull null
            LastMessage(text = text, isOwn = (eventObject["sender"] as? JsonPrimitive)?.content == ownUserId)
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        const val PREFETCH_DEBOUNCE_MS = 1_000L
        const val MAX_PREFETCHED_ROOMS = 50
        const val MAX_PREFETCHED_UNREAD_ROOMS = 10
        const val MAX_PREFETCHED_UNREAD_MESSAGES = 5
        val TEXT_TYPES = setOf("m.text", "m.notice", "m.emote")
        // Emotes carry the sender's name in their body, so the timeline shows them as written.
        val TRANSLATED_TYPES = setOf("m.text", "m.notice")
    }
}
