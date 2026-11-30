package com.vectorlogic.blackjackcounter.data.persistence

/**
 * The typed key/value storage the saved session and practice history are written to:
 * SharedPreferences on Android, a properties file on desktop. Keeping the format logic in
 * [KeyValueSessionPersister] and [KeyValuePracticeStatsStore] means both apps read and write
 * the same keys with the same validation.
 */
interface KeyValueStore {
    fun contains(key: String): Boolean
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getString(key: String): String?

    /** Applies every write in [block] together. */
    fun edit(block: KeyValueEditor.() -> Unit)
}

interface KeyValueEditor {
    fun putInt(key: String, value: Int)
    fun putLong(key: String, value: Long)
    fun putBoolean(key: String, value: Boolean)
    fun putString(key: String, value: String)
}
