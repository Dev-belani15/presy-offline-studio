package com.presy.app.utils

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatters {
    private val DAY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun formatDuration(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString(8) {
            if (hours > 0L) {
                append(hours).append(':')
                if (minutes < 10L) append('0')
            }
            append(minutes).append(':')
            if (seconds < 10L) append('0')
            append(seconds)
        }
    }

    fun formatListeningTime(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun todayDayKey(epochMs: Long = System.currentTimeMillis()): String {
        val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return date.format(DAY_FORMATTER)
    }

    fun lastSevenDayKeys(today: LocalDate = LocalDate.now()): List<String> {
        return (6 downTo 0).map { offset ->
            today.minusDays(offset.toLong()).format(DAY_FORMATTER)
        }
    }

    fun shortDayLabel(dayKey: String): String {
        return runCatching {
            val d = LocalDate.parse(dayKey, DAY_FORMATTER)
            d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        }.getOrDefault(dayKey.takeLast(5))
    }

    fun currentGreeting(hourOfDay: Int = java.time.LocalTime.now().hour): String {
        return when (hourOfDay) {
            in 5..11 -> "Good Morning!"
            in 12..16 -> "Good Afternoon!"
            in 17..21 -> "Good Evening!"
            else -> "Night Owl Mode!"
        }
    }

    fun formatPlaybackSpeed(speed: Float): String {
        val roundedHundredths = kotlin.math.round(speed.coerceIn(0.5f, 3.0f) * 100f).toInt()
        val whole = roundedHundredths / 100
        val frac = roundedHundredths % 100
        return when {
            frac == 0 -> "$whole.0x"
            frac % 10 == 0 -> "$whole.${frac / 10}x"
            else -> "$whole.${frac.toString().padStart(2, '0')}x"
        }
    }

    fun formatCount(count: Int, singular: String, plural: String = "${singular}s"): String {
        return if (count == 1) "$count $singular" else "$count $plural"
    }
}
