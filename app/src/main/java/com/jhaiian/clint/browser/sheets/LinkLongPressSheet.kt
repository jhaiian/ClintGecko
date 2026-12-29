package com.jhaiian.clint.browser.sheets
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Image

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.ui.FaviconCache
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.material.icons.Icons
import com.jhaiian.clint.lucky.LuckyHandoff
import com.jhaiian.clint.lucky.luckyIcon
import com.jhaiian.clint.ui.theme.ClintColors

data class LinkLongPressRequest(val url: String, val linkText: String, val imageUrl: String = "", val imageAlt: String = "")

@Composable
internal fun LinkLongPressSheet(request: LinkLongPressRequest, activity: MainActivity, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val layout = remember { HoldMenuStore.read(PreferenceManager.getDefaultSharedPreferences(context)) }
    var favicon by remember(request.url) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(request.url) {
        val faviconUrl = FaviconCache.faviconUrlFor(request.url)
        if (faviconUrl.isNotEmpty()) FaviconCache.load(context, faviconUrl, incognito = activity.isIncognitoActive()) { bmp -> favicon = bmp }
    }

    fun dismissAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    val hasLinkText = request.linkText.isNotEmpty() && request.linkText != request.url
    val isVideoLink = remember(request.url) { LuckyHandoff.isVideoLink(request.url) }
    val incognito = remember { activity.isIncognitoActive() }
    val groupsEnabled = remember { activity.isTabGroupsEnabled() }
    val linkActions = layout.arrange(
        HoldAction(HoldMenuItem.LINK_NEW_TAB) { activity.onLinkOpenInNewTab(request.url) },
        HoldAction(HoldMenuItem.LINK_BACKGROUND) { activity.onLinkOpenNewTabBackground(request.url) },
        HoldAction(HoldMenuItem.LINK_GROUP) { activity.onLinkOpenInNewTabInGroup(request.url) }.takeIf { groupsEnabled },
        if (incognito) {
            HoldAction(HoldMenuItem.LINK_PRIVATE, R.string.link_open_in_normal_tab, Icons.Filled.Visibility) {
                activity.onLinkOpenInNormalTab(request.url)
            }
        } else {
            HoldAction(HoldMenuItem.LINK_PRIVATE) { activity.onLinkOpenIncognito(request.url) }
        },
        HoldAction(HoldMenuItem.LINK_PREVIEW) { activity.onLinkPreviewPage(request.url) },
        HoldAction(HoldMenuItem.LINK_COPY_ADDRESS) { activity.onLinkCopyAddress(request.url) },
        HoldAction(HoldMenuItem.LINK_COPY_TEXT) { activity.onLinkCopyText(request.url, request.linkText) }.takeIf { hasLinkText },
        HoldAction(HoldMenuItem.LINK_SHARE) { activity.onLinkShare(request.url) },
        HoldAction(HoldMenuItem.LINK_LUCKY) { activity.onLinkPlayWithLucky(request.url, request.linkText) }.takeIf { isVideoLink }
    )
    val imageActions = if (request.imageUrl.isEmpty()) {
        emptyList()
    } else {
        layout.arrange(
            HoldAction(HoldMenuItem.IMAGE_DOWNLOAD) { activity.onImageDownload(request.imageUrl, request.imageAlt) },
            HoldAction(HoldMenuItem.IMAGE_PREVIEW, icon = Icons.Filled.Image) { activity.onImagePreview(request.imageUrl) },
            HoldAction(HoldMenuItem.IMAGE_NEW_TAB) { activity.onImageOpenInNewTab(request.imageUrl) },
            HoldAction(HoldMenuItem.IMAGE_COPY) { activity.onImageCopy(request.imageUrl) },
            HoldAction(HoldMenuItem.IMAGE_SHARE) { activity.onImageShare(request.imageUrl) }
        )
    }

    HoldMenuContainer(centered = layout.centered, onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LinkFaviconChip(favicon, colors)
            Column(Modifier.padding(start = 14.dp)) {
                if (hasLinkText) {
                    Text(request.linkText, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Text(request.url, color = colors.secondaryText, fontSize = 12.5.sp, maxLines = 2)
            }
        }

        LongPressSheetDivider()

        linkActions.forEach { action ->
            LongPressActionRow(action.icon ?: luckyIcon(), stringResource(action.titleRes)) { dismissAnd(action.onClick) }
        }
        if (imageActions.isNotEmpty()) {
            LongPressSheetDivider()
            imageActions.forEach { action ->
                LongPressActionRow(action.icon ?: luckyIcon(), stringResource(action.titleRes)) { dismissAnd(action.onClick) }
            }
        }
    }
}

@Composable
private fun LinkFaviconChip(favicon: Bitmap?, colors: ClintColors) {
    val chipShape = RoundedCornerShape(11.dp)
    Box(
        Modifier.size(40.dp).clip(chipShape).background(insideGlass(colors.surfaceVariant)).border(1.dp, colors.popupStroke, chipShape),
        contentAlignment = Alignment.Center
    ) {
        if (favicon != null) {
            Image(favicon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(22.dp))
        } else {
            Icon(Icons.Filled.Link, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
        }
    }
}
