package com.vectorlogic.blackjackcounter.domain.stats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BasicStrategyStatsTest {

    @Test
    fun `streaks count and best streak is kept`() {
        var stats = BasicStrategyStats()
        listOf(true, true, true, false, true).forEach { stats = stats.record(it) }
        assertEquals(1, stats.currentStreak)
        assertEquals(3, stats.bestStreak)
        assertEquals(5, stats.answered)
        assertEquals(4, stats.correct)
    }

    @Test
    fun `empty stats have no percentages`() {
        val stats = BasicStrategyStats()
        assertTrue(stats.isEmpty)
        assertNull(stats.accuracyPercent)
        assertNull(stats.recentAccuracyPercent(100))
    }

    @Test
    fun `recent windows only count the latest answers`() {
        var stats = BasicStrategyStats()
        repeat(150) { stats = stats.record(false) }
        repeat(100) { stats = stats.record(true) }
        assertEquals(100, stats.recentAccuracyPercent(100))
        assertEquals(40, stats.accuracyPercent)
        assertEquals(40, stats.recentAccuracyPercent(1000))
    }

    @Test
    fun `recent history is capped at 1000`() {
        var stats = BasicStrategyStats()
        repeat(1200) { stats = stats.record(true) }
        assertEquals(1000, stats.recent.length)
        assertEquals(1200, stats.answered)
        assertEquals(1200, stats.bestStreak)
    }

    @Test
    fun `codec round trip and invalid input`() {
        var stats = BasicStrategyStats()
        listOf(true, false, true, true).forEach { stats = stats.record(it) }
        assertEquals(stats, PracticeHistoryCodec.decodeBasicStrategy(PracticeHistoryCodec.encodeBasicStrategy(stats)))
        assertEquals(BasicStrategyStats(), PracticeHistoryCodec.decodeBasicStrategy("nonsense"))
        assertEquals(BasicStrategyStats(), PracticeHistoryCodec.decodeBasicStrategy("3,9,1,1,101"))
    }

    @Test
    fun `history with only basic strategy answers is not empty`() {
        assertTrue(PracticeHistory().isEmpty)
        assertFalse(PracticeHistory().withBasicStrategyAnswer(true).isEmpty)
    }
}
