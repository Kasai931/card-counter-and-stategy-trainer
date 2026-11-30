package com.vectorlogic.blackjackcounter.data.persistence

import android.content.Context
import com.vectorlogic.blackjackcounter.domain.persistence.PracticeStatsStore

/** Practice history in the "practice_stats" preferences file; the format lives in [KeyValuePracticeStatsStore]. */
class SharedPreferencesPracticeStatsStore(context: Context) : PracticeStatsStore by KeyValuePracticeStatsStore(
    SharedPreferencesKeyValueStore(
        context.applicationContext.getSharedPreferences(KeyValuePracticeStatsStore.STORE_NAME, Context.MODE_PRIVATE)
    )
)
