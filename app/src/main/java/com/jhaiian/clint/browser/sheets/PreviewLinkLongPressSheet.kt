package com.jhaiian.clint.browser.sheets
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Visibility

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.lucky.luckyIcon
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.material.icons.Icons

data class PreviewLinkLongPressRequest(val url: String, val linkText: String)

@Composable
internal fun PreviewLinkLongPressSheet(request: PreviewLinkLongPressRequest, activity: MainActivity, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val layout = remember { HoldMenuStore.read(PreferenceManager.getDefaultSharedPreferences(context)) }

    fun dismissAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    val hasLinkText = request.linkText.isNotEmpty() && request.linkText != request.url
    val incognito = remember { activity.isIncognitoActive() }
    val actions = layout.arrange(
        HoldAction(HoldMenuItem.LINK_NEW_TAB) { activity.onPreviewLinkOpenInNewTab(request.url) },
        if (incognito) {
            HoldAction(HoldMenuItem.LINK_PRIVATE, R.string.link_open_in_normal_tab, Icons.Filled.Visibility) {
                activity.onPreviewLinkOpenInNormalTab(request.url)
            }
        } else {
            HoldAction(HoldMenuItem.LINK_PRIVATE) { activity.onPreviewLinkOpenIncognito(request.url) }
        },
        HoldAction(HoldMenuItem.LINK_CURRENT_TAB) { activity.onPreviewLinkOpenInCurrentTab(request.url) },
        HoldAction(HoldMenuItem.LINK_COPY_ADDRESS) { activity.onPreviewLinkCopyAddress(request.url) },
        HoldAction(HoldMenuItem.LINK_COPY_TEXT) { activity.onPreviewLinkCopyText(request.url, request.linkText) }
            .takeIf { hasLinkText },
        HoldAction(HoldMenuItem.LINK_SHARE) { activity.onPreviewLinkShare(request.url) }
    )

    HoldMenuContainer(centered = layout.centered, onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Link, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
            Column(Modifier.padding(start = 12.dp)) {
                if (hasLinkText) {
                    Text(request.linkText, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Text(request.url, color = colors.secondaryText, fontSize = 13.sp, maxLines = 2)
            }
        }

        actions.forEach { action ->
            ActionSheetDivider()
            ActionSheetRow(action.icon ?: luckyIcon(), stringResource(action.titleRes)) { dismissAnd(action.onClick) }
        }
    }
}
