package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.ui.phone.UnlearnedTyping
import com.sqftware.gamenight.ui.phone.liesFlat
import com.sqftware.gamenight.ui.phone.restingKeyboard
import com.sqftware.gamenight.ui.phone.screenHeight
import com.sqftware.gamenight.ui.rememberEcho
import com.sqftware.gamenight.ui.theme.overKeyboard

/** In a window lower than this, as on a small phone or one on its side, the device's own keyboard would cover what is typed about. */
private val LeastWindow = 760.dp

/** A table is no lower than this over that keyboard, for what is typed about to be read. On most phones that has only the far seats go out of sight. */
private val LeastTable = 510.dp

/** Whether words and numbers are typed on the device's own keyboard here, and not on the table's: a car's screen may have none. */
@Composable
internal fun typesOnDevice(): Boolean = liesFlat() && screenHeight() >= LeastWindow

/** When the device's keyboard comes up by itself. */
internal class Typist {
    private var last: Any? = null
    var hasPutAway = false

    /** Whether it does for a new field that [what] is typed in: once for each, and where it [isUp] for the field that this takes the place of, as when the room left over it has the table laid out another way. */
    fun calls(what: Any, isUp: Boolean): Boolean = (what != last || isUp && !hasPutAway).also { last = what }

    fun rest() {
        last = null
    }
}

internal val LocalTypist = staticCompositionLocalOf { Typist() }

/** Keeps a table that someone [isTyping] at over the device's keyboard, and has a tap on nothing else put that away, as an iPhone's has no key for it. */
@Composable
internal fun Modifier.typedAt(isTyping: Boolean): Modifier {
    val typist = LocalTypist.current
    val focus = LocalFocusManager.current

    if (!isTyping) {
        SideEffect { typist.rest() }
        return this
    }

    return overKeyboard(LeastTable).pointerInput(typist) {
        detectTapGestures {
            typist.hasPutAway = true
            focus.clearFocus()
        }
    }
}

/** Where to type on the device's own keyboard, over the button that sends it, as the keyboard's own does too. */
@Composable
internal fun TypedField(typed: Move.Write, onType: (Move.Write) -> Unit, onSend: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val style = MaterialTheme.typography.titleMedium.copy(LocalContentColor.current)

    DeviceField(typed.copy(text = ""), typed.read, { onType(typed.retyped(it)) }, ImeAction.Send, onSend, style, Modifier.fillMaxWidth().testTag(TYPED_TAG), if (typed.letters) KeyboardType.Text else KeyboardType.Number, lines = 2, interactions) { field ->
        OutlinedTextFieldDefaults.DecorationBox(typed.read, field, enabled = true, singleLine = false, VisualTransformation.None, interactions, contentPadding = PaddingValues(12.dp, 10.dp))
    }
}

/**
 * Types [text] on the device's own keyboard, which comes up by itself for each new [what] of it. [onType] is told all that is in the field and keeps what it can of
 * it. It may be a secret or the answer itself, so the keyboard learns none of it, and changes no word for one that it knows better.
 */
@Composable
internal fun DeviceField(what: Any, text: String, onType: (String) -> Unit, action: ImeAction, onAction: () -> Unit, style: TextStyle, modifier: Modifier = Modifier, keys: KeyboardType = KeyboardType.Text, lines: Int = 1, interactions: MutableInteractionSource? = null, decoration: @Composable (@Composable () -> Unit) -> Unit = { it() }) {
    val focus = remember { FocusRequester() }
    var typed by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    val echo = rememberEcho()
    val typist = LocalTypist.current
    val density = LocalDensity.current
    val keyboard = restingKeyboard()

    LaunchedEffect(what) { if (typist.calls(what, isUp = keyboard.getBottom(density) > 0)) focus.requestFocus() }
    LaunchedEffect(text.isEmpty()) {
        if (text.isEmpty()) {
            echo.sent = typed.text
            typed = TextFieldValue()
        }
    }

    UnlearnedTyping {
        BasicTextField(
            value = typed.kept(text),
            onValueChange = {
                if (typed.text.isNotEmpty() || it.text !in echo) {
                    typed = it
                    onType(it.text)
                }
            },
            modifier = modifier
                .focusRequester(focus)
                .onFocusChanged { if (it.isFocused) typist.hasPutAway = false }
                // A field of several lines would start a new one, by a keyboard with real keys
                .onPreviewKeyEvent { press -> (press.key == Key.Enter && press.type == KeyEventType.KeyDown).also { if (it) onAction() } },
            textStyle = style,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, keys, action),
            keyboardActions = KeyboardActions { onAction() },
            singleLine = lines == 1,
            maxLines = lines,
            interactionSource = interactions,
            visualTransformation = Capitals,
            cursorBrush = SolidColor(style.color),
            decorationBox = decoration,
        )
    }
}

/** Letters as they are kept, whichever way a keyboard types them. */
private val Capitals = VisualTransformation { TransformedText(AnnotatedString(it.text.map(Char::uppercaseChar).joinToString("")), OffsetMapping.Identity) }

/** As it was typed where only its case differs from the [text] that is kept of it, or a keyboard would lose its place in the word, and else that text, with the caret before as much of it as it was. */
private fun TextFieldValue.kept(text: String): TextFieldValue =
    if (this.text.equals(text, ignoreCase = true)) this else TextFieldValue(text, TextRange((text.length - (this.text.length - selection.end)).coerceAtLeast(0)))
