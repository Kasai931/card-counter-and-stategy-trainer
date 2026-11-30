package com.vectorlogic.blackjackcounter.presentation

import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class PracticeDateLabelTest {
    private val utc = ZoneOffset.UTC
    private val nov30 = LocalDate.of(2026, 11, 30).atStartOfDay(utc).toInstant().toEpochMilli()

    @Test
    fun `this year's dates leave out the year, like Android's DateUtils`() {
        Locale.setDefault(Locale.US)
        assertEquals("Nov 30", formatPracticeDate(nov30, utc, today = LocalDate.of(2026, 12, 1)))
    }

    @Test
    fun `other years' dates include the year`() {
        Locale.setDefault(Locale.US)
        assertEquals("Nov 30, 2026", formatPracticeDate(nov30, utc, today = LocalDate.of(2027, 1, 2)))
    }
}
