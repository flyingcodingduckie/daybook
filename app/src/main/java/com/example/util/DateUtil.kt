package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class YearMonthKey(
    val year: Int,
    val month: Int // 1..12
) {
    fun plusMonths(delta: Int): YearMonthKey {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, delta)
        }
        return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun lengthOfMonth(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** 0 = Sunday, 1 = Monday, ..., 6 = Saturday */
    fun firstDayOfWeekIndex(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    fun formatTitle(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun isoDate(day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    companion object {
        fun now(): YearMonthKey {
            val cal = Calendar.getInstance()
            return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }

        fun fromIso(isoDate: String): YearMonthKey {
            val parts = isoDate.split("-")
            if (parts.size != 3) return now()
            val y = parts[0].toIntOrNull() ?: return now()
            val m = parts[1].toIntOrNull() ?: return now()
            return YearMonthKey(y, m.coerceIn(1, 12))
        }
    }
}

object DateUtil {
    private val isoFormat: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    }

    fun todayIso(): String = isoFormat.get()!!.format(Date())

    fun dayOfYear(): Int = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)

    fun greetingForNow(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            in 18..21 -> "Good evening"
            else -> "Quiet night"
        }
    }

    fun parseIsoToMillis(isoDate: String): Long? {
        return try {
            val parsed = isoFormat.get()!!.parse(isoDate) ?: return null
            // Noon UTC avoids DST/timezone edge shifts when feeding Material3 DatePicker
            val localCal = Calendar.getInstance().apply { time = parsed }
            val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH),
                    localCal.get(Calendar.DAY_OF_MONTH),
                    12,
                    0,
                    0
                )
            }
            utcCal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    fun utcMillisToIso(millis: Long): String {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH) + 1,
            utcCal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun addDays(isoDate: String, days: Int): String {
        val parsed = runCatching { isoFormat.get()!!.parse(isoDate) }.getOrNull() ?: return isoDate
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_MONTH, days)
        }
        return isoFormat.get()!!.format(cal.time)
    }

    fun formatFriendlyDate(isoDate: String): String {
        val today = todayIso()
        val yesterday = addDays(today, -1)
        return when (isoDate) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> {
                val date = runCatching { isoFormat.get()!!.parse(isoDate) }.getOrNull() ?: return isoDate
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(date)
            }
        }
    }

    fun formatFullEditorialDate(isoDate: String): String {
        val date = runCatching { isoFormat.get()!!.parse(isoDate) }.getOrNull() ?: return isoDate
        return SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(date)
    }

    fun formatDayNumber(isoDate: String): String {
        val parts = isoDate.split("-")
        return parts.getOrNull(2)?.toIntOrNull()?.toString() ?: ""
    }

    fun formatMonthShort(isoDate: String): String {
        val date = runCatching { isoFormat.get()!!.parse(isoDate) }.getOrNull() ?: return ""
        return SimpleDateFormat("MMM", Locale.getDefault()).format(date).uppercase(Locale.getDefault())
    }

    fun formatWeekdayShort(isoDate: String): String {
        val date = runCatching { isoFormat.get()!!.parse(isoDate) }.getOrNull() ?: return ""
        return SimpleDateFormat("EEE", Locale.getDefault()).format(date)
    }

    fun formatRelativeTime(timestampSeconds: Long?): String {
        if (timestampSeconds == null || timestampSeconds <= 0L) return "Just now"
        val nowMs = System.currentTimeMillis()
        val diffMs = (nowMs - timestampSeconds * 1000L).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days < 7L -> "${days}d ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampSeconds * 1000L))
        }
    }

    fun computeStreak(isoDates: Set<String>): Int {
        if (isoDates.isEmpty()) return 0
        val today = todayIso()
        val yesterday = addDays(today, -1)
        var cursor = when {
            isoDates.contains(today) -> today
            isoDates.contains(yesterday) -> yesterday
            else -> return 0
        }
        var streak = 0
        var guard = 0
        while (isoDates.contains(cursor) && guard < 3650) {
            streak++
            cursor = addDays(cursor, -1)
            guard++
        }
        return streak
    }
}
