package com.jhaiian.clint.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.TabDragHint(
    dragState: TabDragState,
    gridState: LazyGridState,
    cellPadding: Dp,
    cornerRadius: Dp
) {
    val hover = dragState.hoverTarget ?: return
    val pending = hover is DropTarget.Pending
    val target = if (hover is DropTarget.Pending) hover.target else hover
    val tabId = when (target) {
        is DropTarget.MergeWith -> target.tabId
        is DropTarget.BesideTab -> if (pending) target.tabId else return
        else -> return
    }
    val item = gridState.layoutInfo.visibleItemsInfo.find { it.key == tabItemKey(tabId) } ?: return
    val itemSize = with(LocalDensity.current) { Modifier.size(item.size.width.toDp(), item.size.height.toDp()) }
    Box(
        Modifier
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset {
                IntOffset(
                    (item.offset.x + dragState.contentPadding).roundToInt(),
                    (item.offset.y + dragState.contentPadding).roundToInt()
                )
            }
            .then(itemSize)
            .zIndex(11f)
            .padding(cellPadding)
    ) {
        if (target is DropTarget.BesideTab) {
            InsertionBar(target.after, dragState.columns, dragState.isRtl)
        } else {
            GroupOutline(pending, cornerRadius)
        }
    }
}

@Composable
private fun BoxScope.InsertionBar(after: Boolean, columns: Int, isRtl: Boolean) {
    val shape = RoundedCornerShape(50)
    val color = LocalClintColors.current.primary
    val placement = if (columns > 1) {
        val onRight = after != isRtl
        Modifier
            .align(if (onRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
            .width(4.dp)
            .fillMaxHeight()
    } else {
        Modifier
            .align(if (after) Alignment.BottomCenter else Alignment.TopCenter)
            .fillMaxWidth()
            .height(4.dp)
    }
    Box(placement.background(color, shape))
}

@Composable
private fun BoxScope.GroupOutline(pending: Boolean, cornerRadius: Dp) {
    val colors = LocalClintColors.current
    Box(
        Modifier
            .matchParentSize()
            .drawBehind {
                val dash = if (pending) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())) else null
                drawRoundRect(
                    color = colors.primary,
                    cornerRadius = CornerRadius(cornerRadius.toPx()),
                    style = Stroke(width = 3.dp.toPx(), pathEffect = dash)
                )
            }
    )
    Text(
        text = stringResource(if (pending) R.string.tab_drag_hold_to_group else R.string.tab_drag_release_to_group),
        color = colors.onPrimary,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .align(Alignment.Center)
            .padding(6.dp)
            .background(colors.primary, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}
