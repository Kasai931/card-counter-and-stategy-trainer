package com.vectorlogic.blackjackcounter.presentation

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Text built outside Compose (view model, strategy engine, formatting helpers) as a resource
 * reference plus arguments, so that code stays unit-testable. Composables resolve it with
 * [asString]; other code (for example a snackbar launched from a coroutine) with [resolve].
 * Arguments may themselves be [UiText]; they are resolved first.
 */
sealed interface UiText {
    data class Res(val res: StringResource, val args: List<Any> = emptyList()) : UiText

    data class Plural(val res: PluralStringResource, val count: Int, val args: List<Any> = emptyList()) : UiText
}

fun uiText(res: StringResource, vararg args: Any): UiText = UiText.Res(res, args.toList())

fun pluralText(res: PluralStringResource, count: Int, vararg args: Any): UiText =
    UiText.Plural(res, count, args.toList())

suspend fun UiText.resolve(): String = when (this) {
    is UiText.Res -> getString(res, *args.map { it.resolveArg() }.toTypedArray())
    is UiText.Plural -> getPluralString(res, count, *args.map { it.resolveArg() }.toTypedArray())
}

private suspend fun Any.resolveArg(): Any = if (this is UiText) resolve() else this

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Res -> stringResource(res, *args.map { if (it is UiText) it.asString() else it }.toTypedArray())
    is UiText.Plural -> pluralStringResource(
        res,
        count,
        *args.map { if (it is UiText) it.asString() else it }.toTypedArray()
    )
}
