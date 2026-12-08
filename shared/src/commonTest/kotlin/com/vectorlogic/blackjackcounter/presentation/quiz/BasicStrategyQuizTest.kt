package com.vectorlogic.blackjackcounter.presentation.quiz

import com.vectorlogic.blackjackcounter.domain.model.BlackjackPayoutRule
import com.vectorlogic.blackjackcounter.domain.model.CounterSessionState
import com.vectorlogic.blackjackcounter.domain.model.DealerPeekRule
import com.vectorlogic.blackjackcounter.domain.model.DealerSoft17Rule
import com.vectorlogic.blackjackcounter.domain.model.DoubleDownRule
import com.vectorlogic.blackjackcounter.domain.model.SurrenderRule
import com.vectorlogic.blackjackcounter.domain.model.TableRules
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine.ChartHandType
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyPlay
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BasicStrategyQuizTest {

    // S17, no peek, double on 9-11 only, DAS, no surrender, 3:2, 6 decks, up to 4 hands.
    private val europeanRules = TableRules(
        dealerSoft17Rule = DealerSoft17Rule.STAND,
        dealerPeekRule = DealerPeekRule.NO_PEEK,
        blackjackPayoutRule = BlackjackPayoutRule.THREE_TO_TWO,
        doubleDownRule = DoubleDownRule.NINE_TO_ELEVEN,
        doubleAfterSplit = true,
        surrenderRule = SurrenderRule.NONE,
        maxSplitHands = 4
    )

    private val ruleSets = listOf(
        europeanRules,
        TableRules(),
        TableRules(surrenderRule = SurrenderRule.LATE),
        TableRules(dealerSoft17Rule = DealerSoft17Rule.HIT, surrenderRule = SurrenderRule.LATE),
        TableRules(dealerPeekRule = DealerPeekRule.ACE_ONLY, doubleAfterSplit = false),
        TableRules(doubleDownRule = DoubleDownRule.TEN_TO_ELEVEN, surrenderRule = SurrenderRule.EARLY)
    )

    private fun quiz(rules: TableRules = europeanRules, scale: Double = 1.0) = BasicStrategyQuiz(
        state = CounterSessionState(totalDecks = 6, decksRemaining = 6.0, tableRules = rules),
        trueCountScale = scale,
        systemName = "Hi-Lo",
        usesSelectedSystem = true
    )

    private fun hand(first: Int, second: Int, dealer: Int, trueCount: Double = 0.0) =
        BasicStrategyHand(firstCard = first, secondCard = second, dealerUpcard = dealer, trueCount = trueCount)

    /** Every two-card hand the quiz can deal, against every upcard. */
    private val allHands: List<BasicStrategyHand> = (2..11).flatMap { first ->
        (first..11).filterNot { second -> first + second == 21 }.flatMap { second ->
            (2..11).map { dealer -> hand(first, second, dealer) }
        }
    }

    @Test
    fun `hard 8 vs 5 hits and cannot double under double on 9 to 11`() {
        val quiz = quiz()
        val hand = hand(5, 3, 5)
        assertEquals(ChartHandType.HARD, hand.handType)
        assertEquals(8, hand.handValue)
        assertEquals(StrategyPlay.HIT, quiz.correctPlay(hand, includeDeviations = false))
        assertEquals(listOf(StrategyPlay.HIT, StrategyPlay.STAND), quiz.choices(hand))
    }

    @Test
    fun `hard 11 vs ace hits under S17 and no peek but double stays selectable`() {
        val quiz = quiz()
        val hand = hand(6, 5, BasicStrategyHand.ACE)
        assertEquals(StrategyPlay.HIT, quiz.correctPlay(hand, includeDeviations = false))
        assertEquals(listOf(StrategyPlay.HIT, StrategyPlay.STAND, StrategyPlay.DOUBLE), quiz.choices(hand))
    }

    @Test
    fun `hard 12 vs 4 stands, and hits below TC 0 with deviations`() {
        val quiz = quiz()
        assertEquals(StrategyPlay.STAND, quiz.correctPlay(hand(10, 2, 4), includeDeviations = false))
        assertEquals(StrategyPlay.STAND, quiz.correctPlay(hand(10, 2, 4, trueCount = 0.0), includeDeviations = true))
        // Without deviations the count is ignored.
        assertEquals(StrategyPlay.STAND, quiz.correctPlay(hand(10, 2, 4, trueCount = -1.0), includeDeviations = false))
        val negative = hand(10, 2, 4, trueCount = -1.0)
        assertEquals(StrategyPlay.HIT, quiz.correctPlay(negative, includeDeviations = true))
        assertTrue(quiz.cell(negative, includeDeviations = true).isDeviation)
    }

    @Test
    fun `no peek turns doubles against a ten into hits`() {
        val quiz = quiz()
        assertEquals(StrategyPlay.HIT, quiz.correctPlay(hand(6, 5, 10), includeDeviations = false))
        assertEquals(StrategyPlay.DOUBLE, quiz.correctPlay(hand(6, 5, 9), includeDeviations = false))
        assertEquals(StrategyPlay.DOUBLE, quiz.correctPlay(hand(6, 4, 9), includeDeviations = false))
    }

    @Test
    fun `double is offered only on totals of 9 to 11 under that rule`() {
        val quiz = quiz()
        allHands.forEach { hand ->
            val total = when (hand.handType) {
                ChartHandType.PAIR -> hand.handValue * 2
                ChartHandType.SOFT -> 11 + hand.handValue
                ChartHandType.HARD -> hand.handValue
            }
            assertEquals(total in 9..11, StrategyPlay.DOUBLE in quiz.choices(hand), "$hand (total $total)")
        }
        // A pair of fives is a hard 10, so it may double; soft hands never can.
        assertTrue(StrategyPlay.DOUBLE in quiz.choices(hand(5, 5, 6)))
        assertFalse(StrategyPlay.DOUBLE in quiz.choices(hand(BasicStrategyHand.ACE, 7, 6)))
    }

    @Test
    fun `split is offered for pairs only and surrender only where the table offers it`() {
        ruleSets.forEach { rules ->
            val quiz = quiz(rules)
            allHands.forEach { hand ->
                val choices = quiz.choices(hand)
                assertEquals(hand.firstCard == hand.secondCard, StrategyPlay.SPLIT in choices, "$hand, $rules")
                assertEquals(rules.surrenderRule != SurrenderRule.NONE, StrategyPlay.SURRENDER in choices, "$hand, $rules")
                assertTrue(StrategyPlay.HIT in choices && StrategyPlay.STAND in choices)
            }
        }
        val quiz = quiz()
        assertEquals(StrategyPlay.SPLIT, quiz.correctPlay(hand(8, 8, 6), includeDeviations = false))
        assertEquals(StrategyPlay.SPLIT, quiz.correctPlay(hand(9, 9, 6), includeDeviations = false))
    }

    @Test
    fun `the right play is always one of the offered choices`() {
        ruleSets.forEach { rules ->
            listOf(1.0, 1.79).forEach { scale ->
                val quiz = quiz(rules, scale)
                allHands.forEach { base ->
                    (-4..7).forEach { count ->
                        val hand = base.copy(trueCount = count * scale)
                        listOf(false, true).forEach { deviations ->
                            val play = quiz.correctPlay(hand, deviations)
                            assertTrue(play in quiz.choices(hand), "$play for $hand, deviations $deviations, $rules")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `basic strategy answers match the engine's chart cells without a count`() {
        ruleSets.forEach { rules ->
            val quiz = quiz(rules)
            val state = CounterSessionState(tableRules = rules)
            allHands.forEach { hand ->
                val cell = CounterStrategyEngine.cellForHand(
                    state, hand.handType, hand.handValue, hand.dealerUpcard,
                    decisionTrueCount = null, trueCountScale = 1.0
                )
                assertEquals(StrategyPlay.fromAction(cell.action), quiz.correctPlay(hand, includeDeviations = false))
                assertFalse(cell.isDeviation)
            }
        }
    }

    @Test
    fun `dealt hands are valid two-card hands of every kind and never a blackjack`() {
        val quiz = quiz()
        val random = Random(42)
        val hands = List(3000) { quiz.deal(random) }
        hands.forEach { hand ->
            assertTrue(hand.firstCard in 2..11 && hand.secondCard in 2..11, "$hand")
            assertTrue(hand.dealerUpcard in 2..11, "$hand")
            assertNotEquals(21, hand.firstCard + hand.secondCard, "$hand")
            assertTrue(hand.trueCount in -3.0..6.0, "$hand")
        }
        assertEquals(ChartHandType.entries.toSet(), hands.map { it.handType }.toSet())
        assertEquals((2..11).toSet(), hands.map { it.dealerUpcard }.toSet())
        val hardTotals = hands.filter { it.handType == ChartHandType.HARD }.map { it.handValue }.toSet()
        assertEquals((5..19).toSet(), hardTotals)
    }

    @Test
    fun `score tracks accuracy and streaks`() {
        val score = listOf(true, true, false, true, true, true, false)
            .fold(BasicStrategyScore()) { score, correct -> score.record(correct) }
        assertEquals(7, score.answered)
        assertEquals(5, score.correct)
        assertEquals(71, score.accuracyPercent)
        assertEquals(0, score.streak)
        assertEquals(3, score.bestStreak)
        assertEquals(0, BasicStrategyScore().accuracyPercent)
    }
}
