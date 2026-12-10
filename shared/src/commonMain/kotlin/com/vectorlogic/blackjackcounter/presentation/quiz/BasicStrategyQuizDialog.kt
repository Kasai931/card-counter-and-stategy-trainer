package com.vectorlogic.blackjackcounter.presentation.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vectorlogic.blackjackcounter.domain.stats.BasicStrategyStats
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine.ChartHandType
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyPlay
import com.vectorlogic.blackjackcounter.presentation.counter.components.StrategyTableLegend
import com.vectorlogic.blackjackcounter.presentation.counter.components.StrategyTableSectionCard
import com.vectorlogic.blackjackcounter.presentation.counter.formatSignedCount
import com.vectorlogic.blackjackcounter.presentation.stats.BasicStrategyStatsSection
import com.vectorlogic.blackjackcounter.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private val RoundSaver: Saver<BasicStrategyRound, Any> = Saver(
    save = { it.encode() },
    restore = { saved -> (saved as? String)?.let(BasicStrategyRound::decode) }
)

private val ScoreSaver: Saver<BasicStrategyScore, Any> = listSaver(
    save = { listOf(it.answered, it.correct) },
    restore = { (answered, correct) -> BasicStrategyScore(answered, correct) }
)

/** How long a right answer stays on screen before the hand plays on. */
private const val CORRECT_ADVANCE_MS = 800L

/** How long a finished round stays on screen before the next one is dealt. */
private const val ROUND_RESULT_MS = 1600L

/** The dialog keeps one height so nothing moves between a question and its feedback. */
private val CONTENT_HEIGHT = 600.dp

/** The plays in a fixed row, always in the same place; surrender sits below when the table offers it. */
private val MAIN_PLAYS = listOf(StrategyPlay.HIT, StrategyPlay.STAND, StrategyPlay.DOUBLE, StrategyPlay.SPLIT)

/**
 * @param stats the results across sessions, which the streak carries over from
 * @param onAnswered called with every decision's result so [stats] can keep counting
 */
@Composable
fun BasicStrategyQuizDialog(
    quiz: BasicStrategyQuiz,
    stats: BasicStrategyStats,
    onAnswered: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    // Saveable so a rotation keeps the round, the answer, the score and the setting.
    var includeDeviations by rememberSaveable { mutableStateOf(false) }
    var round by rememberSaveable(stateSaver = RoundSaver) { mutableStateOf(quiz.deal()) }
    var answerOrdinal by rememberSaveable { mutableIntStateOf(-1) }
    var score by rememberSaveable(stateSaver = ScoreSaver) { mutableStateOf(BasicStrategyScore()) }
    var ended by rememberSaveable { mutableStateOf(false) }
    // Bumped whenever the table moves on, so the timers below restart even for an identical state.
    var step by rememberSaveable { mutableIntStateOf(0) }

    val answer = StrategyPlay.entries.getOrNull(answerOrdinal)
    val verdict = if (round.isOver) null else quiz.verdict(round, includeDeviations)
    val answeredWrong = answer != null && verdict != null && answer != verdict.play

    // The table's reply to the player's play (a new card, a split hand), then the next decision or round.
    fun advance() {
        val before = round
        round = when {
            round.isOver -> quiz.deal()
            answer != null -> {
                val marked = if (answeredWrong) {
                    before.copy(hands = before.hands.mapIndexed { i, h -> if (i == before.activeIndex) h.copy(missed = true) else h })
                } else before
                quiz.apply(marked, answer).also { after ->
                    // A hand counts once it is finished, right only if every play on it was.
                    quiz.finishedHands(marked, after).forEach { hand ->
                        score = score.record(!hand.missed)
                        onAnswered(!hand.missed)
                    }
                }
            }
            else -> round
        }
        answerOrdinal = -1
        step += 1
    }

    // Continuous play: a right answer moves on by itself and so does a finished round; a wrong
    // answer waits so the reason and the table can be read.
    LaunchedEffect(step, answerOrdinal, ended) {
        if (ended) return@LaunchedEffect
        when {
            round.isOver -> {
                delay(ROUND_RESULT_MS)
                advance()
            }
            answer != null && !answeredWrong -> {
                delay(CORRECT_ADVANCE_MS)
                advance()
            }
        }
    }

    AlertDialog(
        // A stray tap outside shouldn't throw away a session in progress; End session and Close still work.
        onDismissRequest = { if (score.answered == 0 || ended) onDismiss() },
        title = { Text(stringResource(Res.string.bs_quiz_title)) },
        text = {
            Column(
                modifier = Modifier
                    .height(CONTENT_HEIGHT)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (ended) {
                    SessionSummary(score, stats)
                } else {
                    DeviationsToggle(
                        quiz = quiz,
                        checked = includeDeviations,
                        // The right answer depends on the setting, so it can't change after answering.
                        enabled = answer == null && !round.isOver,
                        onCheckedChange = { includeDeviations = it }
                    )
                    ScoreLine(score, stats)
                    HandPanel(round = round, showCount = includeDeviations)
                    Text(
                        stringResource(Res.string.quiz_question),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    PlayButtons(
                        quiz = quiz,
                        round = round,
                        answer = answer,
                        correctPlay = verdict?.play,
                        onAnswer = { play ->
                            if (answer == null && verdict != null) answerOrdinal = play.ordinal
                        }
                    )
                    if (answer != null && verdict != null) {
                        Feedback(
                            quiz = quiz,
                            round = round,
                            verdict = verdict,
                            answer = answer,
                            includeDeviations = includeDeviations
                        )
                    }
                    if (round.hands.size > 1 || round.isOver) HandsOverview(round)
                    if (answeredWrong) {
                        val table = quiz.chartTable(round, includeDeviations)
                        HorizontalDivider()
                        Text(
                            text = if (includeDeviations) {
                                stringResource(Res.string.bs_quiz_table_count, formatSignedCount(round.trueCount))
                            } else {
                                stringResource(Res.string.bs_quiz_table_basic)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        StrategyTableSectionCard(
                            section = table.section,
                            highlightRow = table.highlightRow,
                            highlightColumn = table.highlightColumn
                        )
                        StrategyTableLegend(table.section, table.supportsTrueCount)
                    }
                }
            }
        },
        // End session stays at the left and the next-step button at the right, whatever is showing.
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (ended || score.answered == 0) {
                    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.close)) }
                } else {
                    TextButton(onClick = { ended = true }) { Text(stringResource(Res.string.bs_quiz_end_session)) }
                }
                when {
                    ended -> Button(onClick = {
                        score = BasicStrategyScore()
                        ended = false
                        round = quiz.deal()
                        answerOrdinal = -1
                        step += 1
                    }) { Text(stringResource(Res.string.bs_quiz_new_session)) }
                    answeredWrong -> Button(onClick = { advance() }) {
                        Text(stringResource(Res.string.bs_quiz_continue))
                    }
                    round.isOver -> Button(onClick = { advance() }) {
                        Text(stringResource(Res.string.bs_quiz_next_hand))
                    }
                    // Invisible, but it keeps its place so the row never reflows.
                    else -> Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.alpha(0f).clearAndSetSemantics {}
                    ) { Text(stringResource(Res.string.bs_quiz_continue)) }
                }
            }
        }
    )
}

@Composable
private fun DeviationsToggle(
    quiz: BasicStrategyQuiz,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(Res.string.bs_quiz_include_deviations), style = MaterialTheme.typography.bodyLarge)
            // Always two lines, so the toggle is as tall off as on.
            Text(
                text = when {
                    !checked -> stringResource(Res.string.bs_quiz_deviations_off)
                    quiz.usesSelectedSystem -> stringResource(Res.string.bs_quiz_deviations_system, quiz.systemName)
                    else -> stringResource(Res.string.quiz_running_count_system, quiz.systemName)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun ScoreLine(score: BasicStrategyScore, stats: BasicStrategyStats) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            stringResource(Res.string.bs_quiz_score, score.correct, score.answered, score.accuracyPercent),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(Res.string.bs_quiz_streak, stats.currentStreak, stats.bestStreak),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The dealer's card, the hand being played and the count; the count's place is kept when it is off. */
@Composable
private fun HandPanel(round: BasicStrategyRound, showCount: Boolean) {
    val hand = round.activeHand
    val handLabel = if (round.hands.size > 1) {
        stringResource(Res.string.bs_quiz_hand_n_total, round.activeIndex + 1, round.hands.size, hand.total)
    } else {
        stringResource(Res.string.bs_quiz_hand_total, hand.total)
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HandFact(
                label = handLabel,
                value = cardsText(hand.cards),
                // Long hands (4+ cards) get a smaller size so they stay on one line.
                compact = hand.cards.size > 3,
                modifier = Modifier.weight(1.4f)
            )
            HandFact(
                label = stringResource(Res.string.quiz_dealer_shows),
                value = cardLabel(round.dealerUpcard),
                modifier = Modifier.weight(1f)
            )
            HandFact(
                label = stringResource(Res.string.quiz_true_count),
                value = if (showCount) formatSignedCount(round.trueCount) else "–",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Hit, stand, double and split are always there in the same places; only the playable ones are lit. */
@Composable
private fun PlayButtons(
    quiz: BasicStrategyQuiz,
    round: BasicStrategyRound,
    answer: StrategyPlay?,
    correctPlay: StrategyPlay?,
    onAnswer: (StrategyPlay) -> Unit
) {
    val legal = quiz.legalPlays(round)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Two rows of two, so the buttons stay large enough to hit.
        MAIN_PLAYS.chunked(2).forEach { rowPlays ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowPlays.forEach { play ->
                    PlayButton(
                        play = play,
                        playable = play in legal,
                        answer = answer,
                        correctPlay = correctPlay,
                        onClick = { onAnswer(play) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (quiz.surrenderOffered) {
            PlayButton(
                play = StrategyPlay.SURRENDER,
                playable = StrategyPlay.SURRENDER in legal,
                answer = answer,
                correctPlay = correctPlay,
                onClick = { onAnswer(StrategyPlay.SURRENDER) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Before answering a playable play is open; afterwards the right one is filled and a wrong pick is red. */
@Composable
private fun PlayButton(
    play: StrategyPlay,
    playable: Boolean,
    answer: StrategyPlay?,
    correctPlay: StrategyPlay?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(play.labelRes)
    val padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
    val text: @Composable () -> Unit = { Text(label, maxLines = 1, softWrap = false) }
    when {
        answer == null -> OutlinedButton(
            onClick = onClick,
            enabled = playable,
            contentPadding = padding,
            modifier = modifier,
            content = { text() }
        )
        play == correctPlay -> Button(onClick = {}, contentPadding = padding, modifier = modifier) { text() }
        play == answer -> Button(
            onClick = {},
            contentPadding = padding,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) { text() }
        else -> OutlinedButton(
            onClick = {},
            enabled = false,
            contentPadding = padding,
            modifier = modifier,
            content = { text() }
        )
    }
}

@Composable
private fun Feedback(
    quiz: BasicStrategyQuiz,
    round: BasicStrategyRound,
    verdict: QuizVerdict,
    answer: StrategyPlay,
    includeDeviations: Boolean
) {
    val isCorrect = answer == verdict.play
    Text(
        text = if (isCorrect) {
            stringResource(Res.string.quiz_correct)
        } else {
            stringResource(Res.string.quiz_wrong, stringResource(verdict.play.labelRes))
        },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { heading() }
    )
    if (isCorrect) return
    Text(
        stringResource(
            Res.string.bs_quiz_reason,
            stringResource(verdict.play.labelRes),
            cardLabel(round.dealerUpcard),
            handDescription(quiz, round)
        ),
        style = MaterialTheme.typography.bodyMedium
    )
    if (verdict.usedFallback) {
        Text(
            stringResource(
                Res.string.bs_quiz_reason_fallback,
                stringResource(verdict.chartPlay.labelRes),
                stringResource(verdict.play.labelRes)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (includeDeviations && verdict.isDeviation) {
        Text(
            stringResource(
                Res.string.bs_quiz_reason_deviation,
                formatSignedCount(round.trueCount),
                stringResource(quiz.basicPlay(round).labelRes)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Every hand of the round: its cards and total, and how it ended once it has. */
@Composable
private fun HandsOverview(round: BasicStrategyRound) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        round.hands.forEachIndexed { index, hand ->
            Text(
                text = if (hand.outcome == null) {
                    stringResource(Res.string.bs_hand_line_open, index + 1, cardsText(hand.cards), hand.total)
                } else {
                    stringResource(
                        Res.string.bs_hand_line_done,
                        index + 1,
                        cardsText(hand.cards),
                        hand.total,
                        outcomeText(hand.outcome)
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (index == round.activeIndex && !round.isOver) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (index == round.activeIndex && !round.isOver) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun outcomeText(outcome: HandOutcome): String = stringResource(
    when (outcome) {
        HandOutcome.STAND -> Res.string.bs_outcome_stand
        HandOutcome.DOUBLED -> Res.string.bs_outcome_doubled
        HandOutcome.BUST -> Res.string.bs_outcome_bust
        HandOutcome.TWENTY_ONE -> Res.string.bs_outcome_twenty_one
        HandOutcome.SURRENDERED -> Res.string.bs_outcome_surrendered
    }
)

/** The hand as the chart reads it: a pair while it can still split, otherwise its hard or soft total. */
@Composable
private fun handDescription(quiz: BasicStrategyQuiz, round: BasicStrategyRound): String {
    val position = quiz.chartPosition(round)
    return when (position.handType) {
        ChartHandType.HARD -> stringResource(Res.string.bs_hand_hard, position.handValue)
        ChartHandType.SOFT -> stringResource(Res.string.bs_hand_soft, round.activeHand.total)
        ChartHandType.PAIR -> stringResource(Res.string.bs_hand_pair, cardLabel(position.handValue))
    }
}

private fun cardsText(cards: List<Int>): String = cards.joinToString(",") { cardLabel(it) }

private fun cardLabel(card: Int): String = if (card == PlayerHand.ACE) "A" else card.toString()

@Composable
private fun SessionSummary(score: BasicStrategyScore, stats: BasicStrategyStats) {
    Text(
        stringResource(Res.string.bs_quiz_session_over),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() }
    )
    if (score.answered == 0) {
        Text(stringResource(Res.string.bs_quiz_no_answers), style = MaterialTheme.typography.bodyMedium)
    } else {
        Text(
            stringResource(Res.string.bs_quiz_score, score.correct, score.answered, score.accuracyPercent),
            style = MaterialTheme.typography.bodyLarge
        )
    }
    HorizontalDivider()
    Text(
        stringResource(Res.string.bs_stats_heading),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
    BasicStrategyStatsSection(stats)
}

@Composable
private fun HandFact(label: String, value: String, modifier: Modifier = Modifier, compact: Boolean = false) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            value,
            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
