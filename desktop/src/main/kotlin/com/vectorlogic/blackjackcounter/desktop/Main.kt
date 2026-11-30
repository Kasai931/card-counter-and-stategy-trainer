package com.vectorlogic.blackjackcounter.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.vectorlogic.blackjackcounter.data.persistence.KeyValuePracticeStatsStore
import com.vectorlogic.blackjackcounter.data.persistence.KeyValueSessionPersister
import com.vectorlogic.blackjackcounter.presentation.counter.CounterScreen
import com.vectorlogic.blackjackcounter.ui.theme.BlackjackCounterTheme
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import javax.imageio.ImageIO

/** Phone-like portrait window; the shared layout is built for that shape. */
private val DefaultWindowSize = DpSize(480.dp, 900.dp)

/** Below this the counter's rows start to clip. */
private val MinimumWindowSize = Dimension(360, 640)

fun main() {
    val dataDir = appDataDir()
    val persister = KeyValueSessionPersister(
        PropertiesKeyValueStore(dataDir.resolve("${KeyValueSessionPersister.STORE_NAME}.properties"))
    )
    val statsStore = KeyValuePracticeStatsStore(
        PropertiesKeyValueStore(dataDir.resolve("${KeyValuePracticeStatsStore.STORE_NAME}.properties"))
    )

    application {
        val windowState = rememberWindowState(
            size = remember { fitToScreen(DefaultWindowSize) },
            position = WindowPosition(Alignment.Center)
        )
        val icon = remember { appIcon() }
        Window(onCloseRequest = ::exitApplication, title = "Counting Edge", icon = icon, state = windowState) {
            LaunchedEffect(Unit) { window.minimumSize = MinimumWindowSize }
            BlackjackCounterTheme {
                CounterScreen(persister = persister, statsStore = statsStore)
            }
        }
    }
}

/** Title bar and taskbar icon (installers carry their own .icns / .ico). */
private fun appIcon(): BitmapPainter? =
    Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
        ?.use { BitmapPainter(ImageIO.read(it).toComposeImageBitmap()) }

/** Keeps the default window inside the usable screen area on short displays. */
private fun fitToScreen(size: DpSize): DpSize {
    if (GraphicsEnvironment.isHeadless()) return size
    // AWT reports the usable area in scaled units, the same scale as dp on desktop.
    val usable = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    val height = minOf(size.height.value, usable.height - 40f).coerceAtLeast(MinimumWindowSize.height.toFloat())
    return DpSize(size.width, height.dp)
}
