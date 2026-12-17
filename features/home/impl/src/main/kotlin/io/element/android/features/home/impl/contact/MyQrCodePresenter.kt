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
import io.element.android.libraries.freeway.FreewayNames
import io.element.android.libraries.freeway.FreewayUsernames
import io.element.android.libraries.matrix.api.MatrixClient

@Inject
class MyQrCodePresenter(
    private val matrixClient: MatrixClient,
) : Presenter<MyQrCodeState> {
    @Composable
    override fun present(): MyQrCodeState {
        val username by FreewayUsernames.myUsername.collectAsState()
        val profile by matrixClient.userProfile.collectAsState()
        LaunchedEffect(Unit) {
            FreewayUsernames.refresh()
        }
        // Like iOS: the display name, or the username, never the hidden user ID.
        val displayName = profile.displayName?.takeIf { it.isNotBlank() && !FreewayNames.looksLikeId(it) } ?: username?.let { "@$it" }
        return MyQrCodeState(displayName = displayName, username = username)
    }
}
