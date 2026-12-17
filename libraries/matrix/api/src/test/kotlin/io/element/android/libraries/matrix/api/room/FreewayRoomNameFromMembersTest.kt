/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.api.room

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.test.room.aRoomInfo
import io.element.android.libraries.matrix.test.room.aRoomMember
import org.junit.Test

class FreewayRoomNameFromMembersTest {
    private val me = UserId("@me:freewaychat.com")
    private val emma = UserId("@emma:freewaychat.com")

    @Test
    fun `the engine's N people name is detected`() {
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("2 people", null, 0, 2)).isTrue()
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("6 people", "", 0, 6)).isTrue()
    }

    @Test
    fun `other names are left alone`() {
        // A real name, even one that looks like the fallback.
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("2 people", "2 people", 0, 2)).isFalse()
        // The engine knows who to name the chat after.
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("2 people", null, 1, 2)).isFalse()
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("Emma Clark", null, 0, 2)).isFalse()
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("Empty Room", null, 0, 1)).isFalse()
        assertThat(FreewayRoomNameFromMembers.hasFallbackName(null, null, 0, 2)).isFalse()
        // Big chats are never loaded just for a name.
        assertThat(FreewayRoomNameFromMembers.hasFallbackName("40 people", null, 0, 40)).isFalse()
    }

    @Test
    fun `only visible chats with the fallback name that weren't loaded yet need their members`() {
        val rooms = (0 until 30).map { index ->
            aRoomInfo(
                id = RoomId("!room$index:freewaychat.com"),
                name = if (index % 2 == 0) "2 people" else "Emma Clark",
                rawName = null,
                activeMembersCount = 2,
                heroes = emptyList(),
            )
        }
        val alreadyLoaded = setOf(RoomId("!room2:freewaychat.com"))

        val needed = FreewayRoomNameFromMembers.roomsNeedingMembers(rooms, 0..9, alreadyLoaded)

        // At most 20 chats from the first visible one: 0, 4, 6, ..., 18 (2 was loaded already, odd ones have a name).
        assertThat(needed).isEqualTo((0..19 step 2).filter { it != 2 }.map { RoomId("!room$it:freewaychat.com") })
        assertThat(FreewayRoomNameFromMembers.roomsNeedingMembers(rooms, 28..29, emptySet()))
            .containsExactly(RoomId("!room28:freewaychat.com"))
        assertThat(FreewayRoomNameFromMembers.roomsNeedingMembers(emptyList(), 0..9, emptySet())).isEmpty()
    }

    @Test
    fun `a chat with heroes doesn't need its members`() {
        val room = aRoomInfo(name = "2 people", rawName = null, activeMembersCount = 2, heroes = listOf(MatrixUser(emma)))
        assertThat(FreewayRoomNameFromMembers.roomsNeedingMembers(listOf(room), 0..0, emptySet())).isEmpty()
    }

    @Test
    fun `the name comes from the other active members, never a full user ID`() {
        val members = listOf(
            aRoomMember(userId = me, displayName = "Me"),
            aRoomMember(userId = emma, displayName = "Emma Clark", membership = RoomMembershipState.INVITE),
            aRoomMember(userId = UserId("@left:freewaychat.com"), displayName = "Left", membership = RoomMembershipState.LEAVE),
            aRoomMember(userId = UserId("@bot:freewaychat.com"), displayName = "Bot", isServiceMember = true),
        )
        assertThat(FreewayRoomNameFromMembers.name(members, me)).isEqualTo("Emma Clark")
        assertThat(FreewayRoomNameFromMembers.name(listOf(aRoomMember(userId = emma)), me)).isEqualTo("emma")
        assertThat(FreewayRoomNameFromMembers.name(listOf(aRoomMember(userId = me)), me)).isNull()
        assertThat(FreewayRoomNameFromMembers.name(listOf("Zoe", "Ann"))).isEqualTo("Ann, Zoe")
        assertThat(FreewayRoomNameFromMembers.name(listOf("A", "B", "C", "D", "E", "F"))).isNull()
    }

    @Test
    fun `room info is only renamed while it has the fallback name`() {
        val members = listOf(aRoomMember(userId = emma, displayName = "Emma Clark"))
        val unnamed = aRoomInfo(name = "2 people", rawName = null, activeMembersCount = 2, heroes = emptyList())
        assertThat(FreewayRoomNameFromMembers.withNameFromMembers(unnamed, members, me).name).isEqualTo("Emma Clark")
        assertThat(FreewayRoomNameFromMembers.withNameFromMembers(unnamed, null, me)).isEqualTo(unnamed)
        val named = aRoomInfo(name = "Family", rawName = "Family", activeMembersCount = 2, heroes = emptyList())
        assertThat(FreewayRoomNameFromMembers.withNameFromMembers(named, members, me)).isEqualTo(named)
    }
}
