/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.sessionstorage.api.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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
    private val _messages = MutableStateFlow<Map<RoomId, String>>(emptyMap())

    /** The text of the last message of each chat loaded so far. */
    val messages: StateFlow<Map<RoomId, String>> = _messages.asStateFlow()

    // The notice each chat's message was loaded for, so a newer notice loads it again.
    private val loadedFor = ConcurrentHashMap<RoomId, Long>()

    /** Asks the chat server for the chat's last text message, once per notice. */
    fun load(roomId: RoomId, noticeTimestamp: Long) {
        if (loadedFor.put(roomId, noticeTimestamp) == noticeTimestamp) return
        sessionCoroutineScope.launch {
            fetch(roomId).fold(
                onSuccess = { text -> if (text != null) _messages.update { it + (roomId to text) } },
                // Tried again the next time the chat list changes.
                onFailure = { loadedFor.remove(roomId, noticeTimestamp) },
            )
        }
    }

    private suspend fun fetch(roomId: RoomId): Result<String?> = withContext(coroutineDispatchers.io) {
        runCatching {
            val session = sessionStore.getSession(matrixClient.sessionId.value) ?: throw IOException("No session")
            val filter = URLEncoder.encode("""{"types":["m.room.message"]}""", "UTF-8")
            val room = URLEncoder.encode(roomId.value, "UTF-8")
            val url = URL("${session.homeserverUrl.trimEnd('/')}/_matrix/client/v3/rooms/$room/messages?dir=b&limit=5&filter=$filter")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                lastText(body)
            } finally {
                connection.disconnect()
            }
        }.onFailure {
            Timber.w(it, "Couldn't load the last message of $roomId")
        }
    }

    // Only text is shown; photos and files keep the empty preview.
    private fun lastText(body: String): String? {
        val chunk = Json.parseToJsonElement(body).jsonObject["chunk"]?.jsonArray ?: return null
        return chunk.firstNotNullOfOrNull { event ->
            val content = (event as? JsonObject)?.get("content") as? JsonObject ?: return@firstNotNullOfOrNull null
            val msgType = content["msgtype"]?.jsonPrimitive?.content
            content["body"]?.jsonPrimitive?.content?.takeIf { msgType in TEXT_TYPES && it.isNotBlank() }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        val TEXT_TYPES = setOf("m.text", "m.notice", "m.emote")
    }
}
