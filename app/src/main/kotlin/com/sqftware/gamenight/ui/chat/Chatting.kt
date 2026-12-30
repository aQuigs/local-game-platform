package com.sqftware.gamenight.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.LONGEST_REMARK
import com.sqftware.gamenight.platform.Remark
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.platform.webLinks
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.LocalPopUps
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.PopUp
import com.sqftware.gamenight.ui.Sheet
import com.sqftware.gamenight.ui.Words
import com.sqftware.gamenight.ui.table.allOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

const val REMARK_TAG = "remark"

/** How long after a remark is sent a keyboard may still put back what it had of it. */
private const val ECHO_MILLIS = 500L

/**
 * A [chat] as its player here has left it: what they have [typed] and not sent, the number of the last remark they have [read], how many are [unread], and up to which any have been [announced], which those said before they came are not.
 */
class Talk(val chat: Chat) {
    var typed by mutableStateOf("")
    var read by mutableIntStateOf(0)
    var unread by mutableIntStateOf(0)
    var announced: Int? = null

    /** The others who alone hear it, by name, or nobody where everyone does. */
    var only by mutableStateOf(emptyList<String>())
}

/**
 * What is said at a table: by everyone in its [chat], and for as long as the seat here is [confiding] in some, among them alone. The talk that is [open] is on screen.
 * Anyone [watching] has been told of, once each. A remark [closesIt] where saying anything is a move of the game, so that what comes of it shows.
 */
class ChatState(chat: Chat) {
    val everyone = Talk(chat)
    var confiding: Talk? by mutableStateOf(null)
        private set
    var open: Talk? by mutableStateOf(null)
    var closesIt = false
    var watching: Set<String>? = null

    /** Each a tab, of which the first opens by itself, since what is meant for a few is not to be typed to everyone by mistake. */
    val talks get() = listOfNotNull(confiding, everyone)
    val unread get() = talks.sumOf { it.unread }

    /** Has the seat here say what it does in private in [talk], or nothing more, which closes the chat where it is open at that and drops what was not sent. */
    fun confide(talk: Talk?) {
        if (open != everyone && open != talk) open = null
        if (talk == null) confiding?.typed = ""
        confiding = talk
    }

    fun open() {
        open = talks.first()
    }
}

/** The chat of the table on screen, if it has one. */
val LocalChat = staticCompositionLocalOf<ChatState?> { null }

/**
 * The screens of a table, with the chat there over them as the player called [me] has it, and what anyone else says while it is closed popping up, as does
 * anyone else who comes to be among the [watchers]. While they are [returning], nothing they say would be heard.
 */
@Composable
fun Chatting(state: ChatState, me: String, returning: Boolean = false, watchers: List<String> = emptyList(), content: @Composable () -> Unit) {
    Box {
        CompositionLocalProvider(LocalChat provides state, content)
        for (talk in state.talks) key(talk) { Remarks(state, talk, me) }
        Watchers(state, watchers - me)
    }

    state.open?.let { ChatSheet(state, it, me, returning) }
}

/** Counts what is unread of [talk], and pops up the last remark in it for a moment as it comes while the chat is closed, which a touch opens it at. */
@Composable
private fun Remarks(state: ChatState, talk: Talk, me: String) {
    val host = LocalPopUps.current
    val heard by talk.chat.remarks.collectAsState()
    val last = heard?.run { lastOrNull()?.number ?: 0 }
    // A table that has begun afresh numbers from 1 again
    val read = if (last == null) talk.read else if (state.open == talk) last else minOf(talk.read, last)
    val unread = heard.orEmpty().filter { it.number > read && it.by != me }
    val newest = unread.lastOrNull()?.takeIf { it.number == last && state.open == null }?.let { PopUp(talk.titled(it.by), it.text, { state.open = talk.takeIf(state.talks::contains) }) }

    SideEffect {
        talk.read = read
        talk.unread = unread.size
    }

    LaunchedEffect(last, state.open) {
        val isNews = talk.announced.let { it != null && it != last }

        talk.announced = last
        newest?.takeIf { isNews }?.let { host?.showSnackbar(it) }
    }
}

/** Who said something in this, and to whom, unless that was everyone. */
@Composable
private fun Talk.titled(by: String) = if (only.isEmpty()) by else stringResource(R.string.chat_to, by, allOf(listOf(stringResource(R.string.chat_to_you)) + (only - by)))

/** Pops up the name of anyone new among the [watchers], which a touch opens the chat at. */
@Composable
private fun Watchers(state: ChatState, watchers: List<String>) {
    val host = LocalPopUps.current
    val told = state.watching
    val watching = watchers.filter { told != null && it !in told }.map { stringResource(R.string.chat_watching, it) }
    // Not cut short as another comes, which waits its turn
    val scope = rememberCoroutineScope()

    LaunchedEffect(watchers) {
        state.watching = told.orEmpty() + watchers
        watching.forEach { scope.launch { host?.showSnackbar(PopUp(title = null, it, state::open)) } }
    }
}

@Composable
private fun ChatSheet(state: ChatState, open: Talk, me: String, returning: Boolean) {
    Sheet(onClose = { state.open = null }, Modifier.imePadding()) {
        val pager = rememberPagerState(state.talks.indexOf(open)) { state.talks.size }

        LaunchedEffect(pager) {
            // Its settled page is the one before until some time after the next is in view. What is said in private may have ended meanwhile, which closed the chat
            snapshotFlow { pager.currentPage.takeIf { pager.currentPageOffsetFraction == 0f } }.filterNotNull().collect { page ->
                state.open?.let { was -> state.open = state.talks.getOrElse(page) { was } }
            }
        }

        // What is typed has all the room it needs first
        Column(Modifier.weight(1f, fill = false).orGone(below = 48.dp), Arrangement.spacedBy(12.dp)) {
            if (state.talks.size > 1) Tabs(state, open, pager)

            // High enough to swipe where nothing has been said
            HorizontalPager(pager, Modifier.weight(1f, fill = false).heightIn(min = if (state.talks.size > 1) 48.dp else 0.dp), pageSpacing = 16.dp, verticalAlignment = Alignment.Bottom, key = { state.talks[it].only.toString() }) { page ->
                val remarks = state.talks[page].chat.remarks.collectAsState().value.orEmpty()

                if (remarks.isEmpty()) {
                    Caption(stringResource(R.string.chat_empty))
                }

                // From the foot up, so that the latest stay in view as more come, and no higher in a private one than leaves what it is about in view over it
                LazyColumn(Modifier.heightIn(max = if (state.confiding == null) Dp.Unspecified else 160.dp).fillMaxWidth(), reverseLayout = true, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(remarks.asReversed()) {
                        // So that a link being pressed is not another's once more is said. A key of the list's own would hold it where it is.
                        key(it.number) { Said(it, mine = it.by == me) }
                    }
                }
            }
        }

        // Each with a field of its own, or what a keyboard has yet to commit to one would go in the other
        key(open) { Saying(state, open, returning) }
    }
}

/** Not there at all where it would have less than [below] of the height. */
private fun Modifier.orGone(below: Dp) = layout { measurable, constraints ->
    if (constraints.maxHeight < below.roundToPx()) layout(0, 0) {} else measurable.measure(constraints).run { layout(width, height) { place(0, 0) } }
}

@Composable
private fun Tabs(state: ChatState, open: Talk, pager: PagerState) = PrimaryTabRow(state.talks.indexOf(open), containerColor = Color.Transparent) {
    val scope = rememberCoroutineScope()

    state.talks.forEachIndexed { page, talk ->
        val turn = {
            state.open = talk
            scope.launch { pager.animateScrollToPage(page) }
            Unit
        }

        Tab(talk == open, turn, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
            Row(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Text(if (talk.only.isEmpty()) stringResource(R.string.chat_everyone) else stringResource(R.string.chat_only, allOf(talk.only)), Modifier.weight(1f, fill = false), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                if (talk.unread > 0) Unread { Text("${talk.unread}") }
            }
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
private fun String.linked(): AnnotatedString {
    val style = TextLinkStyles(SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))

    return buildAnnotatedString {
        append(this@linked)
        webLinks().forEach { (at, to) -> addLink(LinkAnnotation.Url(to, style), at.first, at.last + 1) }
    }
}

@Composable
private fun Saying(state: ChatState, talk: Talk, returning: Boolean) {
    var sent by remember { mutableStateOf("") }
    val canSend = !returning && talk.typed.isNotBlank()
    val send = {
        if (canSend) {
            talk.chat.say(talk.typed)
            sent = talk.typed
            talk.typed = ""
            if (state.closesIt) state.open = null
        }
    }

    LaunchedEffect(sent) {
        delay(ECHO_MILLIS)
        sent = ""
    }

    OutlinedTextField(
        value = talk.typed,
        onValueChange = { if (talk.typed.isNotEmpty() || !it.isEchoOf(sent)) talk.typed = it.cutToShow(LONGEST_REMARK) },
        modifier = Modifier.fillMaxWidth().testTag(REMARK_TAG),
        placeholder = { Text(if (returning) stringResource(R.string.reconnecting) else if (talk.only.isEmpty()) stringResource(R.string.chat_hint) else stringResource(R.string.chat_hint_only, allOf(talk.only))) },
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

    TextButton(chat::open) {
        Text(stringResource(R.string.chat))
        if (chat.unread > 0) {
            Unread(Modifier.padding(start = 6.dp)) { Text("${chat.unread}") }
        }
    }
}

/** As [ChatButton], from a game's table, where it keeps out of the way: what is unread is a dot. */
@Composable
fun ChatMark(chat: ChatState, modifier: Modifier = Modifier) {
    val described = if (chat.unread == 0) stringResource(R.string.chat) else stringResource(R.string.chat_unread, chat.unread)

    BadgedBox(badge = { if (chat.unread > 0) Unread(Modifier.offset((-2).dp, 2.dp)) }, modifier) {
        Mark(described, R.drawable.ic_chat, chat::open)
    }
}

/** Marks a button into a talk where so [many] are unread by a dot on its corner, which takes no room. */
@Composable
internal fun Modifier.unread(many: Int): Modifier {
    if (many == 0) return this

    val dot = MaterialTheme.colorScheme.primary
    val told = stringResource(R.string.chat_unread_here, many)

    return semantics { stateDescription = told }.drawWithContent {
        drawContent()
        drawCircle(dot, radius = 6.dp.toPx(), center = Offset(size.width - 10.dp.toPx(), 8.dp.toPx()))
    }
}

@Composable
private fun Unread(modifier: Modifier = Modifier, count: @Composable (RowScope.() -> Unit)? = null) =
    Badge(modifier, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, count)
