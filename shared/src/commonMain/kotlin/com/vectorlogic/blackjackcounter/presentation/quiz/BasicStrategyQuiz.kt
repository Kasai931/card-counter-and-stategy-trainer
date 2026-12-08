package com.vectorlogic.blackjackcounter.presentation.quiz

import com.vectorlogic.blackjackcounter.domain.model.CounterCalculations
import com.vectorlogic.blackjackcounter.domain.model.CounterSessionState
import com.vectorlogic.blackjackcounter.domain.model.SurrenderRule
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine.ChartHandType
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyPlay
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyTableCell
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * One dealt hand: two player cards and the dealer's upcard, as chart values (2-10, 11 = ace).
 * [trueCount] is the native true count shown when deviations are included; ignored otherwise.
 */
data class BasicStrategyHand(
    val firstCard: Int,
    val secondCard: Int,
    val dealerUpcard: Int,
    val trueCount: Double
) {
    val handType: ChartHandType
        get() = when {
            firstCard == secondCard -> ChartHandType.PAIR
            firstCard == ACE || secondCard == ACE -> ChartHandType.SOFT
            else -> ChartHandType.HARD
        }

    /** The chart row: the hard total, the non-ace card of a soft hand, or the pair's rank. */
    val handValue: Int
        get() = when (handType) {
            ChartHandType.PAIR -> firstCard
            ChartHandType.SOFT -> if (firstCard == ACE) secondCard else firstCard
            ChartHandType.HARD -> firstCard + secondCard
        }

    /** The total the player holds: soft hands count the ace as 11. */
    val total: Int
        get() = when (handType) {
            ChartHandType.PAIR -> if (firstCard == ACE) 12 else firstCard * 2
            ChartHandType.SOFT -> ACE + handValue
            ChartHandType.HARD -> handValue
        }

    companion object {
        const val ACE = 11
    }
}

/** A running tally of a quiz session. */
data class BasicStrategyScore(
    val answered: Int = 0,
    val correct: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0
) {
    /** Share of answers right, 0-100, rounded; 0 before the first answer. */
    val accuracyPercent: Int
        get() = if (answered == 0) 0 else (correct * 100.0 / answered).roundToInt()

    fun record(isCorrect: Boolean): BasicStrategyScore {
        val newStreak = if (isCorrect) streak + 1 else 0
        return BasicStrategyScore(
            answered = answered + 1,
            correct = correct + if (isCorrect) 1 else 0,
            streak = newStreak,
            bestStreak = maxOf(bestStreak, newStreak)
        )
    }
}

/**
 * A basic strategy quiz for one set of table rules. Every answer comes from the Strategy Chart's
 * engine, so the quiz follows the same rules as the chart. With deviations included, the hand's
 * true count also applies the chart's count indices.
 *
 * @param trueCountScale the scale of the system whose true counts are shown ([systemName]).
 *   Running-count systems (KO, ReKO) have no true-count indices, so they use Hi-Lo.
 */
class BasicStrategyQuiz(
    private val state: CounterSessionState,
    private val trueCountScale: Double,
    val systemName: String,
    val usesSelectedSystem: Boolean
) {
    private val rules = state.tableRules
    private val surrenderAllowed = rules.surrenderRule != SurrenderRule.NONE

    fun cell(hand: BasicStrategyHand, includeDeviations: Boolean): StrategyTableCell =
        CounterStrategyEngine.cellForHand(
            state = state,
            handType = hand.handType,
            handValue = hand.handValue,
            dealerUpcard = hand.dealerUpcard,
            decisionTrueCount = if (includeDeviations) hand.trueCount else null,
            trueCountScale = trueCountScale
        )

    fun correctPlay(hand: BasicStrategyHand, includeDeviations: Boolean): StrategyPlay =
        StrategyPlay.fromAction(cell(hand, includeDeviations).action)

    /**
     * The plays the table allows on this two-card hand: double only where the double-down rule
     * permits it, split only for pairs, surrender only where the table offers it.
     */
    fun choices(hand: BasicStrategyHand): List<StrategyPlay> = StrategyPlay.entries.filter { play ->
        when (play) {
            StrategyPlay.DOUBLE -> CounterStrategyEngine.isDoubleAllowed(rules, hand.handType, hand.handValue)
            StrategyPlay.SPLIT -> hand.handType == ChartHandType.PAIR && rules.maxSplitHands >= 2
            StrategyPlay.SURRENDER -> surrenderAllowed
            else -> true
        }
    }

    /** A random hand: hard, soft or pair with equal odds, against any upcard. Never a blackjack. */
    fun deal(random: Random = Random.Default): BasicStrategyHand {
        val (first, second) = when (random.nextInt(3)) {
            0 -> {
                // Two different non-ace cards; 4 and 20 only come as pairs.
                val total = random.nextInt(MIN_HARD, MAX_HARD + 1)
                val splits = (2..10).mapNotNull { low ->
                    val high = total - low
                    if (high in (low + 1)..10) low to high else null
                }
                splits[random.nextInt(splits.size)].let { (low, high) ->
                    if (random.nextBoolean()) low to high else high to low
                }
            }
            1 -> {
                val other = random.nextInt(2, 10)
                if (random.nextBoolean()) BasicStrategyHand.ACE to other else other to BasicStrategyHand.ACE
            }
            else -> random.nextInt(2, BasicStrategyHand.ACE + 1).let { it to it }
        }
        return BasicStrategyHand(
            firstCard = first,
            secondCard = second,
            dealerUpcard = random.nextInt(2, BasicStrategyHand.ACE + 1),
            trueCount = randomTrueCount(random)
        )
    }

    /** A whole Hi-Lo count from -3 to +6 in this system's scale, where the common indices lie. */
    private fun randomTrueCount(random: Random): Double {
        val hiLoCount = random.nextInt(MIN_HI_LO_COUNT, MAX_HI_LO_COUNT + 1)
        return CounterCalculations.roundToOneDecimal(hiLoCount * trueCountScale)
    }

    private companion object {
        const val MIN_HARD = 5
        const val MAX_HARD = 19
        const val MIN_HI_LO_COUNT = -3
        const val MAX_HI_LO_COUNT = 6
    }
}
