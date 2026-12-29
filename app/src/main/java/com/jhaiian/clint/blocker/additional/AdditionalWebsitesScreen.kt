package com.jhaiian.clint.blocker.additional

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.text.format.DateFormat
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.glass.glassSelection
import com.jhaiian.clint.ui.listscreen.ClintSearchField
import com.jhaiian.clint.ui.theme.LocalClintColors
import java.util.Date
import androidx.compose.material.icons.Icons
import androidx.compose.ui.platform.LocalContext

@Composable
fun AdditionalWebsitesScreen(
    state: AdditionalWebsitesUiState,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onAddHosts: (List<String>) -> Unit,
    onDeleteSelected: () -> Unit
) {
    val colors = LocalClintColors.current
    val displayed = remember(state.rules, state.searchQuery) { filterRules(state.rules, state.searchQuery) }
    val showDeleteFab = state.isInSelectionMode && state.selectedKeys.isNotEmpty()
    val showAddFab = !state.isInSelectionMode && state.rules.isNotEmpty()
    val invalidHostMessage = stringResource(R.string.additional_websites_invalid_host)

    fun openAddDialog() {
        state.isAddDialogOpen = true
        state.addDialogText = ""
        state.addDialogError = null
    }

    fun handleBack() {
        when {
            state.isSearchMode -> { state.isSearchMode = false; state.searchQuery = "" }
            state.isInSelectionMode -> state.exitSelectionMode()
            else -> onExit()
        }
    }

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                AdditionalWebsitesToolbar(state = state, displayed = displayed, onBack = ::handleBack)
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }
        ) { topInset ->
            Box(Modifier.fillMaxSize()) {
                AdaptiveWidthContainer(maxContentWidth) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp + topInset, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.isSearchMode && !state.isInSelectionMode) {
                            item(key = "master_switch") {
                                AdditionalWebsitesSwitchCard(
                                    enabled = state.isEnabled,
                                    count = state.rules.size,
                                    onToggle = onToggleEnabled
                                )
                            }
                        }
                        if (displayed.isEmpty()) {
                            item(key = "empty") {
                                AdditionalWebsitesEmptyState(
                                    isFiltered = state.searchQuery.isNotBlank(),
                                    onAdd = ::openAddDialog,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                        items(displayed, key = { it.id }) { rule ->
                            AdditionalWebsiteRuleRow(
                                rule = rule,
                                masterEnabled = state.isEnabled,
                                isSelected = rule.id in state.selectedKeys,
                                isInSelectionMode = state.isInSelectionMode,
                                onClick = {
                                    if (state.isInSelectionMode) state.toggleSelection(rule.id)
                                },
                                onLongClick = {
                                    state.enterSelectionWith(rule.id)
                                },
                                onDeleteClick = {
                                    state.exitSelectionMode()
                                    state.enterSelectionWith(rule.id)
                                    onDeleteSelected()
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                if (showDeleteFab) {
                    FloatingActionButton(
                        onClick = onDeleteSelected,
                        containerColor = colors.buttonBackground, contentColor = colors.buttonIconTint,
                        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 24.dp, end = 20.dp)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                    }
                }
                if (showAddFab) {
                    FloatingActionButton(
                        onClick = ::openAddDialog,
                        containerColor = colors.buttonBackground, contentColor = colors.buttonIconTint,
                        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 24.dp, end = 20.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.additional_websites_add_fab_desc))
                    }
                }
            }
        }
    }

    if (state.isAddDialogOpen) {
        AdditionalWebsiteAddDialog(
            state = state,
            invalidHostMessage = invalidHostMessage,
            onConfirm = onAddHosts
        )
    }
}

@Composable
private fun AdditionalWebsitesToolbar(
    state: AdditionalWebsitesUiState,
    displayed: List<AdditionalWebsiteRule>,
    onBack: () -> Unit
) {
    val colors = LocalClintColors.current
    val showToolbarIcons = !state.isInSelectionMode && !state.isSearchMode

    GlassTopBar(colors.surface, elevation = 4.dp) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    if (state.isInSelectionMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(if (state.isInSelectionMode) R.string.history_cancel_selection_desc else R.string.back),
                    tint = colors.onSurface
                )
            }

            if (state.isSearchMode) {
                ClintSearchField(
                    query = state.searchQuery,
                    onQueryChange = { state.searchQuery = it },
                    hint = stringResource(R.string.additional_websites_search_hint),
                    onClose = { state.isSearchMode = false; state.searchQuery = "" }
                )
            } else {
                Text(
                    text = if (state.isInSelectionMode) stringResource(R.string.history_selected_count, state.selectedKeys.size) else stringResource(R.string.additional_websites_title),
                    color = colors.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
            }

            if (showToolbarIcons) {
                IconButton(onClick = { state.isSearchMode = true }) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.history_search), tint = colors.iconTint)
                }
            }
            if (state.isInSelectionMode) {
                IconButton(onClick = { state.selectAll(displayed.map { it.id }) }) {
                    Icon(Icons.Filled.Checklist, contentDescription = stringResource(R.string.history_more_options), tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun AdditionalWebsitesSwitchCard(enabled: Boolean, count: Int, onToggle: (Boolean) -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(20.dp), if (enabled) lerp(colors.cardBackground, colors.primary, 0.16f) else colors.cardBackground)
            .toggleable(value = enabled, role = Role.Switch, onValueChange = onToggle)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled) colors.primary.copy(alpha = 0.18f) else colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = if (enabled) colors.primary else colors.iconTint, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(stringResource(R.string.additional_websites_master_switch_title), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.additional_websites_master_switch_summary),
                color = colors.secondaryText, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                stringResource(R.string.additional_websites_summary, count),
                color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp)
            )
        }
        ClintSwitch(checked = enabled)
    }
}

@Composable
private fun AdditionalWebsitesEmptyState(isFiltered: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(colors.cardBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isFiltered) Icons.Filled.SearchOff else Icons.Filled.Language,
                contentDescription = null,
                tint = colors.iconTint,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            stringResource(if (isFiltered) R.string.additional_websites_empty_filtered else R.string.additional_websites_empty),
            color = colors.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp)
        )
        if (!isFiltered) {
            Text(
                stringResource(R.string.additional_websites_empty_message),
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(
                Modifier
                    .padding(top = 20.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(R.string.additional_websites_add_fab_desc),
                    color = colors.onPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun AdditionalWebsiteRuleRow(
    rule: AdditionalWebsiteRule,
    masterEnabled: Boolean,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    val cardColor = if (isSelected) lerp(colors.cardBackground, colors.primary, 0.22f) else colors.cardBackground
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (masterEnabled) 1f else 0.6f)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(20.dp), cardColor)
            .glassSelection(GlassSurface.SETTINGS_CARDS, isSelected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Language, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(rule.host, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                DateFormat.getMediumDateFormat(LocalContext.current).format(Date(rule.createdAt)),
                color = colors.secondaryText,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (isInSelectionMode) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (isSelected) {
                    Icon(
                        Icons.Filled.CheckCircle, contentDescription = null,
                        tint = colors.primary, modifier = Modifier.size(24.dp)
                    )
                }
            }
        } else {
            IconButton(onClick = onDeleteClick) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = colors.iconTint)
            }
        }
    }
}

@Composable
private fun AdditionalWebsiteAddDialog(
    state: AdditionalWebsitesUiState,
    invalidHostMessage: String,
    onConfirm: (List<String>) -> Unit
) {
    val colors = LocalClintColors.current
    val validHost = remember { Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$") }

    fun submit() {
        val lines = state.addDialogText.split("\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (lines.isEmpty() || lines.any { !validHost.matches(it) }) {
            state.addDialogError = invalidHostMessage
        } else {
            state.isAddDialogOpen = false
            onConfirm(lines.distinct())
        }
    }

    ClintDialog(
        title = stringResource(R.string.additional_websites_add_dialog_title),
        onDismiss = { state.isAddDialogOpen = false },
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel)) { state.isAddDialogOpen = false }
                ClintDialogButton(stringResource(R.string.additional_websites_add_action), enabled = state.addDialogText.isNotBlank()) { submit() }
            }
        }
    ) {
        Text(
            stringResource(R.string.additional_websites_add_dialog_description),
            color = colors.secondaryText,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp)
        )
        ClintOutlinedTextField(
            value = state.addDialogText,
            onValueChange = { state.addDialogText = it; state.addDialogError = null },
            label = { Text(stringResource(R.string.additional_websites_add_hint)) },
            singleLine = false,
            isError = state.addDialogError != null,
            supportingText = state.addDialogError?.let { error -> { Text(error, color = colors.colorError) } },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
