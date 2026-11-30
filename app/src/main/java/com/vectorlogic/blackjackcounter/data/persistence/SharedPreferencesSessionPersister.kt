package com.vectorlogic.blackjackcounter.data.persistence

import android.content.Context
import com.vectorlogic.blackjackcounter.domain.persistence.SessionPersister

/** The saved shoe in the "counter_session" preferences file; the format lives in [KeyValueSessionPersister]. */
class SharedPreferencesSessionPersister(context: Context) : SessionPersister by KeyValueSessionPersister(
    SharedPreferencesKeyValueStore(
        context.applicationContext.getSharedPreferences(KeyValueSessionPersister.STORE_NAME, Context.MODE_PRIVATE)
    )
)
