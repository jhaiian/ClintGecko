package com.jhaiian.clint.browser.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.bookmarks.BookmarksFormatRow
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogCancelFooter

class SavePageRequest(val onPdf: () -> Unit, val onWebPage: () -> Unit)

@Composable
fun SavePageDialog(request: SavePageRequest, onDismiss: () -> Unit) {
    ClintDialog(
        title = stringResource(R.string.menu_download_page),
        onDismiss = onDismiss,
        footer = { ClintDialogCancelFooter(onDismiss) }
    ) {
        Column(Modifier.fillMaxWidth()) {
            BookmarksFormatRow(
                icon = Icons.Filled.PictureAsPdf,
                name = stringResource(R.string.download_page_pdf),
                description = stringResource(R.string.download_page_pdf_desc),
                onClick = { onDismiss(); request.onPdf() }
            )
            BookmarksFormatRow(
                icon = Icons.Filled.Language,
                name = stringResource(R.string.download_page_web),
                description = stringResource(R.string.download_page_web_desc),
                onClick = { onDismiss(); request.onWebPage() }
            )
        }
    }
}
