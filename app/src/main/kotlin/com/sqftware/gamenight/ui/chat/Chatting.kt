package com.sqftware.gamenight.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.LONGEST_REMARK
import com.sqftware.gamenight.platform.Remark
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.readable

const val REMARK_TAG = "remark"

/** A table's [chat], as its player here has left it: what they have [typed] and not sent, the number of the last remark they have [read], and how many are [unread]. */
class ChatState(val chat: Chat) {
    var isOpen by mutableStateOf(false)
    var typed by mutableStateOf("")
    var read by mutableIntStateOf(0)
    var unread by mutableIntStateOf(0)
}

/** The chat of the table on screen, if it has one. */
val LocalChat = staticCompositionLocalOf<ChatState?> { null }

/** The screens of a table, with the chat there over them as the player called [me] has it. While they are [returning], nothing they say would be heard. */
@Composable
fun Chatting(state: ChatState, me: String, returning: Boolean = false, content: @Composable () -> Unit) {
    val remarks by state.chat.remarks.collectAsState()
    val last = remarks.lastOrNull()?.number ?: 0
    // A table that has begun afresh numbers from 1 again
    val read = if (state.isOpen) last else minOf(state.read, last)

    SideEffect {
        state.read = read
        state.unread = remarks.count { it.number > read && it.by != me }
    }

    CompositionLocalProvider(LocalChat provides state, content)

    if (state.isOpen) {
        ChatSheet(state, remarks, me, returning)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSheet(state: ChatState, remarks: List<Remark>, me: String, returning: Boolean) {
    ModalBottomSheet(onDismissRequest = { state.isOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.readable().imePadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp)) {
            if (remarks.isEmpty()) {
                Caption(stringResource(R.string.chat_empty))
            }

            // From the foot up, so that the latest stay in view as more come
            LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth(), reverseLayout = true, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(remarks.asReversed()) { Said(it, mine = it.by == me) }
            }

            Saying(state, returning)
        }
    }
}

@Composable
private fun Said(remark: Remark, mine: Boolean) {
    val side = Modifier.fillMaxWidth().wrapContentWidth(if (mine) Alignment.End else Alignment.Start)

    Surface(side.widthIn(max = 280.dp), MaterialTheme.shapes.large, MaterialTheme.colorScheme.run { if (mine) surfaceContainerHighest else surfaceContainer }) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}) {
            Text(if (mine) stringResource(R.string.lobby_you) else remark.by, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            Text(remark.text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Saying(state: ChatState, returning: Boolean) {
    val canSend = !returning && state.typed.isNotBlank()
    val send = {
        if (canSend) {
            state.chat.say(state.typed)
            state.typed = ""
        }
    }

    OutlinedTextField(
        value = state.typed,
        onValueChange = { state.typed = it.cutToShow(LONGEST_REMARK) },
        modifier = Modifier.fillMaxWidth().testTag(REMARK_TAG),
        placeholder = { Text(stringResource(if (returning) R.string.reconnecting else R.string.chat_hint)) },
        trailingIcon = { IconButton(onClick = send, enabled = canSend) { Icon(painterResource(R.drawable.ic_send), stringResource(R.string.chat_send)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send() }),
    )
}

/** The way into the chat from a page, at a table that has one. */
@Composable
fun ChatButton() {
    val chat = LocalChat.current ?: return

    TextButton(onClick = { chat.isOpen = true }) {
        Text(stringResource(R.string.chat))
        if (chat.unread > 0) {
            Unread(Modifier.padding(start = 6.dp)) { Text("${chat.unread}") }
        }
    }
}

/** As [ChatButton], from a game's table, where it keeps out of the way: what is unread is a dot, and nothing comes over the cards. */
@Composable
fun ChatMark(chat: ChatState, modifier: Modifier) {
    val described = if (chat.unread == 0) stringResource(R.string.chat) else stringResource(R.string.chat_unread, chat.unread)

    BadgedBox(badge = { if (chat.unread > 0) Unread(Modifier.offset((-2).dp, 2.dp)) }, modifier) {
        Mark(described, { chat.isOpen = true }) { Icon(painterResource(R.drawable.ic_chat), contentDescription = null, Modifier.size(16.dp)) }
    }
}

@Composable
private fun Unread(modifier: Modifier = Modifier, count: @Composable (RowScope.() -> Unit)? = null) =
    Badge(modifier, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, count)
