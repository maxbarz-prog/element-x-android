/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import android.net.Uri
import kotlinx.serialization.Serializable
import java.util.UUID

/** Deletes the signed-in user's account through the Freeway sign-in service, which needs no password. */
object FreewayAccountDeletion {
    @Serializable
    private data class Body(val erase: Boolean)

    /** `true` once the server has deleted the account. */
    suspend fun deleteAccount(eraseData: Boolean = true): Boolean {
        val json = Freeway.json.encodeToString(Body.serializer(), Body(eraseData))
        val reply = Freeway.send("${Freeway.SIGN_IN_BASE_URL}/account/delete", "POST", json) ?: return false
        return reply.status == 200
    }
}

/**
 * Signs in with Apple or Google through the Freeway sign-in service's web page.
 *
 * The app opens [start] in the browser; the service runs the provider's sign-in and sends the browser back to
 * `com.freewaychat.android:/signin-callback?state=…&login_token=…&display_name=…`, which the app hands to [finish].
 * The login token then signs in to the chat server (a JWT login), so the app holds no Apple or Google keys.
 */
object FreewaySignIn {
    enum class Provider(val path: String) { APPLE("apple"), GOOGLE("google") }

    /** What the sign-in service returned after a successful sign-in. */
    data class Credential(val loginToken: String, val displayName: String?)

    private const val PENDING_STATE_KEY = "freewaySignInState"

    // Kept on disk, since Android may close the app while the browser is open.
    private var pendingState: String?
        get() = Freeway.preferences.getString(PENDING_STATE_KEY, null)
        set(value) {
            Freeway.preferences.edit().putString(PENDING_STATE_KEY, value).apply()
        }

    /** The web page that starts a sign-in. Remembers a fresh state so only the matching reply is accepted. */
    fun start(provider: Provider): Uri {
        val state = UUID.randomUUID().toString()
        pendingState = state
        return Uri.parse("${Freeway.SIGN_IN_BASE_URL}/${provider.path}/start").buildUpon()
            .appendQueryParameter("state", state)
            .appendQueryParameter("redirect_uri", Freeway.SIGN_IN_CALLBACK)
            .build()
    }

    /** Whether a link opening the app is the end of a sign-in. */
    fun isCallback(uri: Uri): Boolean = uri.scheme == Freeway.SIGN_IN_CALLBACK_SCHEME && uri.path?.trimEnd('/') == "/signin-callback"

    /** The credential in a sign-in callback, or `null` when it is missing, failed or doesn't match the request. */
    fun finish(uri: Uri): Credential? {
        val expected = pendingState
        pendingState = null
        val state = uri.getQueryParameter("state")
        val token = uri.getQueryParameter("login_token")
        if (expected == null || state != expected || token.isNullOrEmpty()) return null
        return Credential(token, uri.getQueryParameter("display_name")?.takeIf { it.isNotBlank() })
    }
}

/** How Freeway names chats whose name the chat server made up. */
object FreewayNames {
    private val wasPattern = Regex("""^Empty Room \(was (.+)\)$""")

    /**
     * The chat server calls a chat whose other person left "Empty Room (was X)". Freeway shows X, or
     * "Deleted account" when X is only an ID, which happens when the account was deleted.
     */
    fun roomName(name: String?, deletedAccount: String): String? {
        name ?: return null
        val former = wasPattern.find(name)?.groupValues?.get(1) ?: return name
        return if (former.isBlank() || looksLikeId(former)) deletedAccount else former
    }

    /** User IDs like `@u3f…:freewaychat.com`, or their bare localpart. */
    fun looksLikeId(text: String): Boolean =
        text.contains("@") || text.contains(":") || Regex("^u[a-z2-7]{16}$").matches(text)

    /** The name part of a user ID, e.g. `alice` for `@alice:example.com`. Freeway never shows the full ID. */
    fun localpart(userId: String): String =
        if (userId.startsWith("@") && userId.contains(':')) userId.substring(1, userId.indexOf(':')) else userId
}
