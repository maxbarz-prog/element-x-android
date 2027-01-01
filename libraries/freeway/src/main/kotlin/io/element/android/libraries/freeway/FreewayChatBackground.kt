/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.freeway

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The pattern drawn behind the messages of a chat. The doodles that ship with the app are used
 * until the Freeway website publishes another background, which is then downloaded and kept.
 *
 * [Freeway.init] starts it. Nothing here ever fails loudly: any problem keeps the background in use.
 */
object FreewayChatBackground {
    /** How a downloaded background looks in one theme. */
    class Style(
        val tile: Bitmap,
        /** Opaque ARGB colour under the tile. */
        val baseColor: Int,
        val opacity: Float,
        /** The width and height, in dp, that one tile covers. */
        val tilePoints: Int,
    )

    @Serializable
    private class Scheme(val tile: String, val base: String, val opacity: Double)

    @Serializable
    private class Config(
        val version: Int,
        @SerialName("tile_points") val tilePoints: Double,
        val light: Scheme,
        val dark: Scheme,
    )

    private const val CONFIG_URL = "https://freewaychat.com/app/chat-background.json"
    private val allowedHosts = setOf("freewaychat.com", "chat.freewaychat.com")
    private const val MAX_TILE_BYTES = 3L * 1024 * 1024
    private const val MAX_TILE_PIXELS = 4096
    private const val CHECK_INTERVAL_MILLIS = 24L * 60 * 60 * 1000
    private const val KEY_CONFIG = "chat_background_config"
    private const val KEY_CHECKED_AT = "chat_background_checked_at"
    private val colorPattern = Regex("#[0-9a-fA-F]{6}")

    private var config: Config? = null
    private var lightStyle: Style? = null
    private var darkStyle: Style? = null

    private val directory get() = File(Freeway.cacheDir, "freeway_chat_background")

    private fun tileFile(dark: Boolean) = File(directory, if (dark) "dark.png" else "light.png")

    /** Reads the stored background, so the first chat opened shows it, then asks the website whether it has changed. */
    internal fun start() {
        synchronized(this) {
            config = Freeway.preferences.getString(KEY_CONFIG, null)?.let(::parse)
        }
        Freeway.scope.launch { runCatching { refresh() } }
    }

    /** The downloaded background for the theme, or `null` when the doodles that ship with the app are to be drawn. */
    @Synchronized
    fun style(dark: Boolean): Style? {
        (if (dark) darkStyle else lightStyle)?.let { return it }
        val config = config ?: return null
        val scheme = if (dark) config.dark else config.light
        val baseColor = parseColor(scheme.base) ?: return null
        val tile = runCatching { BitmapFactory.decodeFile(tileFile(dark).path) }.getOrNull() ?: return null
        val style = Style(
            tile = tile,
            baseColor = baseColor,
            opacity = scheme.opacity.coerceIn(0.0, 1.0).toFloat(),
            tilePoints = config.tilePoints.coerceIn(100.0, 800.0).toInt(),
        )
        if (dark) darkStyle = style else lightStyle = style
        return style
    }

    private fun refresh() {
        val preferences = Freeway.preferences
        val now = System.currentTimeMillis()
        val checkedAt = preferences.getLong(KEY_CHECKED_AT, 0)
        if (checkedAt in 1..now && now - checkedAt < CHECK_INTERVAL_MILLIS) return

        val body = download(CONFIG_URL.toHttpUrlOrNull() ?: return, timeoutSeconds = 10, maxBytes = 64 * 1024)?.decodeToString() ?: return
        preferences.edit().putLong(KEY_CHECKED_AT, now).apply()

        val json = runCatching { Freeway.json.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return
        if ((json["default"] as? JsonPrimitive)?.booleanOrNull == true || (json["version"] as? JsonPrimitive)?.intOrNull == 0) {
            useBundledBackground()
            return
        }

        val newConfig = parse(body) ?: return
        val current = synchronized(this) { config }
        if (newConfig.version == current?.version && tileFile(dark = false).exists() && tileFile(dark = true).exists()) return

        val light = downloadTile(newConfig.light)
        val dark = downloadTile(newConfig.dark)
        if (light == null || dark == null) {
            // The new background couldn't be fetched, try again the next time the app starts.
            preferences.edit().remove(KEY_CHECKED_AT).apply()
            return
        }
        synchronized(this) {
            // The configuration is only stored once both tiles are: it is never read alongside the wrong tiles.
            preferences.edit().remove(KEY_CONFIG).apply()
            config = null
            lightStyle = null
            darkStyle = null
            val stored = runCatching {
                directory.mkdirs()
                tileFile(dark = false).writeBytes(light)
                tileFile(dark = true).writeBytes(dark)
            }.isSuccess
            if (stored) {
                preferences.edit().putString(KEY_CONFIG, body).apply()
                config = newConfig
            } else {
                preferences.edit().remove(KEY_CHECKED_AT).apply()
            }
        }
    }

    @Synchronized
    private fun useBundledBackground() {
        Freeway.preferences.edit().remove(KEY_CONFIG).apply()
        directory.deleteRecursively()
        config = null
        lightStyle = null
        darkStyle = null
    }

    private fun parse(text: String): Config? {
        val config = runCatching { Freeway.json.decodeFromString(Config.serializer(), text) }.getOrNull() ?: return null
        return config.takeIf { parseColor(it.light.base) != null && parseColor(it.dark.base) != null }
    }

    /** Parses `#RRGGBB` into an opaque colour. */
    private fun parseColor(text: String): Int? {
        if (!colorPattern.matches(text)) return null
        return (0xFF000000L or text.substring(1).toLong(16)).toInt()
    }

    /** Downloads a tile and checks that it is an image of a sensible size. */
    private fun downloadTile(scheme: Scheme): ByteArray? {
        val bytes = download(scheme.tile.toHttpUrlOrNull() ?: return null, timeoutSeconds = 30, maxBytes = MAX_TILE_BYTES) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        return bytes.takeIf { bounds.outWidth in 1..MAX_TILE_PIXELS && bounds.outHeight in 1..MAX_TILE_PIXELS }
    }

    private fun isAllowed(url: HttpUrl) = url.isHttps && url.host in allowedHosts

    /** Fetches a file, only over HTTPS from Freeway's own hosts and only up to [maxBytes]. */
    private fun download(url: HttpUrl, timeoutSeconds: Long, maxBytes: Long): ByteArray? {
        if (!isAllowed(url)) return null
        val client = Freeway.http.newBuilder().callTimeout(timeoutSeconds, TimeUnit.SECONDS).build()
        return runCatching {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                // The address is checked again in case of a redirect.
                if (response.code != 200 || !isAllowed(response.request.url)) return@use null
                val source = response.body.source()
                if (source.request(maxBytes + 1)) null else source.readByteArray()
            }
        }.getOrNull()
    }
}
