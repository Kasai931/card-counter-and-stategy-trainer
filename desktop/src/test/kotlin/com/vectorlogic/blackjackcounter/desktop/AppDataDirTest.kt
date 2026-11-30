package com.vectorlogic.blackjackcounter.desktop

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

class AppDataDirTest {
    @Test
    fun `windows uses APPDATA`() {
        val env = mapOf("APPDATA" to "C:\\Users\\sam\\AppData\\Roaming")
        assertEquals(
            Paths.get("C:\\Users\\sam\\AppData\\Roaming", "CountingEdge"),
            appDataDir("Windows 11", "C:\\Users\\sam", env::get)
        )
    }

    @Test
    fun `macOS uses Application Support`() {
        assertEquals(
            Paths.get("/Users/sam/Library/Application Support/CountingEdge"),
            appDataDir("Mac OS X", "/Users/sam") { null }
        )
    }

    @Test
    fun `linux uses XDG_DATA_HOME or local share`() {
        assertEquals(Paths.get("/data/CountingEdge"), appDataDir("Linux", "/home/sam") { if (it == "XDG_DATA_HOME") "/data" else null })
        assertEquals(Paths.get("/home/sam/.local/share/CountingEdge"), appDataDir("Linux", "/home/sam") { null })
    }
}
