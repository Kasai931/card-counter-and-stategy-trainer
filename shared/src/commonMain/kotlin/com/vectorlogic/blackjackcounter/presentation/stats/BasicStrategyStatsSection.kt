package com.vectorlogic.blackjackcounter.presentation.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.vectorlogic.blackjackcounter.domain.stats.BasicStrategyStats
import com.vectorlogic.blackjackcounter.presentation.counter.components.LabelValueRow
import com.vectorlogic.blackjackcounter.resources.*
import org.jetbrains.compose.resources.stringResource

/** The basic strategy quiz's results across sessions: accuracy over all, 1000 and 100 answers, and streaks. */
@Composable
fun BasicStrategyStatsSection(stats: BasicStrategyStats) {
    if (stats.isEmpty) {
        Text(
            stringResource(Res.string.bs_stats_none),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatRow(stringResource(Res.string.bs_stats_answers), stats.answered.toString())
        StatRow(stringResource(Res.string.bs_stats_all), percent(stats.accuracyPercent))
        StatRow(
            stringResource(Res.string.bs_stats_last, BasicStrategyStats.RECENT_LIMIT),
            percent(stats.recentAccuracyPercent(BasicStrategyStats.RECENT_LIMIT))
        )
        StatRow(
            stringResource(Res.string.bs_stats_last, BasicStrategyStats.SHORT_WINDOW),
            percent(stats.recentAccuracyPercent(BasicStrategyStats.SHORT_WINDOW))
        )
        StatRow(stringResource(Res.string.bs_stats_best_streak), stats.bestStreak.toString())
        StatRow(stringResource(Res.string.bs_stats_current_streak), stats.currentStreak.toString())
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    LabelValueRow(
        label = label,
        value = value,
        style = MaterialTheme.typography.bodyMedium,
        labelFraction = 0.7f
    )
}

@Composable
private fun percent(value: Int?): String =
    value?.let { stringResource(Res.string.stats_percent, it) } ?: "–"
