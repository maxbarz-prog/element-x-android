/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.freeway.FreewayUsernames

@Inject
class MyQrCodePresenter : Presenter<MyQrCodeState> {
    @Composable
    override fun present(): MyQrCodeState {
        val username by FreewayUsernames.myUsername.collectAsState()
        LaunchedEffect(Unit) {
            if (FreewayUsernames.myUsername.value == null) {
                FreewayUsernames.refresh()
            }
        }
        return MyQrCodeState(username = username)
    }
}
