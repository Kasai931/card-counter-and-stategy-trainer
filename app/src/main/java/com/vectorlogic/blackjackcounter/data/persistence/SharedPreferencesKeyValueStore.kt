package com.vectorlogic.blackjackcounter.data.persistence

import android.content.SharedPreferences
import androidx.core.content.edit

/** [KeyValueStore] over one SharedPreferences file. */
class SharedPreferencesKeyValueStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun contains(key: String): Boolean = prefs.contains(key)
    override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun edit(block: KeyValueEditor.() -> Unit) {
        prefs.edit {
            val editor = this
            object : KeyValueEditor {
                override fun putInt(key: String, value: Int) { editor.putInt(key, value) }
                override fun putLong(key: String, value: Long) { editor.putLong(key, value) }
                override fun putBoolean(key: String, value: Boolean) { editor.putBoolean(key, value) }
                override fun putString(key: String, value: String) { editor.putString(key, value) }
            }.block()
        }
    }
}
