/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.freeway

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import io.element.android.libraries.freeway.FreewayNames
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.timeline.MatrixTimelineItem
import io.element.android.libraries.matrix.api.timeline.item.event.FailedToParseStateContent
import io.element.android.libraries.matrix.api.timeline.item.event.MembershipChange
import io.element.android.libraries.matrix.api.timeline.item.event.ProfileChangeContent
import io.element.android.libraries.matrix.api.timeline.item.event.ProfileDetails
import io.element.android.libraries.matrix.api.timeline.item.event.RoomMembershipContent
import io.element.android.libraries.matrix.api.timeline.item.event.StateContent
import io.element.android.libraries.matrix.api.timeline.item.event.UnableToDecryptContent
import io.element.android.libraries.matrix.api.timeline.item.event.getDisplayName

/**
 * The name Freeway shows for a user: their display name, or the name part of their ID. Never the full user ID,
 * not even to tell apart people with the same name.
 */
fun ProfileDetails.freewayName(userId: UserId): String =
    getDisplayName()?.takeIf { it.isNotEmpty() } ?: FreewayNames.localpart(userId.value)

/** The membership changes still shown in group chats; every other room housekeeping event is hidden. */
private val visibleGroupMembershipChanges = setOf(
    MembershipChange.INVITED,
    MembershipChange.LEFT,
    MembershipChange.KICKED,
    MembershipChange.BANNED,
    MembershipChange.KICKED_AND_BANNED,
)

/**
 * Whether Freeway hides this item from the timeline: room housekeeping (state, membership and profile events) in
 * one-to-one chats, all of it but invites, leaves, kicks and bans in groups, and encryption notices everywhere.
 */
fun MatrixTimelineItem.isHiddenByFreeway(isDm: Boolean): Boolean {
    val content = (this as? MatrixTimelineItem.Event)?.event?.content ?: return false
    return when (content) {
        is RoomMembershipContent -> isDm || content.change !in visibleGroupMembershipChanges
        is ProfileChangeContent,
        is StateContent,
        is FailedToParseStateContent,
        is UnableToDecryptContent -> true
        else -> false
    }
}

/**
 * What the reader picked for translated messages while the chat is open, by event ID: whether the
 * "Show original" link was revealed by a tap on the bubble, and whether the original is showing.
 */
@Stable
class FreewayTranslationToggles {
    private val revealed = mutableStateMapOf<String, Boolean>()
    private val showingOriginal = mutableStateMapOf<String, Boolean>()

    fun isRevealed(key: String): Boolean = revealed[key] == true || isShowingOriginal(key)

    fun isShowingOriginal(key: String): Boolean = showingOriginal[key] == true

    fun toggleRevealed(key: String) {
        revealed[key] = revealed[key] != true
    }

    fun toggleOriginal(key: String) {
        showingOriginal[key] = showingOriginal[key] != true
    }
}

val LocalFreewayTranslationToggles = staticCompositionLocalOf { FreewayTranslationToggles() }
