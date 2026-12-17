/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.contact

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.androidutils.system.startSharePlainTextIntent
import io.element.android.libraries.androidutils.system.toast
import io.element.android.libraries.designsystem.atomic.pages.FlowStepPage
import io.element.android.libraries.designsystem.components.BigIcon
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.OutlinedButton
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.qrcode.QrCodeImage
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.freeway.R as FreewayR

@Composable
fun MyQrCodeView(
    state: MyQrCodeState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    FlowStepPage(
        modifier = modifier,
        onBackClick = onBackClick,
        iconStyle = BigIcon.Style.Default(CompoundIcons.QrCode()),
        title = stringResource(FreewayR.string.freeway_contact_qr_show_title),
        subTitle = stringResource(FreewayR.string.freeway_contact_qr_show_message),
        isScrollable = true,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.contactLink == null) {
                    Box(modifier = Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    QrCodeImage(
                        data = state.contactLink,
                        modifier = Modifier
                            .widthIn(max = 240.dp)
                            // The code stays black on white in dark mode too, so every scanner can read it.
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    )
                }
                if (state.displayName != null) {
                    Text(
                        text = state.displayName,
                        style = ElementTheme.typography.fontHeadingSmMedium,
                        color = ElementTheme.colors.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
                if (state.contactLink != null) {
                    SelectionContainer {
                        Text(
                            text = state.contactLink,
                            style = ElementTheme.typography.fontBodySmRegular,
                            color = ElementTheme.colors.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
        buttons = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    text = stringResource(FreewayR.string.freeway_contact_link_copy),
                    leadingIcon = IconSource.Vector(CompoundIcons.Copy()),
                    enabled = state.contactLink != null,
                    onClick = { state.contactLink?.let { context.copyContactLink(it) } },
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    text = stringResource(CommonStrings.action_share),
                    leadingIcon = IconSource.Vector(CompoundIcons.ShareAndroid()),
                    enabled = state.contactLink != null,
                    onClick = {
                        state.contactLink?.let { link ->
                            context.startSharePlainTextIntent(activityResultLauncher = null, chooserTitle = null, text = link)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        },
    )
}

private fun Context.copyContactLink(link: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, link))
    // Android 13 and newer already confirm the copy on screen.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        toast(FreewayR.string.freeway_contact_link_copied)
    }
}

@PreviewsDayNight
@Composable
internal fun MyQrCodeViewPreview(@PreviewParameter(MyQrCodeStatePreviewParam::class) state: MyQrCodeState) = ElementPreview {
    MyQrCodeView(
        state = state,
        onBackClick = {},
    )
}
