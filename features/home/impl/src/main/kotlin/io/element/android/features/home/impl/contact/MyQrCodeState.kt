/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import io.element.android.libraries.freeway.FreewayUsernames

data class MyQrCodeState(
    /** The signed-in user's Freeway username, or `null` while it is being fetched. */
    val username: String?,
) {
    /** The link encoded in the QR code, which opens a chat with the user. */
    val contactLink: String? = username?.let(FreewayUsernames::contactLink)
}
