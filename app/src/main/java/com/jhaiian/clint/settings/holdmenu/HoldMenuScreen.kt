package com.jhaiian.clint.settings.holdmenu

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.sheets.HoldMenuItem
import com.jhaiian.clint.lucky.luckyIcon
import com.jhaiian.clint.settings.menucustomization.MenuCardLabel
import com.jhaiian.clint.settings.menucustomization.MenuCustomizationToolbar
import com.jhaiian.clint.settings.menucustomization.MenuCustomizeDragState
import com.jhaiian.clint.settings.menucustomization.MenuSegmented
import com.jhaiian.clint.settings.menucustomization.menuItemDragKey
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.glass.liftedCard
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
internal fun HoldMenuScreen(
    state: HoldMenuUiState,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onCenteredChanged: (Boolean) -> Unit,
    onOrderChanged: () -> Unit,
    onToggle: (HoldMenuItem) -> Unit,
    onResetClick: () -> Unit
) {
    val colors = LocalClintColors.current
    val listState = rememberLazyListState()
    val dragState = remember { MenuCustomizeDragState(listState) }

    fun onDragMoved() {
        val from = state.items.indexOfFirst { it.name == dragState.draggingId }
        val to = state.items.indexOfFirst { menuItemDragKey(it.name) == dragState.hoverKey }
        if (from == -1 || to == -1 || from == to || state.items[from].isImage != state.items[to].isImage) return
        state.items.add(to, state.items.removeAt(from))
    }

    fun commitDrag() {
        if (dragState.draggingId == null) return
        dragState.end()
        onOrderChanged()
    }

    fun move(item: HoldMenuItem, offset: Int): Boolean {
        val moved = state.move(item, offset)
        if (moved) onOrderChanged()
        return moved
    }

    @Composable
    fun LazyItemScope.ItemRow(item: HoldMenuItem) {
        HoldMenuItemRow(
            item = item,
            shown = item !in state.hidden,
            modifier = Modifier
                .animateItem(
                    fadeInSpec = tween(220),
                    placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f),
                    fadeOutSpec = tween(150)
                )
                .alpha(if (dragState.draggingId == item.name) 0.2f else 1f),
            dragHandleModifier = Modifier.pointerInput(item) {
                detectDragGestures(
                    onDragStart = { dragState.start(item.name) },
                    onDrag = { change, amount -> change.consume(); dragState.drag(amount.y); onDragMoved() },
                    onDragEnd = { commitDrag() },
                    onDragCancel = { commitDrag() }
                )
            },
            onToggle = { onToggle(item) },
            onMove = { offset -> move(item, offset) }
        )
    }

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                MenuCustomizationToolbar(stringResource(R.string.hold_menu_title), onBack = onExit, onResetClick = onResetClick)
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            },
            modifier = Modifier.fillMaxSize().navigationBarsPadding()
        ) { topInset ->
            Box(Modifier.fillMaxSize()) {
                AdaptiveWidthContainer(maxContentWidth) {
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topInset, bottom = 24.dp)
                        ) {
                            item(key = "position") {
                                Column {
                                    MenuCardLabel(stringResource(R.string.hold_menu_position))
                                    MenuSegmented(
                                        options = listOf(
                                            false to stringResource(R.string.hold_menu_position_bottom),
                                            true to stringResource(R.string.hold_menu_position_center)
                                        ),
                                        selected = state.centered,
                                        onSelect = onCenteredChanged
                                    )
                                    Text(
                                        stringResource(R.string.hold_menu_description),
                                        color = colors.secondaryText,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp)
                                    )
                                }
                            }
                            item(key = "links") { MenuCardLabel(stringResource(R.string.hold_menu_links)) }
                            items(state.items.filterNot { it.isImage }, key = { menuItemDragKey(it.name) }) { ItemRow(it) }
                            item(key = "images") { MenuCardLabel(stringResource(R.string.hold_menu_images)) }
                            items(state.items.filter { it.isImage }, key = { menuItemDragKey(it.name) }) { ItemRow(it) }
                        }

                        val dragged = state.items.find { it.name == dragState.draggingId }
                        if (dragged != null) {
                            val rowHeight = with(LocalDensity.current) { dragState.originHeight.toDp() }
                            HoldMenuItemRow(
                                item = dragged,
                                shown = dragged !in state.hidden,
                                modifier = Modifier
                                    .padding(start = 12.dp, end = 12.dp, top = topInset)
                                    .height(rowHeight)
                                    .graphicsLayer {
                                        translationY = dragState.originOffsetY + dragState.dragOffsetY
                                        scaleX = 1.03f
                                        scaleY = 1.03f
                                    }
                                    .zIndex(10f)
                                    .liftedCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(14.dp), elevation = 10.dp),
                                dragHandleModifier = Modifier,
                                onToggle = {},
                                onMove = { false }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldMenuItemRow(
    item: HoldMenuItem,
    shown: Boolean,
    modifier: Modifier,
    dragHandleModifier: Modifier,
    onToggle: () -> Unit,
    onMove: (Int) -> Boolean
) {
    val colors = LocalClintColors.current
    val moveUp = stringResource(R.string.downloads_move_up)
    val moveDown = stringResource(R.string.downloads_move_down)
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(14.dp), colors.cardBackground)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).then(dragHandleModifier), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.DragIndicator,
                contentDescription = stringResource(R.string.menu_customization_drag_handle_desc),
                tint = colors.secondaryText
            )
        }
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .toggleable(value = shown, role = Role.Switch, onValueChange = { onToggle() })
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(moveUp) { onMove(-1) },
                        CustomAccessibilityAction(moveDown) { onMove(1) }
                    )
                }
                .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(item.icon ?: luckyIcon(), contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
            Text(
                stringResource(item.titleRes),
                color = if (shown) colors.onSurface else colors.secondaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp)
            )
            ClintSwitch(checked = shown)
        }
    }
}
