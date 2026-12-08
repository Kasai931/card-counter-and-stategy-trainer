package com.vectorlogic.blackjackcounter.presentation.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vectorlogic.blackjackcounter.presentation.counter.CounterStrategyEngine.ChartHandType
import com.vectorlogic.blackjackcounter.presentation.counter.StrategyPlay
import com.vectorlogic.blackjackcounter.presentation.counter.formatSignedCount
import com.vectorlogic.blackjackcounter.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private val HandSaver: Saver<BasicStrategyHand, Any> = listSaver(
    save = { listOf(it.firstCard.toDouble(), it.secondCard.toDouble(), it.dealerUpcard.toDouble(), it.trueCount) },
    restore = { (first, second, dealer, count) ->
        BasicStrategyHand(first.toInt(), second.toInt(), dealer.toInt(), count)
    }
)

private val ScoreSaver: Saver<BasicStrategyScore, Any> = listSaver(
    save = { listOf(it.answered, it.correct, it.streak, it.bestStreak) },
    restore = { (answered, correct, streak, best) -> BasicStrategyScore(answered, correct, streak, best) }
)

/** How long a right answer stays on screen before the next hand is dealt. */
private const val CORRECT_ADVANCE_MS = 800L

@Composable
fun BasicStrategyQuizDialog(
    quiz: BasicStrategyQuiz,
    onDismiss: () -> Unit
) {
    // Saveable so a rotation keeps the hand, the answer, the score and the setting.
    var includeDeviations by rememberSaveable { mutableStateOf(false) }
    var hand by rememberSaveable(stateSaver = HandSaver) { mutableStateOf(quiz.deal()) }
    var answerOrdinal by rememberSaveable { mutableIntStateOf(-1) }
    var score by rememberSaveable(stateSaver = ScoreSaver) { mutableStateOf(BasicStrategyScore()) }
    var ended by rememberSaveable { mutableStateOf(false) }
    // Bumped with every deal, so the auto-advance below restarts even for an identical hand.
    var handNumber by rememberSaveable { mutableIntStateOf(0) }

    val answer = StrategyPlay.entries.getOrNull(answerOrdinal)
    val correctPlay = quiz.correctPlay(hand, includeDeviations)

    fun nextHand() {
        hand = quiz.deal()
        answerOrdinal = -1
        handNumber += 1
    }

    // Continuous play: a right answer moves on by itself; a wrong one waits so the reason can be read.
    LaunchedEffect(handNumber, answerOrdinal) {
        if (answer != null && answer == correctPlay && !ended) {
            delay(CORRECT_ADVANCE_MS)
            nextHand()
        }
    }

    AlertDialog(
        // A stray tap outside shouldn't throw away a session in progress; End session and Close still work.
        onDismissRequest = { if (score.answered == 0 || ended) onDismiss() },
        title = { QuizTitle(quiz, includeDeviations) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (ended) {
                    SessionSummary(score)
                } else {
                    DeviationsToggle(
                        checked = includeDeviations,
                        onCheckedChange = { checked ->
                            includeDeviations = checked
                            // The answer can change with the setting, so start on a fresh hand.
                            nextHand()
                        }
                    )
                    ScoreLine(score)
                    HandContent(
                        quiz = quiz,
                        hand = hand,
                        includeDeviations = includeDeviations,
                        answer = answer,
                        correctPlay = correctPlay,
                        onAnswer = { play ->
                            if (answer == null) {
                                answerOrdinal = play.ordinal
                                score = score.record(play == correctPlay)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            when {
                ended -> Button(onClick = {
                    score = BasicStrategyScore()
                    ended = false
                    nextHand()
                }) { Text(stringResource(Res.string.bs_quiz_new_session)) }
                answer != null && answer != correctPlay -> Button(onClick = { nextHand() }) {
                    Text(stringResource(Res.string.bs_quiz_next_hand))
                }
                else -> {}
            }
        },
        dismissButton = {
            if (ended || score.answered == 0) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.close)) }
            } else {
                TextButton(onClick = { ended = true }) { Text(stringResource(Res.string.bs_quiz_end_session)) }
            }
        }
    )
}

@Composable
private fun QuizTitle(quiz: BasicStrategyQuiz, includeDeviations: Boolean) {
    Column {
        Text(stringResource(Res.string.bs_quiz_title))
        if (includeDeviations) {
            Text(
                text = if (quiz.usesSelectedSystem) {
                    stringResource(Res.string.bs_quiz_deviations_system, quiz.systemName)
                } else {
                    stringResource(Res.string.quiz_running_count_system, quiz.systemName)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeviationsToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(Res.string.bs_quiz_include_deviations),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ScoreLine(score: BasicStrategyScore) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            stringResource(Res.string.bs_quiz_score, score.correct, score.answered, score.accuracyPercent),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(Res.string.bs_quiz_streak, score.streak, score.bestStreak),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HandContent(
    quiz: BasicStrategyQuiz,
    hand: BasicStrategyHand,
    includeDeviations: Boolean,
    answer: StrategyPlay?,
    correctPlay: StrategyPlay,
    onAnswer: (StrategyPlay) -> Unit
) {
    val trueCount = formatSignedCount(hand.trueCount)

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
                label = stringResource(Res.string.quiz_your_hand),
                value = "${cardLabel(hand.firstCard)},${cardLabel(hand.secondCard)}",
                modifier = Modifier.weight(1f)
            )
            HandFact(
                label = stringResource(Res.string.quiz_dealer_shows),
                value = cardLabel(hand.dealerUpcard),
                modifier = Modifier.weight(1f)
            )
            if (includeDeviations) {
                HandFact(
                    label = stringResource(Res.string.quiz_true_count),
                    value = trueCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    Text(
        stringResource(Res.string.quiz_question),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        quiz.choices(hand).forEach { play ->
            PlayButton(
                play = play,
                answer = answer,
                correctPlay = correctPlay,
                onClick = { onAnswer(play) }
            )
        }
    }

    if (answer != null) {
        val isCorrect = answer == correctPlay
        Text(
            text = if (isCorrect) {
                stringResource(Res.string.quiz_correct)
            } else {
                stringResource(Res.string.quiz_wrong, stringResource(correctPlay.labelRes))
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { heading() }
        )
        if (!isCorrect) {
            Text(
                stringResource(
                    Res.string.bs_quiz_reason,
                    stringResource(correctPlay.labelRes),
                    cardLabel(hand.dealerUpcard),
                    handDescription(hand)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            if (includeDeviations && quiz.cell(hand, includeDeviations = true).isDeviation) {
                Text(
                    stringResource(
                        Res.string.bs_quiz_reason_deviation,
                        trueCount,
                        stringResource(quiz.correctPlay(hand, includeDeviations = false).labelRes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun handDescription(hand: BasicStrategyHand): String = when (hand.handType) {
    ChartHandType.HARD -> stringResource(Res.string.bs_hand_hard, hand.total)
    ChartHandType.SOFT -> stringResource(Res.string.bs_hand_soft, hand.total)
    ChartHandType.PAIR -> stringResource(Res.string.bs_hand_pair, cardLabel(hand.firstCard))
}

private fun cardLabel(card: Int): String = if (card == BasicStrategyHand.ACE) "A" else card.toString()

@Composable
private fun SessionSummary(score: BasicStrategyScore) {
    Text(
        stringResource(Res.string.bs_quiz_session_over),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() }
    )
    if (score.answered == 0) {
        Text(stringResource(Res.string.bs_quiz_no_answers), style = MaterialTheme.typography.bodyMedium)
        return
    }
    Text(
        stringResource(Res.string.bs_quiz_score, score.correct, score.answered, score.accuracyPercent),
        style = MaterialTheme.typography.bodyLarge
    )
    Text(
        stringResource(Res.string.bs_quiz_streak, score.streak, score.bestStreak),
        style = MaterialTheme.typography.bodyLarge
    )
}

@Composable
private fun HandFact(label: String, value: String, modifier: Modifier = Modifier) {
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
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Before answering every play is open; afterwards the right one is filled and a wrong pick is red. */
@Composable
private fun PlayButton(
    play: StrategyPlay,
    answer: StrategyPlay?,
    correctPlay: StrategyPlay,
    onClick: () -> Unit
) {
    val label = stringResource(play.labelRes)
    when {
        answer == null -> OutlinedButton(onClick = onClick) { Text(label) }
        play == correctPlay -> Button(onClick = {}) { Text(label) }
        play == answer -> Button(
            onClick = {},
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) { Text(label) }
        else -> OutlinedButton(onClick = {}, enabled = false) { Text(label) }
    }
}
