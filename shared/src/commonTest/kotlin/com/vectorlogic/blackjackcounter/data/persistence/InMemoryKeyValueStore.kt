package com.vectorlogic.blackjackcounter.data.persistence

/**
 * [KeyValueStore] backed by a map. Like SharedPreferences, reading a key as the wrong type
 * throws, so tests catch a key that changed type.
 */
class InMemoryKeyValueStore(initial: Map<String, Any> = emptyMap()) : KeyValueStore {
    val values: MutableMap<String, Any> = initial.toMutableMap()

    override fun contains(key: String): Boolean = key in values
    override fun getInt(key: String, default: Int): Int = values[key]?.let { it as Int } ?: default
    override fun getLong(key: String, default: Long): Long = values[key]?.let { it as Long } ?: default
    override fun getBoolean(key: String, default: Boolean): Boolean =
        values[key]?.let { it as Boolean } ?: default
    override fun getString(key: String): String? = values[key]?.let { it as String }

    override fun edit(block: KeyValueEditor.() -> Unit) {
        object : KeyValueEditor {
            override fun putInt(key: String, value: Int) { values[key] = value }
            override fun putLong(key: String, value: Long) { values[key] = value }
            override fun putBoolean(key: String, value: Boolean) { values[key] = value }
            override fun putString(key: String, value: String) { values[key] = value }
        }.block()
    }
}
