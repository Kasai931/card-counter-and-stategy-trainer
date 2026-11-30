package com.vectorlogic.blackjackcounter.desktop

import com.vectorlogic.blackjackcounter.data.counting.HiLoCountingSystem
import com.vectorlogic.blackjackcounter.data.persistence.KeyValuePracticeStatsStore
import com.vectorlogic.blackjackcounter.data.persistence.KeyValueSessionPersister
import com.vectorlogic.blackjackcounter.domain.model.CardRank
import com.vectorlogic.blackjackcounter.domain.model.CounterSessionState
import com.vectorlogic.blackjackcounter.domain.model.SeenCard
import com.vectorlogic.blackjackcounter.domain.model.SurrenderRule
import com.vectorlogic.blackjackcounter.domain.model.TableRules
import com.vectorlogic.blackjackcounter.domain.stats.PracticeHistory
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PropertiesKeyValueStoreTest {
    private val dir: Path = Files.createTempDirectory("counting-edge-test")

    @AfterTest
    fun cleanUp() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun `a session saved to disk loads in a new launch`() {
        val file = dir.resolve("nested/counter_session.properties")
        val state = CounterSessionState(
            runningCount = 2.0,
            totalDecks = 2,
            decksRemaining = 2.0 - 2 * SeenCard.DECKS_PER_CARD,
            seenCards = listOf(CardRank.FOUR, CardRank.SIX).map {
                SeenCard(it, HiLoCountingSystem.getTagValue(it), countedAce = false)
            },
            tableRules = TableRules(surrenderRule = SurrenderRule.LATE, maxSplitHands = 3)
        )

        KeyValueSessionPersister(PropertiesKeyValueStore(file)).save(state)

        assertEquals(state, KeyValueSessionPersister(PropertiesKeyValueStore(file)).load())
        // Only the saved file is left behind, no temporary files.
        assertEquals(listOf(file), file.parent.listDirectoryEntries())
    }

    @Test
    fun `practice history saved to disk loads in a new launch`() {
        val file = dir.resolve("practice_stats.properties")
        KeyValuePracticeStatsStore(PropertiesKeyValueStore(file)).save(PracticeHistory())

        assertEquals(PracticeHistory(), KeyValuePracticeStatsStore(PropertiesKeyValueStore(file)).load())
    }

    @Test
    fun `a missing or damaged file means no saved session`() {
        assertNull(KeyValueSessionPersister(PropertiesKeyValueStore(dir.resolve("missing.properties"))).load())

        val damaged = dir.resolve("damaged.properties").apply { writeText("schema_version=\\u12") }
        assertNull(KeyValueSessionPersister(PropertiesKeyValueStore(damaged)).load())
    }
}
