/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Freeway's own services next to the chat server: sign-in, usernames, account deletion and translation.
 *
 * The app calls [init] once at start-up with a way to read the signed-in user's access token,
 * which every service checks against the chat server.
 */
object Freeway {
    const val SIGN_IN_BASE_URL = "https://chat.freewaychat.com/signin/v1"
    const val TRANSLATE_BASE_URL = "https://chat.freewaychat.com/translate/v1"

    /** The app's own address for the end of a web sign-in; the sign-in service only sends people back here. */
    const val SIGN_IN_CALLBACK = "com.freewaychat.android:/signin-callback"
    const val SIGN_IN_CALLBACK_SCHEME = "com.freewaychat.android"

    internal val json = Json { ignoreUnknownKeys = true }
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var tokenProvider: suspend () -> String? = { null }
    internal lateinit var preferences: SharedPreferences
        private set
    internal lateinit var cacheDir: File
        private set
    internal var appContext: Context? = null
        private set

    internal val http: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * @param accessToken reads the access token of the account in use.
     * @param accessTokens emits that token whenever it changes: at start-up with a stored session, and after each sign-in.
     */
    fun init(context: Context, accessToken: suspend () -> String?, accessTokens: Flow<String?>) {
        preferences = context.getSharedPreferences("freeway", Context.MODE_PRIVATE)
        cacheDir = context.cacheDir
        appContext = context.applicationContext
        tokenProvider = accessToken
        FreewayTranslator.load()
        FreewayChatBackground.start()
        // As on iPhone, the reading language is sent each time a token is set, so the service knows it before any message arrives.
        scope.launch {
            accessTokens.filterNotNull().distinctUntilChanged().collect { FreewayTranslator.registerReadingLanguage() }
        }
    }

    internal suspend fun accessToken(): String? = tokenProvider()

    /** A finished request: its status code and body, or `null` when the service couldn't be reached. */
    internal class Reply(val status: Int, val body: String)

    /** @param timeoutSeconds overrides the usual 20 s limit, for requests the service needs longer to answer. */
    internal suspend fun send(
        url: String,
        method: String,
        jsonBody: String? = null,
        token: String? = null,
        timeoutSeconds: Long? = null,
    ): Reply? {
        val bearer = token ?: accessToken() ?: return null
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $bearer")
            .method(method, jsonBody?.toRequestBody("application/json".toMediaType()))
            .build()
        return suspendCancellableCoroutine { continuation ->
            val client = timeoutSeconds?.let { http.newBuilder().callTimeout(it, TimeUnit.SECONDS).build() } ?: http
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    val reply = response.use { Reply(it.code, it.body.string()) }
                    if (continuation.isActive) continuation.resume(reply)
                }
            })
        }
    }
}
