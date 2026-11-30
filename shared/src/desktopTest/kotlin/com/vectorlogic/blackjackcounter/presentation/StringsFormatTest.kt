package com.vectorlogic.blackjackcounter.presentation

import com.vectorlogic.blackjackcounter.resources.Res
import com.vectorlogic.blackjackcounter.resources.allPluralStringResources
import com.vectorlogic.blackjackcounter.resources.allStringResources
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * Renders every string and plural through the real Compose resource loader and checks it
 * against [TestStrings], which the other unit tests rely on. Also catches Android-only syntax
 * that Compose Multiplatform shows literally (\' escapes, %% for a percent sign, non-positional
 * %s / %d, or precision like %.1f).
 */
class StringsFormatTest {

    @BeforeTest
    fun englishLocale() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun `every string renders the same as TestStrings`() = runBlocking {
        assertEquals(TestStrings.strings.keys, Res.allStringResources.keys)
        Res.allStringResources.forEach { (name, res) ->
            val template = TestStrings.strings.getValue(name)
            val args = sampleArgs(template)
            val rendered = getString(res, *args.toTypedArray())
            assertEquals(TestStrings.format(template, args), rendered, name)
            assertNoLeftoverSyntax(name, rendered)
        }
    }

    @Test
    fun `every plural renders the same as TestStrings`() = runBlocking {
        assertEquals(TestStrings.plurals.keys, Res.allPluralStringResources.keys)
        Res.allPluralStringResources.forEach { (name, res) ->
            listOf(0, 1, 2, 7).forEach { count ->
                val template = TestStrings.plural(res, count)
                val args = sampleArgs(template)
                val rendered = getPluralString(res, count, *args.toTypedArray())
                assertEquals(TestStrings.format(template, args), rendered, "$name ($count)")
                assertNoLeftoverSyntax(name, rendered)
            }
        }
    }

    private fun sampleArgs(template: String): List<Any> {
        val positions = Regex("""%(\d+)\$([ds])""").findAll(template)
            .associate { it.groupValues[1].toInt() to it.groupValues[2] }
        val count = positions.keys.maxOrNull() ?: 0
        return (1..count).map { i -> if (positions[i] == "d") 10 + i else "arg$i" }
    }

    private fun assertNoLeftoverSyntax(name: String, rendered: String) {
        listOf("\\'", "\\\"", "%%").forEach { assertFalse(it in rendered, "$name shows $it: $rendered") }
        assertFalse(Regex("""%(\d+\$)?[-+ #0,(]*\d*(\.\d+)?[a-zA-Z]""").containsMatchIn(rendered), "$name has an unfilled format: $rendered")
    }
}
