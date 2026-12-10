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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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

    private fun round(vararg cards: Int, dealer: Int, trueCount: Double = 0.0, split: Boolean = false) =
        BasicStrategyRound(
            dealerUpcard = dealer,
            trueCount = trueCount,
            hands = listOf(PlayerHand(cards = cards.toList(), isSplit = split))
        )

    private fun play(round: BasicStrategyRound, deviations: Boolean = false, quiz: BasicStrategyQuiz = quiz()) =
        quiz.correctPlay(round, deviations)

    @Test
    fun `hard 8 vs 5 hits and cannot double under double on 9 to 11`() {
        val r = round(5, 3, dealer = 5)
        assertEquals(StrategyPlay.HIT, play(r))
        assertFalse(quiz().isLegal(r, StrategyPlay.DOUBLE))
    }

    @Test
    fun `hard 11 vs ace hits without peek but double stays selectable`() {
        val r = round(5, 6, dealer = 11)
        assertEquals(StrategyPlay.HIT, play(r))
        assertTrue(quiz().isLegal(r, StrategyPlay.DOUBLE))
    }

    @Test
    fun `hard 12 vs 4 stands and hits at negative count with deviations`() {
        val r = round(10, 2, dealer = 4)
        assertEquals(StrategyPlay.STAND, play(r))
        assertEquals(StrategyPlay.STAND, play(r.copy(trueCount = 0.0), deviations = true))
        assertEquals(StrategyPlay.HIT, play(r.copy(trueCount = -2.0), deviations = true))
    }

    @Test
    fun `plain basic strategy ignores the count`() {
        val r = round(10, 2, dealer = 4, trueCount = -3.0)
        assertEquals(StrategyPlay.STAND, play(r, deviations = false))
    }

    @Test
    fun `double is only offered on two cards`() {
        val q = quiz()
        assertTrue(q.isLegal(round(4, 5, dealer = 6), StrategyPlay.DOUBLE))
        assertFalse(q.isLegal(round(2, 3, 4, dealer = 6), StrategyPlay.DOUBLE))
    }

    @Test
    fun `double after split follows the DAS rule`() {
        val r = round(5, 5, dealer = 6, split = true)
        assertTrue(quiz().isLegal(r, StrategyPlay.DOUBLE))
        val noDas = quiz(europeanRules.copy(doubleAfterSplit = false))
        assertFalse(noDas.isLegal(r, StrategyPlay.DOUBLE))
    }

    @Test
    fun `no surrender button when the table has none`() {
        val q = quiz()
        assertFalse(q.surrenderOffered)
        assertFalse(q.isLegal(round(10, 6, dealer = 10), StrategyPlay.SURRENDER))
        val late = quiz(TableRules(surrenderRule = SurrenderRule.LATE))
        assertTrue(late.surrenderOffered)
        assertTrue(late.isLegal(round(10, 6, dealer = 10), StrategyPlay.SURRENDER))
        assertFalse(late.isLegal(round(10, 3, 3, dealer = 10), StrategyPlay.SURRENDER))
        assertFalse(late.isLegal(round(10, 6, dealer = 10, split = true), StrategyPlay.SURRENDER))
    }

    @Test
    fun `split only on pairs`() {
        val q = quiz()
        assertTrue(q.isLegal(round(8, 8, dealer = 6), StrategyPlay.SPLIT))
        assertFalse(q.isLegal(round(8, 7, dealer = 6), StrategyPlay.SPLIT))
    }

    @Test
    fun `split stops at the maximum number of hands`() {
        val pair = PlayerHand(listOf(8, 8), isSplit = true)
        val other = PlayerHand(listOf(10, 7), isSplit = true, outcome = HandOutcome.STAND)
        val three = BasicStrategyRound(6, 0.0, listOf(pair, other, other))
        val four = BasicStrategyRound(6, 0.0, listOf(pair, other, other, other))
        assertTrue(quiz().isLegal(three, StrategyPlay.SPLIT))
        assertFalse(quiz().isLegal(four, StrategyPlay.SPLIT))
        // A pair that can't split is read as a hard total.
        assertEquals(ChartPosition(ChartHandType.HARD, 16), quiz().chartPosition(four))
    }

    @Test
    fun `split aces follow the resplit rule`() {
        val aces = round(11, 11, dealer = 6, split = true).let {
            it.copy(hands = listOf(it.hands[0].copy(isSplitAces = true)))
        }
        assertFalse(quiz(europeanRules.copy(resplitAces = false)).isLegal(aces, StrategyPlay.SPLIT))
        assertTrue(quiz(europeanRules.copy(resplitAces = true)).isLegal(aces, StrategyPlay.SPLIT))
    }

    @Test
    fun `hit adds a card and a bust ends the hand`() {
        val q = quiz()
        var r = round(10, 6, dealer = 10)
        repeat(20) { seed ->
            val next = q.apply(r, StrategyPlay.HIT, Random(seed))
            assertEquals(3, next.activeHand.cards.size)
            assertEquals(next.activeHand.total > 21, next.hands[0].outcome == HandOutcome.BUST)
        }
        r = q.apply(r, StrategyPlay.STAND)
        assertTrue(r.isOver)
    }

    @Test
    fun `double takes exactly one card and ends the hand`() {
        val next = quiz().apply(round(5, 5, dealer = 6), StrategyPlay.DOUBLE, Random(1))
        assertEquals(3, next.hands[0].cards.size)
        assertEquals(HandOutcome.DOUBLED, next.hands[0].outcome)
        assertTrue(next.isOver)
    }

    @Test
    fun `illegal play leaves the round unchanged`() {
        val r = round(2, 3, 4, dealer = 6)
        assertEquals(r, quiz().apply(r, StrategyPlay.DOUBLE))
    }

    @Test
    fun `split makes two hands with a new card each and resplits up to the limit`() {
        val q = quiz()
        repeat(50) { seed ->
            var r = round(8, 8, dealer = 6)
            val random = Random(seed)
            var guard = 0
            while (guard++ < 10 && q.isLegal(r, StrategyPlay.SPLIT)) r = q.apply(r, StrategyPlay.SPLIT, random)
            assertTrue(r.hands.size in 2..4)
            assertTrue(r.hands.all { it.isSplit && it.cards.size == 2 })
        }
        val first = q.apply(round(8, 8, dealer = 6), StrategyPlay.SPLIT, Random(3))
        assertEquals(2, first.hands.size)
        assertTrue(first.hands.all { it.cards[0] == 8 })
    }

    @Test
    fun `split aces get one card unless split aces may be hit`() {
        val one = quiz(europeanRules.copy(hitSplitAces = false, resplitAces = false))
            .apply(round(11, 11, dealer = 6), StrategyPlay.SPLIT, Random(2))
        assertTrue(one.hands.all { it.outcome != null })
        val hit = quiz(europeanRules.copy(hitSplitAces = true))
            .apply(round(11, 11, dealer = 6), StrategyPlay.SPLIT, Random(2))
        assertTrue(hit.hands.any { it.outcome == null })
    }

    @Test
    fun `hit on split pair picks the next open hand`() {
        val q = quiz()
        var r = q.apply(round(8, 8, dealer = 6), StrategyPlay.SPLIT, Random(5))
        r = q.apply(r, StrategyPlay.STAND)
        if (!r.isOver) assertEquals(1, r.activeIndex)
    }

    @Test
    fun `a double that is no longer possible falls back to hit or stand`() {
        val q = quiz()
        // Hard 11 vs 6 with three cards: the chart doubles, the hand can only hit.
        val v = q.verdict(round(2, 4, 5, dealer = 6), false)
        assertEquals(StrategyPlay.DOUBLE, v.chartPlay)
        assertEquals(StrategyPlay.HIT, v.play)
        assertTrue(v.usedFallback)
    }

    @Test
    fun `encode and decode keep a round`() {
        val r = BasicStrategyRound(
            dealerUpcard = 11,
            trueCount = -1.5,
            hands = listOf(
                PlayerHand(listOf(8, 3, 11), isSplit = true, outcome = HandOutcome.DOUBLED),
                PlayerHand(listOf(8, 10), isSplit = true)
            ),
            activeIndex = 1
        )
        assertEquals(r, BasicStrategyRound.decode(r.encode()))
        assertNull(BasicStrategyRound.decode("garbage"))
    }

    @Test
    fun `chart table highlights the hand row and the dealer column`() {
        val q = quiz()
        val hard = q.chartTable(round(10, 2, dealer = 4), includeDeviations = false)
        assertEquals(3, hard.highlightColumn + 1)
        assertEquals("12", hard.section.rows[hard.highlightRow!!].handLabel)
        val pair = q.chartTable(round(8, 8, dealer = 11), includeDeviations = true)
        assertEquals("8,8", pair.section.rows[pair.highlightRow!!].handLabel)
        assertTrue(pair.supportsTrueCount)
        val soft = q.chartTable(round(11, 6, dealer = 2), includeDeviations = false)
        assertEquals("A,6", soft.section.rows[soft.highlightRow!!].handLabel)
        assertNull(q.chartTable(round(2, 3, dealer = 2), false).highlightRow)
    }

    @Test
    fun `every dealt hand has a legal correct play`() {
        val q = quiz()
        val random = Random(7)
        repeat(500) {
            val r = q.deal(random)
            assertFalse(r.isOver)
            assertNotEquals(21, r.activeHand.total)
            assertTrue(q.isLegal(r, q.correctPlay(r, true)), "$r")
            assertTrue(q.isLegal(r, q.correctPlay(r, false)), "$r")
        }
    }

    @Test
    fun `correct plays are legal in every rule set after hits`() {
        val random = Random(11)
        ruleSets.forEach { rules ->
            val q = quiz(rules)
            repeat(300) {
                var r = q.deal(random)
                var steps = 0
                while (!r.isOver && steps++ < 12) {
                    val correct = q.correctPlay(r, true)
                    assertTrue(q.isLegal(r, correct), "$rules $r $correct")
                    r = q.apply(r, correct, random)
                }
            }
        }
    }

    @Test
    fun `score tracks answers`() {
        val score = BasicStrategyScore().record(true).record(false).record(true)
        assertEquals(3, score.answered)
        assertEquals(2, score.correct)
        assertEquals(67, score.accuracyPercent)
        assertNotNull(score)
    }

    @Test
    fun `finished hands - stand finishes one, split finishes none, missed carries into split hands`() {
        val q = quiz()
        val start = round(8, 8, dealer = 6).let {
            it.copy(hands = listOf(it.hands[0].copy(missed = true)))
        }
        val afterSplit = q.apply(start, StrategyPlay.SPLIT, Random(4))
        assertTrue(q.finishedHands(start, afterSplit).isEmpty())
        assertTrue(afterSplit.hands.all { it.missed })
        val afterStand = q.apply(afterSplit, StrategyPlay.STAND)
        assertEquals(1, q.finishedHands(afterSplit, afterStand).size)
    }

    @Test
    fun `encode keeps the missed flag`() {
        val r = round(10, 6, dealer = 3).let { it.copy(hands = listOf(it.hands[0].copy(missed = true))) }
        assertEquals(r, BasicStrategyRound.decode(r.encode()))
    }
}
