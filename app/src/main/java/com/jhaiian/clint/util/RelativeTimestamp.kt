package com.jhaiian.clint.util

import android.icu.text.RelativeDateTimeFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

fun formatRelativeTimestamp(millis: Long): String {
    val itemCal = Calendar.getInstance().apply { timeInMillis = millis }
    val nowCal = Calendar.getInstance()

    val isSameDay = itemCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        itemCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = itemCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
        itemCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

    val timePart = SimpleDateFormat("h:mm a", Locale.getDefault()).format(itemCal.time)

    return when {
        isSameDay -> timePart
        isYesterday -> "Yesterday, $timePart"
        itemCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) ->
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(itemCal.time)
        else ->
            SimpleDateFormat("MMM d yyyy, h:mm a", Locale.getDefault()).format(itemCal.time)
    }
}

fun formatTimeAgo(millis: Long, locale: Locale): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(System.currentTimeMillis() - millis).coerceAtLeast(1L)
    val hours = TimeUnit.MINUTES.toHours(minutes)
    val days = TimeUnit.HOURS.toDays(hours)
    val (amount, unit) = when {
        days > 0L -> days to RelativeDateTimeFormatter.RelativeUnit.DAYS
        hours > 0L -> hours to RelativeDateTimeFormatter.RelativeUnit.HOURS
        else -> minutes to RelativeDateTimeFormatter.RelativeUnit.MINUTES
    }
    return RelativeDateTimeFormatter.getInstance(locale).format(amount.toDouble(), RelativeDateTimeFormatter.Direction.LAST, unit)
}
