/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.login.impl.freeway

import android.net.Uri
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Carries the end of a Freeway Apple/Google web sign-in (see [io.element.android.libraries.freeway.FreewaySignIn])
 * from the activity that receives it to the start screen waiting for it.
 */
@SingleIn(AppScope::class)
@Inject
class FreewaySignInCallbackFlow {
    private val callbacks = MutableStateFlow<Uri?>(null)

    /** The pending callback, or `null` when there is nothing to handle. */
    val flow: StateFlow<Uri?> = callbacks.asStateFlow()

    fun post(uri: Uri) {
        callbacks.value = uri
    }

    /** Clears the pending callback, so it is not handled twice. */
    fun reset() {
        callbacks.value = null
    }
}
