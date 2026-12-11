package com.jhaiian.clint.shortcuts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutManagerCompat
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ShareToWebAppActivity : ClintActivity() {

    override val translucentWindow: Boolean get() = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = runCatching { intent.getStringExtra(Intent.EXTRA_TEXT) }.getOrNull()?.trim().orEmpty()
        if (intent.action != Intent.ACTION_SEND || text.isEmpty()) {
            finish()
            return
        }
        val subject = runCatching { intent.getStringExtra(Intent.EXTRA_SUBJECT) }.getOrNull()
        val directTarget = intent.getStringExtra(ShortcutManagerCompat.EXTRA_SHORTCUT_ID)?.let { ShortcutStore.get(this, it) }
        if (directTarget != null) {
            share(directTarget, subject, text)
            return
        }
        val shortcuts = ShortcutStore.getAll(this).sortedWith(customShortcutOrder)
        setContent {
            ClintComposeTheme {
                ShareToWebAppDialog(
                    shortcuts = shortcuts,
                    onPick = { share(it, subject, text) },
                    onDismiss = { finish() }
                )
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun share(shortcut: WebAppShortcut, subject: String?, text: String) {
        val template = shortcut.shareUrl?.takeIf { it.isNotBlank() }
        val target = if (template != null) ShortcutShare.fill(template, subject, text) else ShortcutShare.findUrl(text)
        if (target == null) {
            getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(shortcut.name, text))
            Toast.makeText(this, getString(R.string.share_to_web_app_copied, shortcut.name), Toast.LENGTH_LONG).show()
        }
        val launch = ShortcutPinner.launchIntent(this, shortcut)
        target?.let { launch.putExtra(MainActivity.EXTRA_SHORTCUT_TARGET_URL, it) }
        ignoreErrors { startActivity(launch) }
        finish()
    }
}

@Composable
private fun ShareToWebAppDialog(
    shortcuts: List<WebAppShortcut>,
    onPick: (WebAppShortcut) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDialog(
        title = stringResource(R.string.share_to_web_app_title),
        onDismiss = onDismiss
    ) {
        if (shortcuts.isEmpty()) {
            Text(
                stringResource(R.string.shortcut_manager_empty),
                color = colors.secondaryText,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        shortcuts.forEach { shortcut ->
            ShareTargetRow(shortcut) { onPick(shortcut) }
        }
    }
}

@Composable
private fun ShareTargetRow(shortcut: WebAppShortcut, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val icon by produceState<ShortcutIcon?>(initialValue = null, shortcut) {
        value = withContext(Dispatchers.IO) { ShortcutIconRenderer.render(context, shortcut) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            icon?.let { ShortcutIconImage(it, 36.dp) }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                shortcut.name,
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                Uri.parse(shortcut.url).host ?: shortcut.url,
                color = colors.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
