package com.jhaiian.clint.extensions

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.toolbar.ToolbarPrefs
import com.jhaiian.clint.ui.ClintBottomSheet
import com.jhaiian.clint.ui.ClintDialogStatusBarEffect
import com.jhaiian.clint.ui.ClintSheetWindowInsets
import com.jhaiian.clint.ui.glass.GlassPanel
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.ProvideWindowGlass
import com.jhaiian.clint.ui.listscreen.PopupShape
import com.jhaiian.clint.ui.rememberClintSheetState
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoView

private val ShortWindowHeight = 480.dp
private val PopupGrowthStep = 4.dp
private const val PopupGrowthSteps = 3
private const val PopupGrowthDelayMillis = 400L

@Composable
internal fun ExtensionPopupWindow(popup: ExtensionPopup, browserInsets: WindowInsets) {
    when (popup.style) {
        ExtensionPopupStyle.DIALOG -> PopupCard(
            popup = popup,
            maxSize = DpSize(420.dp, 620.dp),
            heightFraction = 0.78f,
            shape = RoundedCornerShape(24.dp),
            margin = 16.dp
        )
        ExtensionPopupStyle.BOTTOM_SHEET -> PopupSheet(popup)
        ExtensionPopupStyle.FULL_SCREEN -> PopupFullScreen(popup)
        ExtensionPopupStyle.COMPACT -> CompactPopup(popup, browserInsets)
    }
}

@Composable
private fun CompactPopup(popup: ExtensionPopup, browserInsets: WindowInsets) {
    val context = LocalContext.current
    val atBottom = remember {
        PreferenceManager.getDefaultSharedPreferences(context)[ToolbarPrefs.ADDRESS_BAR_POSITION] == "bottom"
    }
    PopupCard(
        popup = popup,
        maxSize = DpSize(360.dp, 480.dp),
        heightFraction = 0.6f,
        shape = PopupShape,
        margin = 8.dp,
        alignment = if (atBottom) Alignment.BottomEnd else Alignment.TopEnd,
        browserInsets = browserInsets,
        border = BorderStroke(1.dp, LocalClintColors.current.popupStroke),
        dimBehind = false
    )
}

@Composable
private fun PopupCard(
    popup: ExtensionPopup,
    maxSize: DpSize,
    heightFraction: Float,
    shape: Shape,
    margin: Dp,
    alignment: Alignment = Alignment.Center,
    browserInsets: WindowInsets = WindowInsets(0, 0, 0, 0),
    border: BorderStroke? = null,
    dimBehind: Boolean = true
) {
    val noRipple = remember { MutableInteractionSource() }
    ProvideWindowGlass {
        PopupDialog {
            if (!dimBehind) {
                val view = LocalView.current
                SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
            }
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = noRipple, indication = null) { ExtensionPopupHost.close() }
                    .windowInsetsPadding(WindowInsets.safeDrawing.union(browserInsets))
                    .padding(margin),
                contentAlignment = alignment
            ) {
                val height = if (maxHeight < ShortWindowHeight) maxHeight else min(maxHeight * heightFraction, maxSize.height)
                GlassPanel(
                    surface = GlassSurface.DIALOGS,
                    shape = shape,
                    color = LocalClintColors.current.popupBackground,
                    border = border,
                    castShadow = !dimBehind,
                    modifier = Modifier
                        .size(min(maxWidth, maxSize.width), height)
                        .clickable(interactionSource = noRipple, indication = null) { }
                ) {
                    Column(Modifier.fillMaxSize()) {
                        PopupContent(popup, useTextureView = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupFullScreen(popup: ExtensionPopup) {
    PopupDialog {
        Surface(color = LocalClintColors.current.popupBackground, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                PopupContent(popup, useTextureView = false)
            }
        }
    }
}

@Composable
private fun PopupDialog(content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = { ExtensionPopupHost.close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ClintDialogStatusBarEffect()
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PopupSheet(popup: ExtensionPopup) {
    val heightFraction = if (LocalConfiguration.current.screenHeightDp.dp < ShortWindowHeight) 0.92f else 0.85f
    ClintBottomSheet(
        onDismiss = { ExtensionPopupHost.close() },
        sheetState = rememberClintSheetState(),
        contentWindowInsets = { ClintSheetWindowInsets }
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(heightFraction)) {
            PopupContent(popup, useTextureView = true)
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun ColumnScope.PopupContent(popup: ExtensionPopup, useTextureView: Boolean) {
    val colors = LocalClintColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            popup.title,
            color = colors.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { ExtensionPopupHost.close() }) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.ext_action_close), tint = colors.iconTint)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
    val background = colors.popupBackground.toArgb()
    var growthGap by remember(popup) { mutableStateOf(PopupGrowthStep * PopupGrowthSteps) }
    LaunchedEffect(popup, popup.loaded) {
        while (popup.loaded && growthGap > 0.dp) {
            delay(PopupGrowthDelayMillis)
            growthGap -= PopupGrowthStep
        }
    }
    AndroidView(
        factory = { ctx ->
            GeckoView(ctx).apply {
                if (useTextureView) setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW)
                setBackgroundColor(background)
                setOnTouchListener { view, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) view.parent?.requestDisallowInterceptTouchEvent(true)
                    false
                }
                setSession(popup.session)
            }
        },
        onRelease = { view -> ignoreErrors { view.releaseSession() } },
        modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = growthGap)
    )
}
