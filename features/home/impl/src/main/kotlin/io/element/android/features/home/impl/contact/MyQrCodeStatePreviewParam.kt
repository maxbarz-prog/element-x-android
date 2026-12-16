/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import androidx.compose.ui.tooling.preview.PreviewParameterProvider

open class MyQrCodeStatePreviewParam : PreviewParameterProvider<MyQrCodeState> {
    override val values: Sequence<MyQrCodeState>
        get() = sequenceOf(
            MyQrCodeState(username = "maria.4821"),
            MyQrCodeState(username = null),
        )
}
