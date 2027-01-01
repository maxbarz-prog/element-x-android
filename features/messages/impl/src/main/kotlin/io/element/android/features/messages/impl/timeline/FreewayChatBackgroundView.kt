/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline

import android.graphics.Matrix
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.freeway.FreewayChatBackground
import io.element.android.libraries.freeway.R as FreewayR

private val bundledLightBase = Color(0xFFFBF9F6)
private val bundledDarkBase = Color(0xFF0B0B0B)
private const val BUNDLED_LIGHT_OPACITY = 0.28f
private const val BUNDLED_DARK_OPACITY = 0.5f
private const val BUNDLED_TILE_POINTS = 400

/**
 * The subtle doodle pattern behind the messages of a chat, repeated from the top-left corner:
 * the one the website published if any, else the one that ships with the app.
 */
@Composable
fun FreewayChatBackgroundView(
    modifier: Modifier = Modifier,
) {
    val isLight = ElementTheme.isLightTheme
    val downloaded = remember(isLight) { FreewayChatBackground.style(dark = !isLight) }
    val tile = if (downloaded != null) {
        remember(downloaded) { downloaded.tile.asImageBitmap() }
    } else {
        ImageBitmap.imageResource(if (isLight) FreewayR.drawable.freeway_chat_background_light else FreewayR.drawable.freeway_chat_background_dark)
    }
    val base = downloaded?.let { Color(it.baseColor) } ?: if (isLight) bundledLightBase else bundledDarkBase
    val opacity = downloaded?.opacity ?: if (isLight) BUNDLED_LIGHT_OPACITY else BUNDLED_DARK_OPACITY
    val tilePx = with(LocalDensity.current) { (downloaded?.tilePoints ?: BUNDLED_TILE_POINTS).dp.toPx() }
    val brush = remember(tile, tilePx) {
        // Whatever the resolution of the image, one tile covers the same area of the screen.
        val scale = tilePx / tile.width
        val shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)
        shader.setLocalMatrix(Matrix().apply { setScale(scale, scale) })
        ShaderBrush(shader)
    }
    Spacer(
        modifier = modifier.drawBehind {
            drawRect(base)
            drawRect(brush, alpha = opacity)
        }
    )
}

@PreviewsDayNight
@Composable
internal fun FreewayChatBackgroundViewPreview() = ElementPreview {
    FreewayChatBackgroundView(modifier = Modifier.size(400.dp))
}
