/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.plugin.Plugin
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import io.element.android.annotations.ContributesNode
import io.element.android.libraries.architecture.callback
import io.element.android.libraries.di.SessionScope

/** Shows the user's own contact QR code, which others scan to start a chat with them. */
@ContributesNode(SessionScope::class)
@AssistedInject
class MyQrCodeNode(
    @Assisted buildContext: BuildContext,
    @Assisted plugins: List<Plugin>,
    private val presenter: MyQrCodePresenter,
) : Node(buildContext, plugins = plugins) {
    interface Callback : Plugin {
        fun navigateBack()
    }

    private val callback: Callback = callback()

    @Composable
    override fun View(modifier: Modifier) {
        val state = presenter.present()
        MyQrCodeView(
            state = state,
            onBackClick = callback::navigateBack,
            modifier = modifier,
        )
    }
}
