package com.vectorlogic.blackjackcounter.domain.stats

import kotlin.math.roundToInt

/**
 * Every hand played to the end in the basic strategy quiz, kept across sessions: the totals, the
 * streaks, and the most recent results ([recent]: '1' right, '0' wrong, oldest first, at most
 * [RECENT_LIMIT]). The current streak carries over between sessions.
 */
data class BasicStrategyStats(
    val answered: Int = 0,
    val correct: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val recent: String = ""
) {
    val isEmpty: Boolean get() = answered == 0

    fun record(isCorrect: Boolean): BasicStrategyStats {
        val streak = if (isCorrect) currentStreak + 1 else 0
        return BasicStrategyStats(
            answered = answered + 1,
            correct = correct + if (isCorrect) 1 else 0,
            currentStreak = streak,
            bestStreak = maxOf(bestStreak, streak),
            recent = (recent + if (isCorrect) '1' else '0').takeLast(RECENT_LIMIT)
        )
    }

    /** Share of all answers right, 0-100, or null before the first answer. */
    val accuracyPercent: Int? get() = percent(correct, answered)

    /** Share of the latest [window] answers right (fewer if that is all there is), or null. */
    fun recentAccuracyPercent(window: Int): Int? {
        val results = recent.takeLast(window)
        return percent(results.count { it == '1' }, results.length)
    }

    private fun percent(right: Int, total: Int): Int? =
        if (total == 0) null else (right * 100.0 / total).roundToInt()

    companion object {
        const val RECENT_LIMIT = 1000
        const val SHORT_WINDOW = 100
    }
}
