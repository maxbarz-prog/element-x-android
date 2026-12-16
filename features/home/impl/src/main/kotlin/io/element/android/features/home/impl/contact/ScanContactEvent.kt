/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

sealed interface ScanContactEvent {
    /** A QR code was scanned, or a link was pasted. */
    data class OpenContact(val text: String) : ScanContactEvent
    data object RequestCameraPermission : ScanContactEvent
    data object ClearError : ScanContactEvent
}
