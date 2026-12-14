package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DateUtils {
    private fun dateFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun shortDayFormat() = SimpleDateFormat("EEE", Locale.US)
    private fun displayDateFormat() = SimpleDateFormat("EEE, MMM d", Locale.US)
    private fun monthDayFormat() = SimpleDateFormat("MMM d", Locale.US)

    fun todayDateKey(): String = dateFormat().format(Calendar.getInstance().time)

    fun dateKeyOffset(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return dateFormat().format(cal.time)
    }

    /**
     * Returns the 7 date keys (Mon..Sun) for the week at [weekOffset] (0 = current week, -1 = last week).
     */
    fun weekDateKeys(weekOffset: Int = 0): List<String> {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val diffToMonday = if (dayOfWeek == Calendar.SUNDAY) -6 else Calendar.MONDAY - dayOfWeek
        cal.add(Calendar.DAY_OF_YEAR, diffToMonday + (weekOffset * 7))

        val result = mutableListOf<String>()
        val fmt = dateFormat()
        repeat(7) {
            result.add(fmt.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }

    fun weekRangeLabel(weekOffset: Int): String {
        val keys = weekDateKeys(weekOffset)
        val first = parseDateKey(keys.first()) ?: return ""
        val last = parseDateKey(keys.last()) ?: return ""
        val fmt = monthDayFormat()
        return "${fmt.format(first.time)} – ${fmt.format(last.time)}"
    }

    fun shortDayLabel(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return shortDayFormat().format(cal.time)
    }

    fun dayNumberLabel(dateKey: String): String {
        return dateKey.takeLast(2).trimStart('0').ifEmpty { "0" }
    }

    fun displayDateLabel(dateKey: String): String {
        if (dateKey == todayDateKey()) return "Today"
        if (dateKey == dateKeyOffset(-1)) return "Yesterday"
        val cal = parseDateKey(dateKey) ?: return dateKey
        return displayDateFormat().format(cal.time)
    }

    fun parseDateKey(dateKey: String): Calendar? {
        return try {
            val date = dateFormat().parse(dateKey) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    fun formatMinutesCompact(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatMinutesDecimalHours(totalMinutes: Int): String {
        val hours = totalMinutes.coerceAtLeast(0) / 60.0
        return String.format(Locale.US, "%.1fh", hours)
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = clamped / 60
        val minute = clamped % 60
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
    }

    fun formatMinuteOfDay24(minuteOfDay: Int): String {
        val clamped = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = clamped / 60
        val minute = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hour24, minute)
    }

    fun currentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    data class DayWindowMetrics(
        val totalWindowMinutes: Int,
        val elapsedMinutes: Int,
        val remainingMinutes: Int,
        val progressFraction: Float,
        val isWithinWindow: Boolean
    )

    /**
     * Supports both standard daytime windows (e.g. 07:00 -> 23:00) and overnight windows (e.g. 10:00 -> 02:00).
     */
    fun computeDayWindowMetrics(
        dayStartMinute: Int,
        dayEndMinute: Int,
        nowMinute: Int = currentMinuteOfDay()
    ): DayWindowMetrics {
        val start = ((dayStartMinute % 1440) + 1440) % 1440
        val end = ((dayEndMinute % 1440) + 1440) % 1440
        val totalWindow = if (end > start) {
            end - start
        } else if (end < start) {
            (1440 - start) + end
        } else {
            1440
        }

        val elapsed = if (end > start) {
            when {
                nowMinute < start -> 0
                nowMinute >= end -> totalWindow
                else -> nowMinute - start
            }
        } else if (end < start) {
            when {
                nowMinute >= start -> nowMinute - start
                nowMinute <= end -> (1440 - start) + nowMinute
                else -> totalWindow
            }
        } else {
            nowMinute
        }

        val remaining = (totalWindow - elapsed).coerceAtLeast(0)
        val fraction = if (totalWindow > 0) (elapsed.toFloat() / totalWindow.toFloat()).coerceIn(0f, 1f) else 0f
        val within = if (end > start) {
            nowMinute in start..end
        } else if (end < start) {
            nowMinute >= start || nowMinute <= end
        } else {
            true
        }

        return DayWindowMetrics(
            totalWindowMinutes = totalWindow,
            elapsedMinutes = elapsed,
            remainingMinutes = remaining,
            progressFraction = fraction,
            isWithinWindow = within
        )
    }

    fun formatStopwatch(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}
