package com.vectorlogic.blackjackcounter.data.persistence

import com.vectorlogic.blackjackcounter.domain.persistence.PracticeStatsStore
import com.vectorlogic.blackjackcounter.domain.stats.PracticeHistory
import com.vectorlogic.blackjackcounter.domain.stats.PracticeHistoryCodec

/** Practice history in its own store, so resetting or losing the shoe never touches it. */
class KeyValuePracticeStatsStore(private val store: KeyValueStore) : PracticeStatsStore {

    override fun load(): PracticeHistory = PracticeHistory(
        drills = PracticeHistoryCodec.decodeDrills(store.getString(KEY_DRILLS).orEmpty()),
        quizzes = PracticeHistoryCodec.decodeQuizzes(store.getString(KEY_QUIZZES).orEmpty()),
        basicStrategy = PracticeHistoryCodec.decodeBasicStrategy(store.getString(KEY_BASIC_STRATEGY).orEmpty())
    )

    override fun save(history: PracticeHistory) {
        store.edit {
            putString(KEY_DRILLS, PracticeHistoryCodec.encodeDrills(history.drills))
            putString(KEY_QUIZZES, PracticeHistoryCodec.encodeQuizzes(history.quizzes))
            putString(KEY_BASIC_STRATEGY, PracticeHistoryCodec.encodeBasicStrategy(history.basicStrategy))
        }
    }

    companion object {
        /** Name of the store (Android preferences file, desktop properties file). */
        const val STORE_NAME = "practice_stats"

        // The version is in the key: a new format gets new keys and leaves old data unread.
        private const val KEY_DRILLS = "drills_v1"
        private const val KEY_QUIZZES = "quizzes_v1"
        private const val KEY_BASIC_STRATEGY = "basic_strategy_v1"
    }
}
