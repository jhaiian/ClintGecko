package com.jhaiian.clint.settings.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.ui.glass.GlassCard
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.rememberMaxContentWidth
import kotlinx.coroutines.delay
import com.jhaiian.clint.ui.theme.ClintColors
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.toSize

@Composable
fun SettingsScreenScaffold(
    overlay: @Composable () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberSettingsScrollState()
    val topInset = LocalSettingsTopInset.current
    GlassPage {
        val maxContentWidth = rememberMaxContentWidth(LocalContext.current)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            CompositionLocalProvider(LocalSettingsDividerInset provides SettingsRowDividerInset) {
                if (header == null) {
                    Column(
                        Modifier
                            .then(if (maxContentWidth != null) Modifier.widthIn(max = maxContentWidth) else Modifier.fillMaxWidth())
                            .verticalScroll(scrollState)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = topInset + 8.dp, bottom = 24.dp),
                        content = content
                    )
                } else {
                    Column(
                        Modifier
                            .then(if (maxContentWidth != null) Modifier.widthIn(max = maxContentWidth) else Modifier.fillMaxWidth())
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = topInset + 8.dp)) { header() }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(scrollState)
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                            content = content
                        )
                    }
                }
            }
        }
        Box(Modifier.padding(top = topInset)) { overlay() }
    }
}

val ClintColors.dialogSectionBackground: Color
    get() = lerp(popupBackground, Color.White, 0.08f)

val SettingsRowDividerInset = 72.dp

val LocalSettingsDividerInset = compositionLocalOf { 0.dp }

val LocalSettingsTopInset = compositionLocalOf { 0.dp }

@Composable
fun SettingsSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = LocalClintColors.current.primary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
    )
}

@Composable
fun SettingsIconTile(icon: ImageVector, colors: ClintColors, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun SettingsSection(background: Color, modifier: Modifier = Modifier, elevation: Dp = 0.dp, bottomSpacing: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        surface = GlassSurface.SETTINGS_CARDS,
        shape = RoundedCornerShape(24.dp),
        color = background,
        modifier = modifier.fillMaxWidth().padding(bottom = bottomSpacing),
        elevation = elevation,
        content = content
    )
}

@Composable
fun SettingsInfoCard(text: String) {
    val colors = LocalClintColors.current
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(24.dp), lerp(colors.cardBackground, colors.primary, 0.12f))
            .padding(16.dp)
    ) {
        Icon(
            Icons.Filled.Info,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text,
            color = colors.onSurface,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(start = 14.dp)
        )
    }
}

@Composable
fun RowDivider(color: Color) {
    val inset = LocalSettingsDividerInset.current
    if (inset > 0.dp) {
        Box(Modifier.fillMaxWidth().padding(start = inset, end = 16.dp).height(1.dp).background(color.copy(alpha = color.alpha * 0.6f)))
    } else {
        Box(Modifier.fillMaxWidth().height(1.dp).background(color))
    }
}

class SettingsSearchTarget(val title: String) {
    var consumed = false
}

val LocalSettingsSearchTarget = compositionLocalOf<SettingsSearchTarget?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.settingsSearchHighlight(title: String, highlightColor: Color): Modifier {
    val target = LocalSettingsSearchTarget.current
    val requester = remember { BringIntoViewRequester() }
    val flash = remember { Animatable(0f) }
    val topInset = with(LocalDensity.current) { LocalSettingsTopInset.current.toPx() }
    var rowSize by remember { mutableStateOf(Size.Zero) }
    LaunchedEffect(target) {
        if (target != null && !target.consumed && target.title == title) {
            target.consumed = true
            delay(350)
            requester.bringIntoView(Rect(0f, -topInset, rowSize.width, rowSize.height))
            flash.snapTo(1f)
            flash.animateTo(0f, tween(durationMillis = 1600))
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onSizeChanged { rowSize = it.toSize() }
        .drawBehind { drawRect(highlightColor.copy(alpha = 0.22f * flash.value)) }
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    colors: ClintColors,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .settingsSearchHighlight(title, colors.primary)
            .then(if (selected) Modifier.background(colors.primary.copy(alpha = 0.12f)) else Modifier)
            .clickable(onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(icon, colors)
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 12.dp)) {
            Text(title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp)
            if (summary.isNotEmpty()) {
                Text(summary, color = colors.secondaryText, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        trailing()
    }
}
