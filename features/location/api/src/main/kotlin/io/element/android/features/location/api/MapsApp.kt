/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.location.api

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import timber.log.Timber
import java.util.Locale

/**
 * Freeway has no map service: a shared location is a pin that opens in the phone's own maps app.
 * The coordinates are formatted with a dot as decimal separator, whatever the locale.
 */
fun Location.toCoordinatesString(): String = "%.6f,%.6f".format(Locale.ROOT, lat, lon)

/** The plain Google Maps link for this location, readable in any client. */
fun Location.toMapsLink(): String = "https://maps.google.com/?q=${toCoordinatesString()}"

/**
 * Opens [location] in the phone's maps app with a `geo:` intent, or in the browser on Google Maps
 * when no app handles `geo:` links.
 */
fun Context.openLocationInMapsApp(location: Location) {
    val coordinates = location.toCoordinatesString()
    val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coordinates?q=$coordinates"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(geoIntent)
    } catch (_: ActivityNotFoundException) {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(location.toMapsLink()))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(webIntent)
        } catch (error: ActivityNotFoundException) {
            Timber.w(error, "No app can open a location")
        }
    }
}
