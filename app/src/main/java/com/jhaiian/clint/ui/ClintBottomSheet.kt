package com.jhaiian.clint.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.LocalInsideGlass
import com.jhaiian.clint.ui.glass.ProvideWindowGlass
import com.jhaiian.clint.ui.glass.glassPanel
import com.jhaiian.clint.ui.glass.glassStyleFor
import com.jhaiian.clint.ui.theme.LocalClintColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClintBottomSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalClintColors.current
    val glass = glassStyleFor(GlassSurface.DIALOGS)
    val shape = BottomSheetDefaults.ExpandedShape
    ProvideWindowGlass {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = shape,
            containerColor = if (glass == null) colors.popupBackground else Color.Transparent,
            dragHandle = if (glass == null) ({ BottomSheetDefaults.DragHandle(color = colors.divider) }) else null,
            contentWindowInsets = if (glass == null) contentWindowInsets else ({ WindowInsets(0) })
        ) {
            ClintDialogStatusBarEffect()
            if (glass == null) {
                content()
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glassPanel(glass, shape, colors.popupBackground)
                        .windowInsetsPadding(contentWindowInsets())
                ) {
                    BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally), color = colors.divider)
                    CompositionLocalProvider(LocalInsideGlass provides true) { content() }
                }
            }
        }
    }
}
