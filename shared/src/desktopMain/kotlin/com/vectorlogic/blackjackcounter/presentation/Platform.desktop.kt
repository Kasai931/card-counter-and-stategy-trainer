package com.vectorlogic.blackjackcounter.presentation

import androidx.compose.runtime.Composable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun practiceDateLabel(epochMs: Long): String = formatPracticeDate(epochMs, ZoneId.systemDefault())

// Matches Android's DateUtils.FORMAT_SHOW_DATE | FORMAT_ABBREV_MONTH: localized abbreviated
// month and day, plus the year only for dates outside the current year.
internal fun formatPracticeDate(epochMs: Long, zone: ZoneId, today: LocalDate = LocalDate.now(zone)): String {
    val date = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
    val pattern = if (date.year == today.year) "MMMd" else "yMMMd"
    return DateTimeFormatter.ofLocalizedPattern(pattern).format(date)
}
