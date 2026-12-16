package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.pieces.TokenFace

/** The size of a key that is not one of a board's. */
internal val KeySize = DpSize(58.dp, 56.dp)

private val KeyEdge = Color(0xFF0A0A0B)

private val Tab = Color(0xFF101214)
private val TabShape = RoundedCornerShape(8.dp)
private val TabWords = TextStyle(Color.White, 11.sp, FontWeight.Bold, lineHeight = 1.36.em)

/** How large the words on a tab are at least, for the width of their key, and how far it hangs over the edge that it is on the middle of, for that size. */
private const val TAB_WORDS = 0.17f
private const val HUNG = 0.8f

/** What is said by a token, with its word for a screen reader alone. It looks no different in the moment before it can be touched. */
@Composable
internal fun LitKey(say: Move.Say, onTouch: (() -> Unit)?, modifier: Modifier) {
    val words = LocalWording.current.of(say.word)

    Box(modifier.testTag(buttonTag(say)).semantics { contentDescription = words }.clickable(enabled = onTouch != null, role = Role.Button) { onTouch?.invoke() }) {
        TokenFace(checkNotNull(say.token), Modifier.fillMaxSize(), speaks = false)
    }
}

/** Around a key that lies by itself. */
internal fun Modifier.alone() = border(1.5.dp, KeyEdge, RoundedCornerShape(3.dp)).padding(1.dp)

/** What a key in this place does now, at the foot of it, unless that is what is printed there. It is part of that key, though over the one below. */
@Composable
internal fun KeyTab(say: Move.Say, onTouch: (() -> Unit)?, modifier: Modifier) {
    if (say.word == say.token?.name) return

    BoxWithConstraints(modifier, Alignment.BottomCenter) {
        val touched by rememberUpdatedState(onTouch)
        val size = with(LocalDensity.current) { max(TabWords.fontSize.toDp(), maxWidth * TAB_WORDS) }

        Text(
            LocalWording.current.of(say.word),
            Modifier.wrapContentSize(unbounded = true).offset(y = size * HUNG).pointerInput(Unit) { detectTapGestures { touched?.invoke() } }.background(Tab, TabShape).border(1.dp, Color.White.copy(alpha = 0.2f), TabShape).padding(horizontal = 6.dp).clearAndSetSemantics {},
            style = TabWords.copy(fontSize = with(LocalDensity.current) { size.toSp() }),
            maxLines = 1,
        )
    }
}
