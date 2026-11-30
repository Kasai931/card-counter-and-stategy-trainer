package com.vectorlogic.blackjackcounter.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.vectorlogic.blackjackcounter.presentation.counter.CounterScreen
import com.vectorlogic.blackjackcounter.ui.theme.BlackjackCounterTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Desktop counterpart of the Android CounterScreenSmokeTest, at the window's default and minimum
 * sizes. Saves each render to build/reports/desktop-screens for a visual check.
 */
@OptIn(ExperimentalTestApi::class)
class CounterWindowSmokeTest {

    @Test
    fun `core controls show at the default window size`() = checkControls("default-480x900", 480, 900)

    @Test
    fun `core controls show at the minimum window size`() = checkControls("minimum-360x640", 360, 640)

    private fun checkControls(name: String, width: Int, height: Int) = runDesktopComposeUiTest(width, height) {
        setContent { BlackjackCounterTheme { CounterScreen() } }

        save("$name-top")
        onNodeWithText("10-K").performClick()
        listOf("Running", "True", "Edge %", "Strategy Chart", "Undo", "SHOE", "Reset").forEach { label ->
            onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
        save("$name-bottom")
    }

    private fun androidx.compose.ui.test.DesktopComposeUiTest.save(name: String) {
        val dir = File("build/reports/desktop-screens").apply { mkdirs() }
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
    }
}
