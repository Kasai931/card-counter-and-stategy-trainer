package com.vectorlogic.blackjackcounter.desktop

import com.vectorlogic.blackjackcounter.data.persistence.KeyValueEditor
import com.vectorlogic.blackjackcounter.data.persistence.KeyValueStore
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * [KeyValueStore] kept in a .properties file, the desktop counterpart of one SharedPreferences
 * file. Values are stored as text and parsed on read. Each [edit] rewrites the file through a
 * temporary file and a rename, so a crash mid-save never leaves half a file.
 */
class PropertiesKeyValueStore(private val file: Path) : KeyValueStore {

    private val cache: MutableMap<String, String> by lazy { read() }

    @Synchronized
    override fun contains(key: String): Boolean = key in cache

    @Synchronized
    override fun getInt(key: String, default: Int): Int = cache[key]?.toIntOrNull() ?: default

    @Synchronized
    override fun getLong(key: String, default: Long): Long = cache[key]?.toLongOrNull() ?: default

    @Synchronized
    override fun getBoolean(key: String, default: Boolean): Boolean =
        cache[key]?.toBooleanStrictOrNull() ?: default

    @Synchronized
    override fun getString(key: String): String? = cache[key]

    @Synchronized
    override fun edit(block: KeyValueEditor.() -> Unit) {
        object : KeyValueEditor {
            override fun putInt(key: String, value: Int) { cache[key] = value.toString() }
            override fun putLong(key: String, value: Long) { cache[key] = value.toString() }
            override fun putBoolean(key: String, value: Boolean) { cache[key] = value.toString() }
            override fun putString(key: String, value: String) { cache[key] = value }
        }.block()
        write()
    }

    private fun read(): MutableMap<String, String> {
        if (!Files.exists(file)) return mutableMapOf()
        return try {
            val properties = Properties()
            Files.newInputStream(file).use { properties.load(it) }
            properties.stringPropertyNames().associateWithTo(mutableMapOf()) { properties.getProperty(it) }
        } catch (e: IOException) {
            System.err.println("Counting Edge: could not read $file, starting empty: $e")
            mutableMapOf()
        } catch (e: IllegalArgumentException) {
            System.err.println("Counting Edge: $file is malformed, starting empty: $e")
            mutableMapOf()
        }
    }

    private fun write() {
        try {
            Files.createDirectories(file.parent)
            val temp = Files.createTempFile(file.parent, file.fileName.toString(), ".tmp")
            try {
                val properties = Properties().apply { putAll(cache) }
                Files.newOutputStream(temp).use { properties.store(it, null) }
                try {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (e: AtomicMoveNotSupportedException) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(temp)
            }
        } catch (e: IOException) {
            // Like SharedPreferences.apply(): keep going with the cache in memory.
            System.err.println("Counting Edge: could not save $file: $e")
        }
    }
}
