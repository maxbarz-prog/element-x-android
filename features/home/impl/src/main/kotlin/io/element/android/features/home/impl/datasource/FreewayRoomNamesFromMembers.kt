/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.home.impl.model.RoomListRoomSummary
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.FreewayRoomNameFromMembers
import io.element.android.libraries.matrix.api.room.roomMembers
import io.element.android.libraries.matrix.api.roomlist.RoomSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Names for the chat list's chats that the chat engine could only call "2 people", from their members,
 * which are loaded in the background once per chat. See [FreewayRoomNameFromMembers].
 */
@Inject
@SingleIn(SessionScope::class)
class FreewayRoomNamesFromMembers(
    private val matrixClient: MatrixClient,
    private val coroutineDispatchers: CoroutineDispatchers,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) {
    /** A chat's name and, when it's named after one person, that person's avatar. */
    data class Name(val name: String, val avatarUrl: String?)

    private val _names = MutableStateFlow<Map<RoomId, Name>>(emptyMap())

    /** The names worked out so far. */
    val names: StateFlow<Map<RoomId, Name>> = _names.asStateFlow()

    private val roomIdsWithLoadedMembers = mutableSetOf<RoomId>()

    /** Loads, in the background and once per chat, the members of the chats in [range] that have the fallback name. */
    fun loadIfNeeded(summaries: List<RoomSummary>, range: IntRange) {
        val roomIds = synchronized(roomIdsWithLoadedMembers) {
            FreewayRoomNameFromMembers.roomsNeedingMembers(summaries.map { it.info }, range, roomIdsWithLoadedMembers)
                .also { roomIdsWithLoadedMembers.addAll(it) }
        }
        if (roomIds.isEmpty()) return
        Timber.i("Loading the members of ${roomIds.size} chats without a name")
        sessionCoroutineScope.launch(coroutineDispatchers.io) {
            // One at a time, to go easy on the server.
            for (roomId in roomIds) {
                val name = matrixClient.getRoom(roomId)?.use { room ->
                    room.updateMembers()
                    val members = room.membersStateFlow.value.roomMembers().orEmpty()
                    val others = FreewayRoomNameFromMembers.otherActiveMembers(members, matrixClient.sessionId)
                    FreewayRoomNameFromMembers.name(members, matrixClient.sessionId)?.let { name ->
                        Name(name, others.singleOrNull()?.avatarUrl)
                    }
                } ?: continue
                _names.update { it + (roomId to name) }
            }
        }
    }

    /** [summary] named after its members, while it still has the fallback name. */
    fun apply(summary: RoomListRoomSummary, names: Map<RoomId, Name>): RoomListRoomSummary {
        val name = names[summary.roomId] ?: return summary
        if (!FreewayRoomNameFromMembers.isFallbackName(summary.name) || summary.heroes.isNotEmpty()) return summary
        return summary.copy(
            name = name.name,
            avatarData = summary.avatarData.copy(name = name.name, url = summary.avatarData.url ?: name.avatarUrl),
        )
    }
}
