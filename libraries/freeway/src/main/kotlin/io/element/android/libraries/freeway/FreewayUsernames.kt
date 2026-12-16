/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

/**
 * Freeway usernames, like `maria.4821`: the name people see, share and search for.
 * The chat server's own user IDs stay hidden; the sign-in service maps between the two.
 */
object FreewayUsernames {
    enum class Problem { INVALID, RESERVED, TAKEN, UNAVAILABLE }

    /** A person found by username. */
    data class User(val username: String, val userId: String)

    sealed interface ChangeResult {
        data class Changed(val username: String) : ChangeResult
        data class Failed(val problem: Problem) : ChangeResult
    }

    @Serializable
    private data class UsernameBody(val username: String)

    @Serializable
    private data class AvailabilityBody(val available: Boolean, val reason: String? = null)

    @Serializable
    private data class UserBody(val username: String, @SerialName("user_id") val userId: String)

    @Serializable
    private data class SearchBody(val results: List<UserBody>)

    private val _myUsername = MutableStateFlow<String?>(null)

    /** The signed-in user's username, once fetched with [refresh]. */
    val myUsername: StateFlow<String?> = _myUsername.asStateFlow()

    /** The link people share so others can start a chat with them. */
    fun contactLink(username: String) = "https://freewaychat.com/u/$username"

    suspend fun refresh() {
        val reply = send("username", "GET") ?: return
        if (reply.status != 200) return
        decode(UsernameBody.serializer(), reply.body)?.let { _myUsername.value = it.username }
    }

    /** Why a username can't be taken, or `null` when it's free. */
    suspend fun problem(username: String): Problem? {
        val reply = send("username/available?username=${encode(username)}", "GET") ?: return Problem.UNAVAILABLE
        if (reply.status != 200) return Problem.UNAVAILABLE
        val body = decode(AvailabilityBody.serializer(), reply.body) ?: return Problem.UNAVAILABLE
        return if (body.available) null else problemNamed(body.reason) ?: Problem.TAKEN
    }

    suspend fun change(username: String): ChangeResult {
        val json = Freeway.json.encodeToString(UsernameBody.serializer(), UsernameBody(username))
        val reply = send("username", "PUT", json) ?: return ChangeResult.Failed(Problem.UNAVAILABLE)
        if (reply.status == 200) {
            decode(UsernameBody.serializer(), reply.body)?.let {
                _myUsername.value = it.username
                return ChangeResult.Changed(it.username)
            }
        }
        val detail = runCatching { Freeway.json.parseToJsonElement(reply.body).jsonObject["detail"]?.jsonPrimitive?.content }.getOrNull()
        return ChangeResult.Failed(problemNamed(detail) ?: Problem.UNAVAILABLE)
    }

    /** The hidden user ID behind a username, or `null` when nobody has it. */
    suspend fun userId(username: String): String? {
        val name = username.lowercase().trim().trim('@')
        if (name.isEmpty()) return null
        val reply = send("users/${encode(name).replace("+", "%20")}", "GET") ?: return null
        if (reply.status != 200) return null
        return decode(UserBody.serializer(), reply.body)?.userId
    }

    suspend fun search(text: String): List<User> {
        val reply = send("users?search=${encode(text)}", "GET") ?: return emptyList()
        if (reply.status != 200) return emptyList()
        return decode(SearchBody.serializer(), reply.body)?.results?.map { User(it.username, it.userId) }.orEmpty()
    }

    /**
     * Turns a scanned or pasted contact into a user ID. Contacts carry the username in place of the ID, so the
     * localpart is looked up as a username first; an ID that isn't a username is used as it is.
     */
    suspend fun resolveContactUserId(userId: String): String {
        val localpart = userId.removePrefix("@").substringBefore(':')
        return userId(localpart) ?: userId
    }

    /** Reads a username out of a contact link or QR code, e.g. `https://freewaychat.com/u/maria.4821`. */
    fun usernameFromLink(link: String): String? {
        val match = Regex("""^(?:https?://)?(?:www\.)?freewaychat\.com/u/([A-Za-z0-9._]+)/?$""").find(link.trim()) ?: return null
        return match.groupValues[1].lowercase()
    }

    private fun problemNamed(name: String?): Problem? = Problem.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

    private fun <T> decode(serializer: kotlinx.serialization.KSerializer<T>, body: String): T? =
        runCatching { Freeway.json.decodeFromString(serializer, body) }.getOrNull()

    private suspend fun send(path: String, method: String, json: String? = null) =
        Freeway.send("${Freeway.SIGN_IN_BASE_URL}/$path", method, json)
}
