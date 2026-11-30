package com.vectorlogic.blackjackcounter.data.persistence

import com.vectorlogic.blackjackcounter.data.counting.CountingSystemsCatalog
import com.vectorlogic.blackjackcounter.domain.model.BlackjackPayoutRule
import com.vectorlogic.blackjackcounter.domain.model.CardRank
import com.vectorlogic.blackjackcounter.domain.model.CounterSessionState
import com.vectorlogic.blackjackcounter.domain.model.DealerPeekRule
import com.vectorlogic.blackjackcounter.domain.model.DealerSoft17Rule
import com.vectorlogic.blackjackcounter.domain.model.DoubleDownRule
import com.vectorlogic.blackjackcounter.domain.model.SeenCard
import com.vectorlogic.blackjackcounter.domain.model.SurrenderRule
import com.vectorlogic.blackjackcounter.domain.model.TableRules
import com.vectorlogic.blackjackcounter.domain.persistence.SessionPersister

/** The saved shoe: counting system, count, cards seen and table rules. */
class KeyValueSessionPersister(private val store: KeyValueStore) : SessionPersister {

    override fun load(): CounterSessionState? {
        if (!store.contains(KEY_SCHEMA_VERSION)) return null
        if (store.getInt(KEY_SCHEMA_VERSION, 0) != SCHEMA_VERSION) return null

        val systemId = store.getString(KEY_SYSTEM_ID) ?: return null
        val system = CountingSystemsCatalog.systemsById[systemId] ?: return null

        val totalDecks = store.getInt(KEY_TOTAL_DECKS, -1).takeIf { it in 1..8 } ?: return null
        val decksRemaining = readDouble(KEY_DECKS_REMAINING) ?: return null
        val runningCount = readDouble(KEY_RUNNING_COUNT) ?: return null
        val acesSeen = store.getInt(KEY_ACES_SEEN, 0).coerceAtLeast(0)

        val seenRanks = store.getString(KEY_SEEN_RANKS)
            .orEmpty()
            .split(',')
            .filter { it.isNotBlank() }
            .mapNotNull { token -> token.toIntOrNull()?.let { CardRank.entries.getOrNull(it) } }

        // Older saves have no per-card penetration; treat each card as one card's worth.
        val decksAdvanced = store.getString(KEY_SEEN_DECKS_ADVANCED)
            .orEmpty()
            .split(',')
            .filter { it.isNotBlank() }
            .map { token -> token.toDoubleOrNull()?.coerceAtLeast(0.0) }
            .takeIf { values -> values.size == seenRanks.size && values.all { it != null } }

        val shouldTrackAces = system.recommendsAceSideCount()
        val seenCards = seenRanks.mapIndexed { i, rank ->
            SeenCard(
                rank = rank,
                deltaApplied = system.getTagValue(rank),
                countedAce = shouldTrackAces && rank == CardRank.ACE,
                decksAdvanced = decksAdvanced?.get(i) ?: SeenCard.DECKS_PER_CARD
            )
        }

        return CounterSessionState(
            runningCount = runningCount,
            totalDecks = totalDecks,
            decksRemaining = decksRemaining,
            acesSeen = acesSeen,
            selectedCountingSystemId = systemId,
            seenCards = seenCards,
            tableRules = readTableRules()
        )
    }

    override fun save(state: CounterSessionState) {
        store.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_SYSTEM_ID, state.selectedCountingSystemId)
            putInt(KEY_TOTAL_DECKS, state.totalDecks)
            putLong(KEY_DECKS_REMAINING, state.decksRemaining.toRawBits())
            putLong(KEY_RUNNING_COUNT, state.runningCount.toRawBits())
            putInt(KEY_ACES_SEEN, state.acesSeen)
            putString(
                KEY_SEEN_RANKS,
                state.seenCards.joinToString(",") { it.rank.ordinal.toString() }
            )
            putString(
                KEY_SEEN_DECKS_ADVANCED,
                state.seenCards.joinToString(",") { it.decksAdvanced.toString() }
            )
            writeTableRules(this, state.tableRules)
        }
    }

    private fun readDouble(key: String): Double? {
        if (!store.contains(key)) return null
        return Double.fromBits(store.getLong(key, 0L))
    }

    private fun readTableRules(): TableRules {
        val defaults = TableRules()
        return TableRules(
            dealerSoft17Rule = readEnum(KEY_S17, defaults.dealerSoft17Rule),
            dealerPeekRule = readEnum(KEY_PEEK, defaults.dealerPeekRule),
            blackjackPayoutRule = readEnum(KEY_PAYOUT, defaults.blackjackPayoutRule),
            doubleDownRule = readEnum(KEY_DOUBLE, defaults.doubleDownRule),
            doubleAfterSplit = store.getBoolean(KEY_DAS, defaults.doubleAfterSplit),
            surrenderRule = readEnum(KEY_SURRENDER, defaults.surrenderRule),
            resplitAces = store.getBoolean(KEY_RESPLIT_ACES, defaults.resplitAces),
            hitSplitAces = store.getBoolean(KEY_HIT_SPLIT_ACES, defaults.hitSplitAces),
            maxSplitHands = store.getInt(KEY_MAX_SPLIT, defaults.maxSplitHands).coerceIn(2, 6),
            sixCardCharlieAutoWin = store.getBoolean(KEY_CHARLIE, defaults.sixCardCharlieAutoWin)
        )
    }

    private fun writeTableRules(editor: KeyValueEditor, rules: TableRules) {
        editor.putString(KEY_S17, rules.dealerSoft17Rule.name)
        editor.putString(KEY_PEEK, rules.dealerPeekRule.name)
        editor.putString(KEY_PAYOUT, rules.blackjackPayoutRule.name)
        editor.putString(KEY_DOUBLE, rules.doubleDownRule.name)
        editor.putBoolean(KEY_DAS, rules.doubleAfterSplit)
        editor.putString(KEY_SURRENDER, rules.surrenderRule.name)
        editor.putBoolean(KEY_RESPLIT_ACES, rules.resplitAces)
        editor.putBoolean(KEY_HIT_SPLIT_ACES, rules.hitSplitAces)
        editor.putInt(KEY_MAX_SPLIT, rules.maxSplitHands)
        editor.putBoolean(KEY_CHARLIE, rules.sixCardCharlieAutoWin)
    }

    private inline fun <reified E : Enum<E>> readEnum(key: String, default: E): E {
        val name = store.getString(key) ?: return default
        return runCatching { enumValueOf<E>(name) }.getOrDefault(default)
    }

    companion object {
        /** Name of the store (Android preferences file, desktop properties file). */
        const val STORE_NAME = "counter_session"
        private const val SCHEMA_VERSION = 1

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_SYSTEM_ID = "system_id"
        private const val KEY_TOTAL_DECKS = "total_decks"
        private const val KEY_DECKS_REMAINING = "decks_remaining_bits"
        private const val KEY_RUNNING_COUNT = "running_count_bits"
        private const val KEY_ACES_SEEN = "aces_seen"
        private const val KEY_SEEN_RANKS = "seen_ranks_csv"
        private const val KEY_SEEN_DECKS_ADVANCED = "seen_decks_advanced_csv"

        private const val KEY_S17 = "rule_s17"
        private const val KEY_PEEK = "rule_peek"
        private const val KEY_PAYOUT = "rule_payout"
        private const val KEY_DOUBLE = "rule_double"
        private const val KEY_DAS = "rule_das"
        private const val KEY_SURRENDER = "rule_surrender"
        private const val KEY_RESPLIT_ACES = "rule_resplit_aces"
        private const val KEY_HIT_SPLIT_ACES = "rule_hit_split_aces"
        private const val KEY_MAX_SPLIT = "rule_max_split"
        private const val KEY_CHARLIE = "rule_charlie"
    }
}
