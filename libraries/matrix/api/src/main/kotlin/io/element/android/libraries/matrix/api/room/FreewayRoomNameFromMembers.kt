/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.api.room

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId

/**
 * Names small chats after their members when the chat engine could only call them "2 people".
 *
 * The engine names a chat without a name after the members the server lists with it (its heroes), or else after
 * the members it has stored. A phone that has just signed in has neither for a chat made on another device, so the
 * chat shows as "2 people" until it's opened. Loading the members fixes the store, but the engine only works the
 * name out again on the chat's next sync update, so Freeway works it out from the loaded members in the meantime.
 */
object FreewayRoomNameFromMembers {
    /** The most people a chat can have for Freeway to load its members just to name it. */
    const val MAX_MEMBER_COUNT = 6

    /** The most members a chat is named after, as in the chat engine. */
    const val MAX_NAMED_MEMBERS = 5

    /** The most chats, from the first visible one, whose members are loaded at a time. */
    const val MAX_ROOMS_TO_LOAD = 20

    private val fallbackNamePattern = Regex("^[0-9]+ people$")

    /** Whether [name] looks like the engine's "N people" name. */
    fun isFallbackName(name: String?): Boolean = name != null && fallbackNamePattern.matches(name)

    /** Whether the chat has the engine's "N people" name, given to a small chat without a name when no member is known. */
    fun hasFallbackName(name: String?, rawName: String?, heroCount: Int, activeMembersCount: Long): Boolean =
        isFallbackName(name) && rawName.isNullOrEmpty() && heroCount == 0 && activeMembersCount in 2..MAX_MEMBER_COUNT

    fun hasFallbackName(roomInfo: RoomInfo): Boolean =
        hasFallbackName(roomInfo.name, roomInfo.rawName, roomInfo.heroes.size, roomInfo.activeMembersCount)

    /**
     * The chats in [range] of [rooms] whose members should be loaded to name them: those with the fallback name
     * that weren't loaded before, at most [MAX_ROOMS_TO_LOAD] of them.
     */
    fun roomsNeedingMembers(rooms: List<RoomInfo>, range: IntRange, alreadyLoaded: Set<RoomId>): List<RoomId> {
        if (rooms.isEmpty()) return emptyList()
        val first = range.first.coerceIn(0, rooms.lastIndex)
        val last = minOf(first + MAX_ROOMS_TO_LOAD - 1, rooms.lastIndex)
        return rooms.subList(first, last + 1)
            .filter { it.id !in alreadyLoaded && hasFallbackName(it) }
            .map { it.id }
    }

    /** Everyone in the chat who joined or is invited, other than the user and service accounts. */
    fun otherActiveMembers(members: List<RoomMember>, ownUserId: UserId): List<RoomMember> =
        members.filter { it.userId != ownUserId && !it.isServiceMember && it.membership.isActive() }

    /** The chat's name from its other members' names, e.g. "Emma Clark", or `null` when there's no one to name it after. */
    fun name(memberNames: List<String>): String? {
        if (memberNames.isEmpty() || memberNames.size > MAX_NAMED_MEMBERS) return null
        return memberNames.sorted().joinToString(", ")
    }

    /** The chat's name from its members; Freeway never shows a full user ID, so a member without a name shows its localpart. */
    fun name(members: List<RoomMember>, ownUserId: UserId): String? =
        name(otherActiveMembers(members, ownUserId).map { it.displayName ?: localpart(it.userId) })

    /** [roomInfo] named after [members] while the engine can only call it "N people". */
    fun withNameFromMembers(roomInfo: RoomInfo, members: List<RoomMember>?, ownUserId: UserId): RoomInfo {
        if (members == null || !hasFallbackName(roomInfo)) return roomInfo
        val name = name(members, ownUserId) ?: return roomInfo
        return roomInfo.copy(name = name)
    }

    private fun localpart(userId: UserId): String = userId.value.removePrefix("@").substringBefore(':')
}
