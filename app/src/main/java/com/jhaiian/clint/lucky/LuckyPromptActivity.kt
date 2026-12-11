package com.jhaiian.clint.lucky

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.ignoreErrors

class LuckyPromptActivity : ClintActivity() {

    override val translucentWindow: Boolean get() = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val update = intent.getIntExtra(EXTRA_REASON, REASON_INSTALL) == REASON_UPDATE
        setContent {
            ClintComposeTheme {
                LuckyPromptDialog(
                    update = update,
                    onDismiss = { finish() },
                    onGetLucky = {
                        openReleases()
                        finish()
                    }
                )
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun openReleases() {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse(LuckyHandoff.RELEASES_URL))
        ignoreErrors { startActivity(intent) }
    }

    companion object {
        const val REASON_INSTALL = 0
        const val REASON_UPDATE = 1
        private const val EXTRA_REASON = "lucky_prompt_reason"

        fun show(context: Context, reason: Int) {
            val intent = Intent(context, LuckyPromptActivity::class.java).putExtra(EXTRA_REASON, reason)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ignoreErrors { context.startActivity(intent) }
        }
    }
}

@Composable
private fun LuckyPromptDialog(
    update: Boolean,
    onDismiss: () -> Unit,
    onGetLucky: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDialog(
        title = stringResource(if (update) R.string.lucky_update_title else R.string.lucky_prompt_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(if (update) R.string.lucky_update_action else R.string.lucky_prompt_get),
                onPositive = onGetLucky,
                cancelLabel = stringResource(R.string.lucky_prompt_not_now)
            )
        }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (update) Icons.Filled.SystemUpdate else luckyIcon(),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                stringResource(if (update) R.string.lucky_update_message else R.string.lucky_prompt_intro),
                color = colors.onSurface,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f).padding(start = 14.dp)
            )
        }
        LuckyFeatureRow(Icons.Filled.Movie, R.string.lucky_feature_formats_title, R.string.lucky_feature_formats_summary)
        LuckyFeatureRow(Icons.Filled.HdrOn, R.string.lucky_feature_picture_title, R.string.lucky_feature_picture_summary)
        LuckyFeatureRow(Icons.Filled.Link, R.string.lucky_feature_handoff_title, R.string.lucky_feature_handoff_summary)
        LuckyFeatureRow(Icons.Filled.Favorite, R.string.lucky_feature_free_title, R.string.lucky_feature_free_summary)
    }
}

@Composable
private fun LuckyFeatureRow(icon: ImageVector, title: Int, summary: Int) {
    val colors = LocalClintColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.padding(top = 2.dp).size(22.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(stringResource(title), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                stringResource(summary),
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
