/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton

/**
 * The composer's microphone button: a microphone to start dictating, then a stop button with a gently pulsing halo while listening.
 */
@Composable
internal fun DictationButtonIcon(
    isListening: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isListening) {
        Icon(
            modifier = modifier.size(24.dp),
            imageVector = CompoundIcons.MicOnSolid(),
            // Note: accessibility is managed in TextComposer.
            contentDescription = null,
            tint = ElementTheme.colors.iconSecondary,
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "dictation")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 1000), repeatMode = RepeatMode.Reverse),
        label = "dictationPulse",
    )
    Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(36.dp)
                .scale(1f + 0.25f * pulse)
                .alpha(0.4f * (1f - pulse))
                .background(color = ElementTheme.colors.bgActionPrimaryRest, shape = CircleShape)
        )
        Box(
            Modifier
                .size(36.dp)
                .background(color = ElementTheme.colors.bgActionPrimaryRest, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(24.dp),
                imageVector = CompoundIcons.StopSolid(),
                // Note: accessibility is managed in TextComposer.
                contentDescription = null,
                tint = ElementTheme.colors.iconOnSolidPrimary,
            )
        }
    }
}

@PreviewsDayNight
@Composable
internal fun DictationButtonIconPreview() = ElementPreview {
    Row {
        IconButton(onClick = {}) {
            DictationButtonIcon(isListening = false)
        }
        IconButton(onClick = {}) {
            DictationButtonIcon(isListening = true)
        }
    }
}
