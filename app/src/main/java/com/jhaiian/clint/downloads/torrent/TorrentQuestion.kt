package com.jhaiian.clint.downloads.torrent

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.browser.sheets.ActionSheetRow
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.CompletableDeferred

internal class TorrentChoice<T : Any>(@StringRes val label: Int, val value: T, val icon: ImageVector? = null)

internal class TorrentAnswer(@StringRes val label: Int, val icon: ImageVector?, val choose: () -> Unit)

internal class TorrentQuestion(
    @StringRes val title: Int,
    val message: String,
    @StringRes val cancelLabel: Int?,
    val answers: List<TorrentAnswer>,
    val cancel: () -> Unit
)

internal class TorrentQuestions {

    var current by mutableStateOf<TorrentQuestion?>(null)
        private set

    suspend fun <T : Any> ask(
        @StringRes title: Int,
        message: String,
        @StringRes cancelLabel: Int?,
        choices: List<TorrentChoice<T>>
    ): T? {
        val answer = CompletableDeferred<T?>()
        current = TorrentQuestion(
            title = title,
            message = message,
            cancelLabel = cancelLabel,
            answers = choices.map { choice -> TorrentAnswer(choice.label, choice.icon) { answer.complete(choice.value) } },
            cancel = { answer.complete(null) }
        )
        return try {
            answer.await()
        } finally {
            current = null
        }
    }
}

@Composable
internal fun TorrentQuestionDialog(question: TorrentQuestion) {
    val colors = LocalClintColors.current
    ClintDialog(
        title = stringResource(question.title),
        onDismiss = question.cancel,
        cancelable = question.cancelLabel != null,
        footer = {
            ClintDialogFooter {
                question.cancelLabel?.let { ClintDialogButton(stringResource(it), onClick = question.cancel) }
                question.answers.filter { it.icon == null }.forEach { ClintDialogButton(stringResource(it.label), onClick = it.choose) }
            }
        }
    ) {
        Text(question.message, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        question.answers.forEach { answer ->
            answer.icon?.let { ActionSheetRow(it, stringResource(answer.label), answer.choose) }
        }
    }
}
