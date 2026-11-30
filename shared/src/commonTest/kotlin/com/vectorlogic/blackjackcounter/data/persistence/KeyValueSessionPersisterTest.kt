package com.vectorlogic.blackjackcounter.data.persistence

import com.vectorlogic.blackjackcounter.data.counting.ZenCountSystem
import com.vectorlogic.blackjackcounter.domain.model.CardRank
import com.vectorlogic.blackjackcounter.domain.model.CounterSessionState
import com.vectorlogic.blackjackcounter.domain.model.CountingSystemId
import com.vectorlogic.blackjackcounter.domain.model.DealerSoft17Rule
import com.vectorlogic.blackjackcounter.domain.model.SeenCard
import com.vectorlogic.blackjackcounter.domain.model.SurrenderRule
import com.vectorlogic.blackjackcounter.domain.model.TableRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyValueSessionPersisterTest {

    @Test
    fun `a saved session loads back unchanged`() {
        val state = CounterSessionState(
            runningCount = -3.0,
            totalDecks = 6,
            decksRemaining = 6.0 - 2 * SeenCard.DECKS_PER_CARD,
            acesSeen = 0,
            selectedCountingSystemId = CountingSystemId.ZEN_COUNT,
            seenCards = listOf(CardRank.TEN, CardRank.FIVE).map { rank ->
                SeenCard(rank, ZenCountSystem.getTagValue(rank), countedAce = false)
            },
            tableRules = TableRules(dealerSoft17Rule = DealerSoft17Rule.HIT, surrenderRule = SurrenderRule.LATE)
        )
        val persister = KeyValueSessionPersister(InMemoryKeyValueStore())

        persister.save(state)

        assertEquals(state, persister.load())
    }

    @Test
    fun `an empty store has no session`() {
        assertNull(KeyValueSessionPersister(InMemoryKeyValueStore()).load())
    }

    // The Android app has stored sessions under these keys and types since schema version 1.
    // Changing either would lose every user's saved shoe on update.
    @Test
    fun `the stored keys and types match the Android format`() {
        val store = InMemoryKeyValueStore()
        KeyValueSessionPersister(store).save(CounterSessionState())

        assertEquals(
            mapOf(
                "schema_version" to Int::class,
                "system_id" to String::class,
                "total_decks" to Int::class,
                "decks_remaining_bits" to Long::class,
                "running_count_bits" to Long::class,
                "aces_seen" to Int::class,
                "seen_ranks_csv" to String::class,
                "seen_decks_advanced_csv" to String::class,
                "rule_s17" to String::class,
                "rule_peek" to String::class,
                "rule_payout" to String::class,
                "rule_double" to String::class,
                "rule_das" to Boolean::class,
                "rule_surrender" to String::class,
                "rule_resplit_aces" to Boolean::class,
                "rule_hit_split_aces" to Boolean::class,
                "rule_max_split" to Int::class,
                "rule_charlie" to Boolean::class
            ),
            store.values.mapValues { (_, value) -> value::class }
        )
        assertEquals(6.0.toRawBits(), store.values["decks_remaining_bits"])
    }

    @Test
    fun `a session saved by an older version without per-card penetration still loads`() {
        val store = InMemoryKeyValueStore(
            mapOf(
                "schema_version" to 1,
                "system_id" to CountingSystemId.HI_LO,
                "total_decks" to 2,
                "decks_remaining_bits" to 1.5.toRawBits(),
                "running_count_bits" to 2.0.toRawBits(),
                "seen_ranks_csv" to "${CardRank.TWO.ordinal},${CardRank.THREE.ordinal}"
            )
        )

        val loaded = KeyValueSessionPersister(store).load()!!

        assertEquals(2.0, loaded.runningCount)
        assertEquals(1.5, loaded.decksRemaining)
        assertEquals(listOf(CardRank.TWO, CardRank.THREE), loaded.seenCards.map { it.rank })
        assertEquals(listOf(SeenCard.DECKS_PER_CARD, SeenCard.DECKS_PER_CARD), loaded.seenCards.map { it.decksAdvanced })
        assertEquals(TableRules(), loaded.tableRules)
    }
}
