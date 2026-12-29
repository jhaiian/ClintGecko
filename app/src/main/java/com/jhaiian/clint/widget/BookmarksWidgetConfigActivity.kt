package com.jhaiian.clint.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.bookmarks.BookmarkFolder
import com.jhaiian.clint.bookmarks.BookmarkManager
import com.jhaiian.clint.bookmarks.buildFolderTree
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintRadioButton
import com.jhaiian.clint.ui.SectionLabel
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BookmarksWidgetConfigActivity : ClintActivity() {

    override val translucentWindow: Boolean get() = true

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, resultIntent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val current = BookmarksWidgetConfig.read(this, appWidgetId)
        setContent {
            ClintComposeTheme(glass = false) {
                BookmarksWidgetConfigDialog(current, onSave = ::save, onDismiss = ::finish)
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    private fun save(settings: BookmarksWidgetSettings) {
        BookmarksWidgetConfig.write(this, appWidgetId, settings)
        BookmarksWidgetUpdater.refresh(this)
        setResult(Activity.RESULT_OK, resultIntent())
        finish()
    }
}

@Composable
private fun BookmarksWidgetConfigDialog(
    current: BookmarksWidgetSettings,
    onSave: (BookmarksWidgetSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    var source by remember { mutableStateOf(current.source) }
    var layout by remember { mutableStateOf(current.layout) }
    val folders by produceState<List<BookmarkFolder>>(initialValue = emptyList()) {
        value = withContext(Dispatchers.IO) { BookmarkManager.getAllFoldersFlat(context) }
    }
    val tree = remember(folders) { buildFolderTree(folders) }
    ClintDialog(
        title = stringResource(R.string.bookmarks_widget_config_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = { onSave(BookmarksWidgetSettings(source, layout)) }
            )
        }
    ) {
        SectionLabel(
            text = stringResource(R.string.bookmarks_widget_source),
            primary = colors.primary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        ChoiceRow(stringResource(R.string.bookmarks_widget_all), 0, source == BookmarksWidgetSource.AllBookmarks) {
            source = BookmarksWidgetSource.AllBookmarks
        }
        ChoiceRow(stringResource(R.string.bookmarks_widget_home_favorites), 0, source == BookmarksWidgetSource.HomeFavorites) {
            source = BookmarksWidgetSource.HomeFavorites
        }
        tree.forEach { entry ->
            val folderSource = BookmarksWidgetSource.Folder(entry.folder.id)
            ChoiceRow(entry.folder.name, entry.depth, source == folderSource) { source = folderSource }
        }
        SectionLabel(
            text = stringResource(R.string.bookmarks_widget_layout),
            primary = colors.primary,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp)
        )
        ChoiceRow(stringResource(R.string.bookmarks_widget_layout_list), 0, layout == BookmarksWidgetLayout.LIST) {
            layout = BookmarksWidgetLayout.LIST
        }
        ChoiceRow(stringResource(R.string.bookmarks_widget_layout_grid), 0, layout == BookmarksWidgetLayout.GRID) {
            layout = BookmarksWidgetLayout.GRID
        }
    }
}

@Composable
private fun ChoiceRow(label: String, depth: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = 12.dp + 16.dp * depth, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ClintRadioButton(selected)
        Text(
            label,
            color = colors.onSurface,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
