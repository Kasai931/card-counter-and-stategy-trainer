package com.vectorlogic.blackjackcounter.desktop

import java.nio.file.Path
import java.nio.file.Paths

private const val APP_FOLDER = "CountingEdge"

/**
 * The per-user folder the desktop app saves to: %APPDATA%\CountingEdge on Windows,
 * ~/Library/Application Support/CountingEdge on macOS, and $XDG_DATA_HOME/CountingEdge
 * (default ~/.local/share/CountingEdge) elsewhere.
 */
fun appDataDir(
    osName: String = System.getProperty("os.name"),
    home: String = System.getProperty("user.home"),
    env: (String) -> String? = System::getenv
): Path {
    val os = osName.lowercase()
    val base = when {
        os.startsWith("windows") ->
            env("APPDATA")?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }
                ?: Paths.get(home, "AppData", "Roaming")
        os.startsWith("mac") -> Paths.get(home, "Library", "Application Support")
        else -> env("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }
            ?: Paths.get(home, ".local", "share")
    }
    return base.resolve(APP_FOLDER)
}
