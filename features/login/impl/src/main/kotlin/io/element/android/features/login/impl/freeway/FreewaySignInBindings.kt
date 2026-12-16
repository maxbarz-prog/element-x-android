/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.login.impl.freeway

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo

/** Lets `MainActivity` hand the Freeway sign-in callback to the login flow. */
@ContributesTo(AppScope::class)
interface FreewaySignInBindings {
    fun freewaySignInCallbackFlow(): FreewaySignInCallbackFlow
}
