package com.vectorlogic.blackjackcounter.presentation

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.w3c.dom.Element

/**
 * Resolves [UiText] to the English text in composeResources/values/strings.xml, so unit tests
 * can check real wording on both targets without loading Compose resources at runtime. Follows
 * Compose Multiplatform's rules: \n, \t and \uXXXX escapes, positional %1$s / %1$d arguments
 * filled with toString(), and English plurals (one / other). StringsFormatTest checks these
 * rules against the real resource loader.
 */
object TestStrings {
    private val document by lazy {
        // Gradle runs unit tests from the module directory.
        val file = File("src/commonMain/composeResources/values/strings.xml")
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
    }

    val strings: Map<String, String> by lazy {
        val nodes = document.getElementsByTagName("string")
        (0 until nodes.length).associate { i ->
            val element = nodes.item(i) as Element
            element.getAttribute("name") to unescape(element.textContent)
        }
    }

    val plurals: Map<String, Map<String, String>> by lazy {
        val nodes = document.getElementsByTagName("plurals")
        (0 until nodes.length).associate { i ->
            val element = nodes.item(i) as Element
            val items = element.getElementsByTagName("item")
            element.getAttribute("name") to (0 until items.length).associate { j ->
                val item = items.item(j) as Element
                item.getAttribute("quantity") to unescape(item.textContent)
            }
        }
    }

    fun resolve(text: UiText): String = when (text) {
        is UiText.Res -> format(string(text.res), text.args)
        is UiText.Plural -> format(plural(text.res, text.count), text.args)
    }

    fun string(res: StringResource): String =
        strings[res.key] ?: error("No <string name=\"${res.key}\"> in strings.xml")

    fun plural(res: PluralStringResource, count: Int): String {
        val forms = plurals[res.key] ?: error("No <plurals name=\"${res.key}\"> in strings.xml")
        val form = if (count == 1) forms["one"] else forms["other"]
        return form ?: error("Plural ${res.key} has no form for $count")
    }

    fun format(template: String, args: List<Any>): String {
        val resolved = args.map { if (it is UiText) resolve(it) else it.toString() }
        return ArgumentRegex.replace(template) { match -> resolved[match.groupValues[1].toInt() - 1] }
    }

    private val ArgumentRegex = Regex("""%(\d+)\$[ds]""")

    private fun unescape(raw: String): String = raw
        .replace(Regex("""\\u[0-9a-fA-F]{4}""")) { it.value.substring(2).toInt(16).toChar().toString() }
        .replace("\\n", "\n")
        .replace("\\t", "\t")
        .replace("\\\\", "\\")
}

/** English text for this [UiText], as the app shows it. */
val UiText.text: String get() = TestStrings.resolve(this)
