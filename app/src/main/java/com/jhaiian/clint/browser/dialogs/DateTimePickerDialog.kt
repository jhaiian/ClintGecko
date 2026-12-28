package com.jhaiian.clint.browser.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDatePickerDialog
import com.jhaiian.clint.ui.ClintDateTimeLocalPickerDialog
import com.jhaiian.clint.ui.ClintMonthPickerDialog
import com.jhaiian.clint.ui.ClintTimePickerDialog
import com.jhaiian.clint.ui.ClintWeekPickerDialog
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoField
import java.time.temporal.IsoFields
import java.util.Locale
import org.mozilla.geckoview.GeckoSession.PromptDelegate.DateTimePrompt

enum class DateTimePickerType(val inputType: String, val promptType: Int) {
    Date("date", DateTimePrompt.Type.DATE),
    Time("time", DateTimePrompt.Type.TIME),
    DateTimeLocal("datetime-local", DateTimePrompt.Type.DATETIME_LOCAL),
    Month("month", DateTimePrompt.Type.MONTH),
    Week("week", DateTimePrompt.Type.WEEK);

    companion object {
        fun fromInputType(inputType: String): DateTimePickerType? = values().firstOrNull { it.inputType == inputType }

        fun fromPromptType(promptType: Int): DateTimePickerType? = values().firstOrNull { it.promptType == promptType }
    }
}

class DateTimePickerRequest(
    val type: DateTimePickerType,
    val value: String,
    private var onResult: ((String?) -> Unit)?
) {
    fun finish(picked: String?) {
        onResult?.invoke(picked)
        onResult = null
    }
}

private fun parseIsoWeek(value: String): LocalDate {
    val match = Regex("""^(\d{4,})-W(\d{2})$""").matchEntire(value) ?: throw IllegalArgumentException()
    val year = match.groupValues[1].toInt()
    val week = match.groupValues[2].toLong()
    return LocalDate.of(year, 1, 4)
        .with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, week)
        .with(ChronoField.DAY_OF_WEEK, 1)
}

private fun parseInitial(type: DateTimePickerType, value: String): LocalDateTime {
    val now = LocalDateTime.now()
    return runCatching {
        when (type) {
            DateTimePickerType.Date -> LocalDate.parse(value).atStartOfDay()
            DateTimePickerType.Time -> LocalTime.parse(value).atDate(now.toLocalDate())
            DateTimePickerType.DateTimeLocal -> LocalDateTime.parse(value)
            DateTimePickerType.Month -> YearMonth.parse(value).atDay(1).atStartOfDay()
            DateTimePickerType.Week -> parseIsoWeek(value).atStartOfDay()
        }
    }.getOrDefault(now)
}

private fun formatMonth(month: YearMonth): String =
    String.format(Locale.ROOT, "%04d-%02d", month.year, month.monthValue)

private fun formatWeek(date: LocalDate): String =
    String.format(
        Locale.ROOT, "%04d-W%02d",
        date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
    )

private fun formatTime(hour: Int, minute: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", hour, minute)

@Composable
internal fun DateTimePickerDialog(request: DateTimePickerRequest, onDismiss: () -> Unit) {
    val initial = remember(request) { parseInitial(request.type, request.value) }

    val cancel = {
        request.finish(null)
        onDismiss()
    }

    when (request.type) {
        DateTimePickerType.Date -> {
            val currentMillis = remember(request) {
                initial.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            ClintDatePickerDialog(
                currentMillis = currentMillis,
                title = stringResource(R.string.date_time_picker_select_date),
                onDismiss = cancel
            ) { year, month, day ->
                request.finish(LocalDate.of(year, month + 1, day).toString())
            }
        }
        DateTimePickerType.Time -> {
            ClintTimePickerDialog(
                title = stringResource(R.string.date_time_picker_select_time),
                initialHour = initial.hour,
                initialMinute = initial.minute,
                onDismiss = cancel
            ) { hour, minute ->
                request.finish(formatTime(hour, minute))
            }
        }
        DateTimePickerType.DateTimeLocal -> {
            ClintDateTimeLocalPickerDialog(
                initial = initial,
                onDismiss = cancel
            ) { picked ->
                request.finish("${picked.toLocalDate()}T${formatTime(picked.hour, picked.minute)}")
            }
        }
        DateTimePickerType.Month -> {
            ClintMonthPickerDialog(
                initial = YearMonth.from(initial),
                onDismiss = cancel
            ) { picked ->
                request.finish(formatMonth(picked))
            }
        }
        DateTimePickerType.Week -> {
            ClintWeekPickerDialog(
                initial = initial.toLocalDate(),
                onDismiss = cancel
            ) { monday ->
                request.finish(formatWeek(monday))
            }
        }
    }
}
