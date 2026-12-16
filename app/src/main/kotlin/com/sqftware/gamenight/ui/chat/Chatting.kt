package com.sqftware.gamenight.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.LONGEST_REMARK
import com.sqftware.gamenight.platform.Remark
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.platform.webLinks
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.readable
import com.sqftware.gamenight.ui.theme.insideRail
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val REMARK_TAG = "remark"

/** How long after a remark is sent a keyboard may still put back what it had of it. */
private const val ECHO_MILLIS = 500L

/**
 * A table's [chat], as its player here has left it: what they have [typed] and not sent, the number of the last remark they have [read], how many are [unread], and up to which any have been [announced], which those said before they came are not.
 * Likewise, those [watching] have been told of, once each. A remark [closesIt] where saying anything is a move of the game, so that what comes of it shows.
 */
class ChatState(val chat: Chat) {
    var isOpen by mutableStateOf(false)
    var closesIt = false
    var typed by mutableStateOf("")
    var read by mutableIntStateOf(0)
    var unread by mutableIntStateOf(0)
    var announced: Int? = null
    var watching: Set<String>? = null
}

/** The chat of the table on screen, if it has one. */
val LocalChat = staticCompositionLocalOf<ChatState?> { null }

/**
 * The screens of a table, with the chat there over them as the player called [me] has it, and what anyone else says while it is closed popping up, as does
 * anyone else who comes to be among the [watchers]. While they are [returning], nothing they say would be heard.
 */
@Composable
fun Chatting(state: ChatState, me: String, returning: Boolean = false, watchers: List<String> = emptyList(), content: @Composable () -> Unit) {
    val heard by state.chat.remarks.collectAsState()
    val remarks = heard.orEmpty()
    val last = remarks.lastOrNull()?.number ?: 0
    // A table that has begun afresh numbers from 1 again
    val read = if (state.isOpen) last else minOf(state.read, last)
    val unread = remarks.filter { it.number > read && it.by != me }

    SideEffect {
        state.read = read
        state.unread = unread.size
    }

    Box {
        CompositionLocalProvider(LocalChat provides state, content)
        Arrivals(state, unread, last.takeIf { heard != null }, watchers - me, Modifier.align(Alignment.TopCenter))
    }

    if (state.isOpen) {
        ChatSheet(state, remarks, me, returning)
    }
}

/** What pops up, said [by] someone or by nobody. */
private class Arrival(val by: String?, override val message: String) : SnackbarVisuals {
    override val actionLabel = null
    override val withDismissAction = false
    override val duration = SnackbarDuration.Short
}

/**
 * Pops up the [last] remark for a moment as it comes, if it is [unread], and the name of anyone new among the [watchers], at the top, since a player's
 * own cards and buttons are at the foot.
 */
@Composable
private fun Arrivals(state: ChatState, unread: List<Remark>, last: Int?, watchers: List<String>, modifier: Modifier) {
    val host = remember { SnackbarHostState() }
    val told = state.watching
    val watching = watchers.filter { told != null && it !in told }.map { stringResource(R.string.chat_watching, it) }
    // Not cut short as another comes, which waits its turn
    val scope = rememberCoroutineScope()

    LaunchedEffect(last, state.isOpen) {
        val isNews = state.announced.let { it != null && it != last }

        state.announced = last
        unread.lastOrNull()?.takeIf { isNews && it.number == last }?.let { host.showSnackbar(Arrival(it.by, it.text)) }
    }

    LaunchedEffect(watchers) {
        state.watching = told.orEmpty() + watchers
        watching.forEach { scope.launch { host.showSnackbar(Arrival(by = null, it)) } }
    }

    SnackbarHost(host, modifier.insideRail().padding(4.dp)) {
        val arrival = it.visuals as Arrival

        Surface({ state.isOpen = true }, Modifier.widthIn(max = 400.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 6.dp) {
            // Without links, since a tap anywhere on it opens the chat
            Words(arrival.by, AnnotatedString(arrival.message), mostLines = 2)
        }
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
                items(remarks.asReversed()) {
                    // So that a link being pressed is not another's once more is said. A key of the list's own would hold it where it is.
                    key(it.number) { Said(it, mine = it.by == me) }
                }
            }

            Saying(state, returning)
        }
    }
}

@Composable
internal fun Said(remark: Remark, mine: Boolean) {
    val side = Modifier.fillMaxWidth().wrapContentWidth(if (mine) Alignment.End else Alignment.Start)

    Surface(side.widthIn(max = 280.dp).semantics(mergeDescendants = true) {}, MaterialTheme.shapes.large, MaterialTheme.colorScheme.run { if (mine) surfaceContainerHighest else surfaceContainer }) {
        Words(if (mine) stringResource(R.string.lobby_you) else remark.by, remark.text.linked())
    }
}

@Composable
private fun Words(by: String?, text: AnnotatedString, mostLines: Int = Int.MAX_VALUE) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
        by?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium) }
        Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = mostLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun String.linked(): AnnotatedString {
    val style = TextLinkStyles(SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))

    return buildAnnotatedString {
        append(this@linked)
        webLinks().forEach { (at, to) -> addLink(LinkAnnotation.Url(to, style), at.first, at.last + 1) }
    }
}

@Composable
private fun Saying(state: ChatState, returning: Boolean) {
    var sent by remember { mutableStateOf("") }
    val canSend = !returning && state.typed.isNotBlank()
    val send = {
        if (canSend) {
            state.chat.say(state.typed)
            sent = state.typed
            state.typed = ""
            if (state.closesIt) state.isOpen = false
        }
    }

    LaunchedEffect(sent) {
        delay(ECHO_MILLIS)
        sent = ""
    }

    OutlinedTextField(
        value = state.typed,
        onValueChange = { if (state.typed.isNotEmpty() || !it.isEchoOf(sent)) state.typed = it.cutToShow(LONGEST_REMARK) },
        modifier = Modifier.fillMaxWidth().testTag(REMARK_TAG),
        placeholder = { Text(stringResource(if (returning) R.string.reconnecting else R.string.chat_hint)) },
        trailingIcon = { IconButton(onClick = send, enabled = canSend) { Icon(painterResource(R.drawable.ic_send), stringResource(R.string.chat_send)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send() }),
    )
}

/** Whether this is what was [sent], or its last words, which some keyboards, such as SwiftKey, commit again once the field is cleared, or just before, after all that it still holds. */
private fun String.isEchoOf(sent: String) = listOf(this, removePrefix(sent)).any { " ${sent.trim()}".endsWith(" ${it.trim()}") }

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

/** As [ChatButton], from a game's table, where it keeps out of the way: what is unread is a dot. */
@Composable
fun ChatMark(chat: ChatState, modifier: Modifier) {
    val described = if (chat.unread == 0) stringResource(R.string.chat) else stringResource(R.string.chat_unread, chat.unread)

    BadgedBox(badge = { if (chat.unread > 0) Unread(Modifier.offset((-2).dp, 2.dp)) }, modifier) {
        Mark(described, R.drawable.ic_chat, { chat.isOpen = true })
    }
}

@Composable
private fun Unread(modifier: Modifier = Modifier, count: @Composable (RowScope.() -> Unit)? = null) =
    Badge(modifier, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, count)
