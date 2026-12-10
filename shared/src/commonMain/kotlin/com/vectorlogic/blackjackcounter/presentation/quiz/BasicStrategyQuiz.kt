package com.vectorlogic.blackjackcounter.presentation.quiz

import com.vectorlogic.blackjackcounter.domain.model.CounterCalculations
import com.vectorlogic.blackjackcounter.domain.model.CounterSessionState
import com.vectorlogic.blackjackcounter.domain.model.SurrenderRule
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine.ChartHandType
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyPlay
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyTableSection
import kotlin.math.roundToInt
import kotlin.random.Random

/** How a finished player hand ended. */
enum class HandOutcome { STAND, DOUBLED, BUST, TWENTY_ONE, SURRENDERED }

/**
 * One player hand. Cards are chart values (2-10, 11 = ace; every ten-valued card is 10).
 * [outcome] is null while the hand still needs a decision.
 */
data class PlayerHand(
    val cards: List<Int>,
    val isSplit: Boolean = false,
    val isSplitAces: Boolean = false,
    val outcome: HandOutcome? = null,
    /** Whether any play on this hand (or on the hand it was split from) was wrong. */
    val missed: Boolean = false
) {
    /** The best total: aces count 11 while that doesn't bust. */
    val total: Int get() = valueOf(cards).first
    val isSoft: Boolean get() = valueOf(cards).second
    val isPair: Boolean get() = cards.size == 2 && cards[0] == cards[1]

    companion object {
        const val ACE = 11

        /** The best total of [cards] and whether an ace is still counted as 11. */
        fun valueOf(cards: List<Int>): Pair<Int, Boolean> {
            var total = cards.sum()
            var softAces = cards.count { it == ACE }
            while (total > 21 && softAces > 0) {
                total -= 10
                softAces -= 1
            }
            return total to (softAces > 0)
        }
    }
}

/**
 * One round at the table: the dealer's upcard, the player's hands (one, or more after splits) and
 * which hand is up. [trueCount] is the count shown when deviations are included.
 */
data class BasicStrategyRound(
    val dealerUpcard: Int,
    val trueCount: Double,
    val hands: List<PlayerHand>,
    val activeIndex: Int = 0
) {
    val isOver: Boolean get() = hands.all { it.outcome != null }
    val activeHand: PlayerHand get() = hands[activeIndex.coerceIn(hands.indices)]

    /** Plain text for saving the round across rotation: dealer;count;active;hand|hand... */
    fun encode(): String {
        val handText = hands.joinToString("|") { hand ->
            listOf(
                hand.cards.joinToString(","),
                if (hand.isSplit) "1" else "0",
                if (hand.isSplitAces) "1" else "0",
                hand.outcome?.name.orEmpty(),
                if (hand.missed) "1" else "0"
            ).joinToString(":")
        }
        return "$dealerUpcard;$trueCount;$activeIndex;$handText"
    }

    companion object {
        fun decode(text: String): BasicStrategyRound? = runCatching {
            val (dealer, count, active, handText) = text.split(";", limit = 4)
            BasicStrategyRound(
                dealerUpcard = dealer.toInt(),
                trueCount = count.toDouble(),
                activeIndex = active.toInt(),
                hands = handText.split("|").map { part ->
                    val (cards, split, aces, outcome, missed) = part.split(":")
                    PlayerHand(
                        cards = cards.split(",").map { it.toInt() },
                        isSplit = split == "1",
                        isSplitAces = aces == "1",
                        outcome = outcome.takeIf { it.isNotEmpty() }?.let { HandOutcome.valueOf(it) },
                        missed = missed == "1"
                    )
                }
            )
        }.getOrNull()
    }
}

/**
 * The right play for the active hand. [play] is what to do under the table rules and the hand's
 * state; [chartPlay] is what the chart cell asks for, which differs when that isn't possible
 * (a double after a third card becomes a hit). [isDeviation] is whether the count changed the play.
 */
data class QuizVerdict(
    val play: StrategyPlay,
    val chartPlay: StrategyPlay,
    val isDeviation: Boolean
) {
    val usedFallback: Boolean get() = chartPlay != play
}

/** Where the chart puts a hand: the table section, and the hand's row label. */
data class ChartPosition(val handType: ChartHandType, val handValue: Int)

/**
 * The one chart table a hand is read from, for the count the quiz uses. [highlightRow] is null for
 * hands the table has no row for (a hard total of 7 or less is always a hit).
 */
data class QuizChartTable(
    val section: StrategyTableSection,
    val supportsTrueCount: Boolean,
    val highlightRow: Int?,
    val highlightColumn: Int
)

/** A running tally of one quiz session. */
data class BasicStrategyScore(
    val answered: Int = 0,
    val correct: Int = 0
) {
    /** Share of answers right, 0-100, rounded; 0 before the first answer. */
    val accuracyPercent: Int
        get() = if (answered == 0) 0 else (correct * 100.0 / answered).roundToInt()

    fun record(isCorrect: Boolean): BasicStrategyScore =
        BasicStrategyScore(answered = answered + 1, correct = correct + if (isCorrect) 1 else 0)
}

/**
 * A basic strategy quiz for one set of table rules. Every answer comes from the Strategy Chart's
 * engine, so the quiz follows the same rules as the chart. With deviations included, the round's
 * true count also applies the chart's count indices.
 *
 * Rounds play like the table: a hit deals another card, a double takes one card and stands, a
 * split makes a new hand (up to the table's limit), and the double, split, resplit and surrender
 * rules decide which plays are open.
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

    val surrenderOffered: Boolean = rules.surrenderRule != SurrenderRule.NONE

    /** Whether the plays [legalPlays] lists include [play] for the active hand. */
    fun isLegal(round: BasicStrategyRound, play: StrategyPlay): Boolean = play in legalPlays(round)

    /** The plays the table allows on the active hand right now. */
    fun legalPlays(round: BasicStrategyRound): List<StrategyPlay> {
        if (round.isOver) return emptyList()
        val hand = round.activeHand
        return StrategyPlay.entries.filter { play ->
            when (play) {
                StrategyPlay.HIT, StrategyPlay.STAND -> true
                StrategyPlay.DOUBLE -> canDouble(hand)
                StrategyPlay.SPLIT -> canSplit(round, hand)
                StrategyPlay.SURRENDER -> surrenderOffered && hand.cards.size == 2 && !hand.isSplit
            }
        }
    }

    private fun canDouble(hand: PlayerHand): Boolean {
        if (hand.cards.size != 2) return false
        if (hand.isSplit && !rules.doubleAfterSplit) return false
        val type = if (hand.isSoft) ChartHandType.SOFT else ChartHandType.HARD
        val value = if (hand.isSoft) hand.total - PlayerHand.ACE else hand.total
        return CounterStrategyEngine.isDoubleAllowed(rules, type, value)
    }

    private fun canSplit(round: BasicStrategyRound, hand: PlayerHand): Boolean {
        if (!hand.isPair || round.hands.size >= rules.maxSplitHands) return false
        return hand.cards[0] != PlayerHand.ACE || !hand.isSplitAces || rules.resplitAces
    }

    /** The chart cell this hand is read from: a pair table row only while it can still split. */
    fun chartPosition(round: BasicStrategyRound): ChartPosition {
        val hand = round.activeHand
        return when {
            canSplit(round, hand) -> ChartPosition(ChartHandType.PAIR, hand.cards[0])
            hand.isSoft -> ChartPosition(ChartHandType.SOFT, hand.total - PlayerHand.ACE)
            else -> ChartPosition(ChartHandType.HARD, hand.total)
        }
    }

    /** The right play for the active hand, with the count's indices when [includeDeviations]. */
    fun verdict(round: BasicStrategyRound, includeDeviations: Boolean): QuizVerdict {
        val position = chartPosition(round)
        val cell = CounterStrategyEngine.cellForHand(
            state = state,
            handType = position.handType,
            handValue = position.handValue,
            dealerUpcard = round.dealerUpcard,
            decisionTrueCount = if (includeDeviations) round.trueCount else null,
            trueCountScale = trueCountScale
        )
        return QuizVerdict(
            play = resolve(round, cell.action),
            chartPlay = StrategyPlay.fromAction(cell.action),
            isDeviation = cell.isDeviation
        )
    }

    fun correctPlay(round: BasicStrategyRound, includeDeviations: Boolean): StrategyPlay =
        verdict(round, includeDeviations).play

    /** The play without any count, for explaining what a deviation changed. */
    fun basicPlay(round: BasicStrategyRound): StrategyPlay = verdict(round, includeDeviations = false).play

    /**
     * Turns a chart action into a play that is open on this hand: "D" doubles if it can and
     * otherwise hits, "Ds" otherwise stands, "Rh"/"Rs"/"Rp" surrender if offered, otherwise
     * hit, stand or split.
     */
    private fun resolve(round: BasicStrategyRound, action: String): StrategyPlay {
        val legal = legalPlays(round)
        return when {
            action.startsWith("D") ->
                if (StrategyPlay.DOUBLE in legal) StrategyPlay.DOUBLE
                else if (action == "Ds") StrategyPlay.STAND else StrategyPlay.HIT
            action.startsWith("R") -> when {
                StrategyPlay.SURRENDER in legal -> StrategyPlay.SURRENDER
                action == "Rs" -> StrategyPlay.STAND
                action == "Rp" && StrategyPlay.SPLIT in legal -> StrategyPlay.SPLIT
                else -> StrategyPlay.HIT
            }
            else -> StrategyPlay.fromAction(action)
        }
    }

    /**
     * The table the active hand is on, as the Strategy Chart shows it: hard, soft or pairs. Without
     * deviations that is plain basic strategy (the count plays no part); with them, the table for
     * the round's true count.
     */
    fun chartTable(round: BasicStrategyRound, includeDeviations: Boolean): QuizChartTable {
        val model = CounterStrategyEngine.buildStrategyChartModel(
            state = state,
            trueCount = round.trueCount,
            supportsTrueCount = includeDeviations,
            decisionTrueCount = round.trueCount,
            trueCountScale = trueCountScale
        )
        val position = chartPosition(round)
        val section = model.sections[
            when (position.handType) {
                ChartHandType.HARD -> 0
                ChartHandType.SOFT -> 1
                ChartHandType.PAIR -> 2
            }
        ]
        val labels = when (position.handType) {
            ChartHandType.HARD -> when {
                position.handValue >= 18 -> listOf("18+")
                position.handValue == 17 -> listOf("17+", "17")
                else -> listOf(position.handValue.toString())
            }
            ChartHandType.SOFT -> listOf("A,${position.handValue}")
            ChartHandType.PAIR -> listOf(if (position.handValue == PlayerHand.ACE) "A,A" else "${position.handValue},${position.handValue}")
        }
        val row = labels.firstNotNullOfOrNull { label -> section.rows.indexOfFirst { it.handLabel == label }.takeIf { it >= 0 } }
        return QuizChartTable(
            section = section,
            supportsTrueCount = includeDeviations,
            highlightRow = row,
            highlightColumn = round.dealerUpcard - 2
        )
    }

    /** Deals a new round: a random two-card hand (never a blackjack) against a random upcard. */
    fun deal(random: Random = Random.Default): BasicStrategyRound {
        val (first, second) = when (random.nextInt(3)) {
            0 -> {
                // Two different non-ace cards; hard 4 and 20 only come as pairs.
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
                if (random.nextBoolean()) PlayerHand.ACE to other else other to PlayerHand.ACE
            }
            else -> random.nextInt(2, PlayerHand.ACE + 1).let { it to it }
        }
        return BasicStrategyRound(
            dealerUpcard = random.nextInt(2, PlayerHand.ACE + 1),
            trueCount = randomTrueCount(random),
            hands = listOf(PlayerHand(cards = listOf(first, second)))
        )
    }

    /**
     * Plays [play] on the active hand like the table would and moves on to the next hand that
     * needs a decision. A play the table doesn't allow leaves the round unchanged.
     */
    fun apply(round: BasicStrategyRound, play: StrategyPlay, random: Random = Random.Default): BasicStrategyRound {
        if (!isLegal(round, play)) return round
        val hand = round.activeHand
        val hands = round.hands.toMutableList()
        when (play) {
            StrategyPlay.HIT -> hands[round.activeIndex] = hand.withCard(drawCard(random)).settled()
            StrategyPlay.STAND -> hands[round.activeIndex] = hand.copy(outcome = HandOutcome.STAND)
            StrategyPlay.DOUBLE -> hands[round.activeIndex] =
                hand.withCard(drawCard(random)).copy(outcome = HandOutcome.DOUBLED)
            StrategyPlay.SURRENDER -> hands[round.activeIndex] = hand.copy(outcome = HandOutcome.SURRENDERED)
            StrategyPlay.SPLIT -> {
                val card = hand.cards[0]
                val splitAces = card == PlayerHand.ACE
                val parts = List(2) {
                    PlayerHand(
                        cards = listOf(card, drawCard(random)),
                        isSplit = true,
                        isSplitAces = splitAces,
                        missed = hand.missed
                    ).afterSplit(rules.hitSplitAces)
                }
                hands.removeAt(round.activeIndex)
                hands.addAll(round.activeIndex, parts)
            }
        }
        val next = hands.indexOfFirst { it.outcome == null }
        return round.copy(hands = hands, activeIndex = if (next >= 0) next else round.activeIndex)
    }

    /**
     * The hands that [play] finished, given the round before and after it: a hand counts as right
     * only if every play on it was. A split finishes nothing unless split aces take one card.
     */
    fun finishedHands(before: BasicStrategyRound, after: BasicStrategyRound): List<PlayerHand> {
        val from = before.activeIndex
        return if (after.hands.size > before.hands.size) {
            after.hands.subList(from, from + 2).filter { it.outcome != null }
        } else {
            listOfNotNull(after.hands.getOrNull(from)?.takeIf { it.outcome != null && before.hands[from].outcome == null })
        }
    }

    private fun PlayerHand.withCard(card: Int) = copy(cards = cards + card)

    /** Busts and 21s end the hand by themselves. */
    private fun PlayerHand.settled(): PlayerHand = when {
        total > 21 -> copy(outcome = HandOutcome.BUST)
        total == 21 -> copy(outcome = HandOutcome.TWENTY_ONE)
        else -> this
    }

    /** Split aces get one card each unless the table lets you hit them. */
    private fun PlayerHand.afterSplit(hitSplitAces: Boolean): PlayerHand = when {
        isSplitAces && !hitSplitAces -> copy(outcome = if (total == 21) HandOutcome.TWENTY_ONE else HandOutcome.STAND)
        else -> settled()
    }

    /** A random card by its chance in a shoe: a ten-valued card is four times as likely as a 2. */
    private fun drawCard(random: Random): Int = when (val rank = random.nextInt(13)) {
        in 0..7 -> rank + 2
        in 8..11 -> 10
        else -> PlayerHand.ACE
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
