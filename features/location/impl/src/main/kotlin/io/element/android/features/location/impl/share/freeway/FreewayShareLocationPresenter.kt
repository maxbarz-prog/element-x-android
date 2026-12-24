/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.location.impl.share.freeway

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import io.element.android.features.location.api.Location
import io.element.android.features.location.api.toMapsLink
import io.element.android.features.location.impl.common.MapDefaults
import io.element.android.features.location.impl.common.actions.LocationActions
import io.element.android.features.location.impl.common.permissions.PermissionsEvent
import io.element.android.features.location.impl.common.permissions.PermissionsPresenter
import io.element.android.features.messages.api.MessageComposerContext
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.architecture.runUpdatingState
import io.element.android.libraries.core.extensions.flatMap
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.core.meta.BuildMeta
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.libraries.matrix.api.room.CreateTimelineParams
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.location.AssetType
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.libraries.textcomposer.model.MessageComposerMode
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.coroutines.resume

data class FreewayShareLocationState(
    val status: Status,
    val appName: String,
    val sendAction: AsyncAction<Unit>,
    val eventSink: (FreewayShareLocationEvent) -> Unit,
) {
    sealed interface Status {
        data object Locating : Status
        data class Located(val location: Location) : Status
        data object PermissionRationale : Status
        data object PermissionDenied : Status
        data object LocationDisabled : Status
        data object Failed : Status
    }
}

sealed interface FreewayShareLocationEvent {
    data object Share : FreewayShareLocationEvent
    data object RequestPermissions : FreewayShareLocationEvent
    data object OpenAppSettings : FreewayShareLocationEvent
    data object OpenLocationSettings : FreewayShareLocationEvent
    data object Retry : FreewayShareLocationEvent
    data object DismissError : FreewayShareLocationEvent
}

/**
 * Freeway has no map service: finds the user's current location once, while the app is in use, and sends it as a
 * static `m.location` event whose body is a plain maps link, so it reads well in any client.
 */
@AssistedInject
class FreewayShareLocationPresenter(
    permissionsPresenterFactory: PermissionsPresenter.Factory,
    private val room: JoinedRoom,
    @Assisted private val timelineMode: Timeline.Mode,
    private val messageComposerContext: MessageComposerContext,
    private val locationActions: LocationActions,
    private val buildMeta: BuildMeta,
    @ApplicationContext private val context: Context,
) : Presenter<FreewayShareLocationState> {
    @AssistedFactory
    fun interface Factory {
        fun create(timelineMode: Timeline.Mode): FreewayShareLocationPresenter
    }

    private val permissionsPresenter = permissionsPresenterFactory.create(MapDefaults.permissions)

    @Composable
    override fun present(): FreewayShareLocationState {
        val permissionsState = permissionsPresenter.present()
        var status: FreewayShareLocationState.Status by remember { mutableStateOf(FreewayShareLocationState.Status.Locating) }
        var attempt by remember { mutableIntStateOf(0) }
        val sendAction = remember { mutableStateOf<AsyncAction<Unit>>(AsyncAction.Uninitialized) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(permissionsState.permissions, permissionsState.permissionsAlreadyRequested, attempt) {
            status = when {
                permissionsState.isAnyGranted -> {
                    if (locationActions.isLocationEnabled()) {
                        status = FreewayShareLocationState.Status.Locating
                        findCurrentLocation()?.let { FreewayShareLocationState.Status.Located(it) }
                            ?: FreewayShareLocationState.Status.Failed
                    } else {
                        FreewayShareLocationState.Status.LocationDisabled
                    }
                }
                permissionsState.shouldShowRationale -> FreewayShareLocationState.Status.PermissionRationale
                permissionsState.permissionsAlreadyRequested -> FreewayShareLocationState.Status.PermissionDenied
                else -> {
                    permissionsState.eventSink(PermissionsEvent.RequestPermissions)
                    FreewayShareLocationState.Status.Locating
                }
            }
        }

        fun handleEvent(event: FreewayShareLocationEvent) {
            when (event) {
                FreewayShareLocationEvent.Share -> {
                    val location = (status as? FreewayShareLocationState.Status.Located)?.location ?: return
                    if (sendAction.value.isLoading()) return
                    scope.launch {
                        sendAction.runUpdatingState { sendLocation(location) }
                    }
                }
                FreewayShareLocationEvent.RequestPermissions -> permissionsState.eventSink(PermissionsEvent.RequestPermissions)
                FreewayShareLocationEvent.OpenAppSettings -> locationActions.openAppSettings()
                FreewayShareLocationEvent.OpenLocationSettings -> locationActions.openLocationSettings()
                FreewayShareLocationEvent.Retry -> attempt++
                FreewayShareLocationEvent.DismissError -> sendAction.value = AsyncAction.Uninitialized
            }
        }

        return FreewayShareLocationState(
            status = status,
            appName = buildMeta.applicationName,
            sendAction = sendAction.value,
            eventSink = ::handleEvent,
        )
    }

    private suspend fun sendLocation(location: Location): Result<Unit> {
        val inReplyToEventId = (messageComposerContext.composerMode as? MessageComposerMode.Reply)?.eventId
        return withTimeline { timeline ->
            timeline.sendLocation(
                body = "📍 ${location.toMapsLink()}",
                geoUri = location.toGeoUri(),
                description = null,
                zoomLevel = MapDefaults.DEFAULT_ZOOM.toInt(),
                assetType = AssetType.SENDER,
                inReplyToEventId = inReplyToEventId,
            )
        }
    }

    /** Same as in ShareLocationPresenter: a thread gets its own timeline, closed once [block] returns. */
    private suspend fun <T> withTimeline(block: suspend (Timeline) -> Result<T>): Result<T> {
        return when (timelineMode) {
            is Timeline.Mode.Thread -> {
                room.createTimeline(CreateTimelineParams.Threaded(timelineMode.threadRootId))
                    .flatMap { threadedTimeline ->
                        threadedTimeline.use { block(it) }
                    }
            }
            Timeline.Mode.Live,
            is Timeline.Mode.FocusedOnEvent,
            Timeline.Mode.PinnedEvents,
            Timeline.Mode.Media -> block(room.liveTimeline)
        }
    }

    /** Asks the best available provider for one fresh fix, falling back to the last known location. */
    @SuppressLint("MissingPermission")
    private suspend fun findCurrentLocation(): Location? {
        val locationManager = context.getSystemService(LocationManager::class.java) ?: return null
        return try {
            val provider = PROVIDERS_BY_PRIORITY.firstOrNull { provider ->
                LocationManagerCompat.hasProvider(locationManager, provider) && locationManager.isProviderEnabled(provider)
            }
            val current = provider?.let { withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) { currentLocation(locationManager, it) } }
            val location = current ?: PROVIDERS_BY_PRIORITY
                .mapNotNull { runCatchingExceptions { locationManager.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
            location?.let {
                Location(
                    lat = it.latitude,
                    lon = it.longitude,
                    accuracy = if (it.hasAccuracy()) it.accuracy else null,
                )
            }
        } catch (error: SecurityException) {
            Timber.w(error, "No permission to find the location")
            null
        } catch (error: IllegalArgumentException) {
            Timber.w(error, "Couldn't find the location")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(locationManager: LocationManager, provider: String): android.location.Location? =
        suspendCancellableCoroutine { continuation ->
            val cancellationSignal = CancellationSignal()
            continuation.invokeOnCancellation { cancellationSignal.cancel() }
            LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                cancellationSignal,
                ContextCompat.getMainExecutor(context),
            ) { location ->
                if (continuation.isActive) continuation.resume(location)
            }
        }

    private companion object {
        const val LOCATION_TIMEOUT_MILLIS = 20_000L
        val PROVIDERS_BY_PRIORITY = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        )
    }
}
