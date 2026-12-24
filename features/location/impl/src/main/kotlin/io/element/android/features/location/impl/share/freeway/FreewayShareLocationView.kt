/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.location.impl.share.freeway

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.location.api.Location
import io.element.android.features.location.impl.R
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.designsystem.atomic.pages.FlowStepPage
import io.element.android.libraries.designsystem.components.BigIcon
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.ui.strings.CommonStrings
import java.text.NumberFormat
import kotlin.math.roundToInt
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun FreewayShareLocationView(
    state: FreewayShareLocationState,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowStepPage(
        modifier = modifier,
        onBackClick = onDone,
        iconStyle = BigIcon.Style.Default(CompoundIcons.LocationPinSolid()),
        title = title(state.status),
        subTitle = subtitle(state),
        buttons = { Buttons(state = state, onDone = onDone) },
    )

    AsyncActionView(
        async = state.sendAction,
        progressDialog = {},
        onSuccess = { onDone() },
        errorMessage = { stringResource(CommonStrings.error_unknown) },
        onErrorDismiss = { state.eventSink(FreewayShareLocationEvent.DismissError) },
    )
}

@Composable
private fun title(status: FreewayShareLocationState.Status): String {
    return when (status) {
        FreewayShareLocationState.Status.Locating -> stringResource(FreewayR.string.freeway_location_finding)
        else -> stringResource(FreewayR.string.freeway_location_share_title)
    }
}

@Composable
private fun subtitle(state: FreewayShareLocationState): String? {
    return when (val status = state.status) {
        FreewayShareLocationState.Status.Locating -> null
        is FreewayShareLocationState.Status.Located -> status.location.accuracy?.let { accuracy ->
            val meters = NumberFormat.getIntegerInstance().format(accuracy.roundToInt())
            stringResource(FreewayR.string.freeway_location_accuracy, "$meters m")
        }
        FreewayShareLocationState.Status.PermissionRationale -> stringResource(R.string.error_missing_location_rationale_android, state.appName)
        FreewayShareLocationState.Status.PermissionDenied -> stringResource(R.string.error_missing_location_auth_android, state.appName)
        FreewayShareLocationState.Status.LocationDisabled -> stringResource(R.string.error_location_service_disabled_android)
        FreewayShareLocationState.Status.Failed -> stringResource(R.string.error_failed_locating_user, state.appName)
    }
}

@Composable
private fun ColumnScope.Buttons(
    state: FreewayShareLocationState,
    onDone: () -> Unit,
) {
    when (state.status) {
        FreewayShareLocationState.Status.Locating -> Button(
            text = stringResource(CommonStrings.action_share),
            onClick = {},
            enabled = false,
            showProgress = true,
            modifier = Modifier.fillMaxWidth(),
        )
        is FreewayShareLocationState.Status.Located -> Button(
            text = stringResource(CommonStrings.action_share),
            onClick = { state.eventSink(FreewayShareLocationEvent.Share) },
            showProgress = state.sendAction.isLoading(),
            modifier = Modifier.fillMaxWidth(),
        )
        FreewayShareLocationState.Status.PermissionRationale -> Button(
            text = stringResource(CommonStrings.action_continue),
            onClick = { state.eventSink(FreewayShareLocationEvent.RequestPermissions) },
            modifier = Modifier.fillMaxWidth(),
        )
        FreewayShareLocationState.Status.PermissionDenied -> Button(
            text = stringResource(CommonStrings.action_open_settings),
            onClick = { state.eventSink(FreewayShareLocationEvent.OpenAppSettings) },
            modifier = Modifier.fillMaxWidth(),
        )
        FreewayShareLocationState.Status.LocationDisabled -> {
            Button(
                text = stringResource(CommonStrings.action_open_settings),
                onClick = { state.eventSink(FreewayShareLocationEvent.OpenLocationSettings) },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = stringResource(CommonStrings.action_try_again),
                onClick = { state.eventSink(FreewayShareLocationEvent.Retry) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        FreewayShareLocationState.Status.Failed -> Button(
            text = stringResource(CommonStrings.action_try_again),
            onClick = { state.eventSink(FreewayShareLocationEvent.Retry) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    TextButton(
        text = stringResource(CommonStrings.action_cancel),
        onClick = onDone,
        modifier = Modifier.fillMaxWidth(),
    )
}

internal class FreewayShareLocationStateProvider : PreviewParameterProvider<FreewayShareLocationState> {
    override val values: Sequence<FreewayShareLocationState>
        get() = sequenceOf(
            FreewayShareLocationState.Status.Locating,
            FreewayShareLocationState.Status.Located(Location(lat = 41.902782, lon = 12.496366, accuracy = 12f)),
            FreewayShareLocationState.Status.PermissionRationale,
            FreewayShareLocationState.Status.PermissionDenied,
            FreewayShareLocationState.Status.LocationDisabled,
            FreewayShareLocationState.Status.Failed,
        ).map { status ->
            FreewayShareLocationState(
                status = status,
                appName = "Freeway",
                sendAction = AsyncAction.Uninitialized,
                eventSink = {},
            )
        }
}

@PreviewsDayNight
@Composable
internal fun FreewayShareLocationViewPreview(
    @PreviewParameter(FreewayShareLocationStateProvider::class) state: FreewayShareLocationState,
) = ElementPreview {
    FreewayShareLocationView(
        state = state,
        onDone = {},
    )
}
