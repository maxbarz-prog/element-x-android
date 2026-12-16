/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.element.android.libraries.freeway.FreewayNames
import io.element.android.libraries.freeway.R as FreewayR

/** The name to show for a chat: "Empty Room (was X)" becomes X, or "Deleted account". */
@Composable
internal fun freewayRoomName(name: String?): String? =
    FreewayNames.roomName(name, stringResource(FreewayR.string.freeway_deleted_account))
