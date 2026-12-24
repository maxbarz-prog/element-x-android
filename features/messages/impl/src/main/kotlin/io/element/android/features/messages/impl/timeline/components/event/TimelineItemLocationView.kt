/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components.event

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.location.api.LocalMapTilerConfig
import io.element.android.features.location.api.StaticMapView
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemLocationContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemLocationContentPreviewParam
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun TimelineItemLocationView(
    content: TimelineItemLocationContent,
    onStopLiveLocationClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mapTilerConfig = LocalMapTilerConfig.current
    if (mapTilerConfig == null && content.mode is TimelineItemLocationContent.Mode.Static) {
        // Freeway has no map service: show a pin card; tapping the message opens the phone's maps app.
        FreewayLocationCard(content = content, modifier = modifier)
        return
    }
    Box(modifier = modifier.fillMaxWidth()) {
        StaticMapView(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 188.dp),
            mapTilerConfig = mapTilerConfig,
            pinVariant = content.pinVariant,
            location = content.location,
            zoom = 15.0,
            contentDescription = content.description
        )

        if (content.mode is TimelineItemLocationContent.Mode.Live) {
            LiveLocationOverlay(
                mode = content.mode,
                onStopClick = onStopLiveLocationClick,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

@Composable
private fun FreewayLocationCard(
    content: TimelineItemLocationContent,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(color = ElementTheme.colors.bgCanvasDefault, shape = RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CompoundIcons.LocationPinSolid(),
                contentDescription = null,
                tint = ElementTheme.colors.iconPrimary,
            )
        }
        Column {
            Text(
                text = content.description?.takeIf { it.isNotBlank() } ?: stringResource(FreewayR.string.freeway_location_title),
                style = ElementTheme.typography.fontBodyLgRegular,
                color = ElementTheme.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(FreewayR.string.freeway_location_open_in_maps),
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textActionAccent,
            )
        }
    }
}

@Composable
private fun LiveLocationOverlay(
    mode: TimelineItemLocationContent.Mode.Live,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgCanvasDefault.copy(alpha = 0.9f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconShape = RoundedCornerShape(8.dp)
        Box(
            modifier = Modifier
                // Ensure this Box uses same spacings than the Stop IconButton.
                .minimumInteractiveComponentSize()
                .size(32.dp)
                .border(
                    width = 1.dp,
                    color = if (mode.isActive) ElementTheme.colors.iconQuaternaryAlpha else Color.Transparent,
                    shape = iconShape,
                )
                .background(
                    color = if (mode.isActive) {
                        ElementTheme.colors.bgCanvasDefault
                    } else {
                        ElementTheme.colors.bgSubtleSecondary
                    },
                    shape = iconShape
                )
        ) {
            if (mode.isLoading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = ElementTheme.colors.iconSecondary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp)
                )
            } else {
                Icon(
                    imageVector = CompoundIcons.LocationPinSolid(),
                    contentDescription = null,
                    tint = if (mode.isActive) {
                        ElementTheme.colors.iconAccentPrimary
                    } else {
                        ElementTheme.colors.iconDisabled
                    },
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (mode.isActive) {
                    stringResource(CommonStrings.common_live_location)
                } else {
                    stringResource(CommonStrings.common_live_location_ended)
                },
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textPrimary,
            )
            if (mode.isActive) {
                Text(
                    text = mode.endsAt,
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textPrimary,
                )
            }
        }

        if (mode.canStopSharing) {
            IconButton(
                onClick = onStopClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = ElementTheme.colors.bgCriticalPrimary,
                    contentColor = ElementTheme.colors.iconOnSolidPrimary,
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(30.dp)
            ) {
                Icon(
                    imageVector = CompoundIcons.Stop(),
                    contentDescription = null,
                )
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun TimelineItemLocationViewPreview(@PreviewParameter(TimelineItemLocationContentPreviewParam::class) content: TimelineItemLocationContent) =
    ElementPreview {
        TimelineItemLocationView(
            content = content,
            onStopLiveLocationClick = {},
        )
    }
