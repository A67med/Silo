package app.silo.notes.core

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object FormatUtils {
    fun formatTimestamp(epochMillis: Long, locale: Locale = Locale.getDefault()): String {
        val instant = Instant.ofEpochMilli(epochMillis)
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val dateTime = instant.atZone(zone)
        val nowDateTime = now.atZone(zone)

        return if (dateTime.toLocalDate() == nowDateTime.toLocalDate()) {
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                .withLocale(locale)
                .format(dateTime)
        } else {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(locale)
                .format(dateTime)
        }
    }

    fun formatFullDateTime(epochMillis: Long, locale: Locale = Locale.getDefault()): String {
        val dateTime = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .format(dateTime)
    }

    fun formatCount(value: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(value)

    fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 1
            minimumFractionDigits = 0
        }
        return when {
            bytes < 1024L -> "${nf.format(bytes)} B"
            bytes < 1024L * 1024L -> "${nf.format(bytes / 1024.0)} KB"
            bytes < 1024L * 1024L * 1024L -> "${nf.format(bytes / (1024.0 * 1024.0))} MB"
            else -> "${nf.format(bytes / (1024.0 * 1024.0 * 1024.0))} GB"
        }
    }

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(WHITESPACE_REGEX).count { it.isNotBlank() }
    }

    fun estimateReadingTimeMinutes(wordCount: Int): Int {
        if (wordCount <= 0) return 0
        return ((wordCount + 199) / 200).coerceAtLeast(1)
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}
