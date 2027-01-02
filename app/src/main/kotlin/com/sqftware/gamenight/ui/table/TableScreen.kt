package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.isTurnOf
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.Premoving
import com.sqftware.gamenight.platform.Remark
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.platform.nudgedBy
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.isHand
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.HowToPlay
import com.sqftware.gamenight.ui.LeaveDialog
import com.sqftware.gamenight.ui.LocalFirstTime
import com.sqftware.gamenight.ui.LocalPastGames
import com.sqftware.gamenight.ui.LocalPopUps
import com.sqftware.gamenight.ui.LocalSettings
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.PopUp
import com.sqftware.gamenight.ui.chat.ChatButton
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.chat.Talk
import com.sqftware.gamenight.ui.phone.KeepScreenOn
import com.sqftware.gamenight.ui.phone.Phone
import com.sqftware.gamenight.ui.phone.phone
import com.sqftware.gamenight.ui.pieces.left
import com.sqftware.gamenight.ui.pieces.seconds
import com.sqftware.gamenight.ui.theme.insideRail
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.io.IOException

data class Player(val seat: Seat, val name: String, val away: Boolean = false)

/** Whose game this is to run, which says what leaving it costs. */
sealed interface Role {
    /** What it is told of the next game, once this one is over. */
    val next: List<String> get() = emptyList()

    /** Where it has no seat, whether it has one in the next game. */
    val watching: String? get() = null

    /** The phone that runs the game, the only one that can deal again. Once put away by [onPause] it can be resumed, but not after [onEnd]. */
    sealed interface Runner : Role {
        val onPlayAgain: () -> Unit
        val onPause: () -> Unit
        val onEnd: () -> Unit
    }

    class OnePhone(override val onPlayAgain: () -> Unit, override val onPause: () -> Unit, override val onEnd: () -> Unit) : Runner

    /**
     * The table outlasts the game, with [onVote] for a vote on the next. [onInvite] shows how those who dropped out come back, and [onGoOn]
     * has a game that holds for them go on without them. The result says what the [next] game holds for anyone [watching].
     */
    class Host(val onInvite: () -> Unit, override val onPlayAgain: () -> Unit, override val onPause: () -> Unit, override val onEnd: () -> Unit, val onVote: () -> Unit, val onGoOn: (Set<Seat>) -> Unit, override val next: List<String> = emptyList(), override val watching: String? = null) : Runner

    /** While [returning], it has no line to its [host]. */
    class Guest(val host: String, val returning: Boolean = false, override val watching: String? = null, val onLeave: () -> Unit) : Role {
        override val next get() = listOfNotNull(watching)
    }
}

internal const val SETTLE_MILLIS = 400L

// Less than anyone takes to see a move and touch it
internal const val GLIMPSE_MILLIS = 150L

private const val LAST_PLAY_MILLIS = 1_000L

// Where how it ended is there to be seen
private const val BOARD_MILLIS = 2_500L

/**
 * A game in progress, for the seats with [links] here, whether the match runs on this phone or another. A hand can be
 * sorted if [orders] keep how, what the game has [told] read again, and a notebook written in with the [pencil] of its seat. Cards that [onlookers] may not see lie face down until their player peeks at them.
 * The result says the [scores] of the night, if there are any. A mark shows any [watchers], who are at the table without a seat.
 * A seat with a screen of its own sets a move aside for its next turn while it waits, if its player wants [premoves], and is shown its turn by the [turnSign].
 */
@Composable
fun TableScreen(
    players: List<Player>,
    links: List<SeatLink>,
    role: Role,
    game: String = "",
    guide: Guide = Guide(),
    orders: HandOrders? = null,
    onlookers: List<SeatLink> = emptyList(),
    told: List<Notice> = emptyList(),
    scores: @Composable () -> Unit = {},
    watchers: List<String> = emptyList(),
    premoves: Boolean = false,
    turnSign: TurnSign = TurnSign.BAR,
    pencil: ((Seat) -> Pencil)? = null,
) {
    // A new game brings new links, and what follows one game's links must not outlive them
    key(links) {
        CompositionLocalProvider(LocalWording provides LocalWording.current.copy(names = players.map { it.name })) {
            val setsAside = premoves && role !is Role.OnePhone

            LinkedTable(players, if (setsAside) premoving(links) else links, role, game, guide, orders, onlookers, told, scores, watchers, setsAside, turnSign, pencil)
        }
    }
}

/** [links] that each keep the move its player sets aside, for as long as they are followed. */
@Composable
private fun premoving(links: List<SeatLink>): List<SeatLink> {
    val scope = rememberCoroutineScope()

    return remember(links) { links.map { Premoving(it, scope) } }
}

@Composable
private fun LinkedTable(players: List<Player>, links: List<SeatLink>, role: Role, game: String, guide: Guide, orders: HandOrders?, onlookers: List<SeatLink>, told: List<Notice>, scores: @Composable () -> Unit, watchers: List<String>, setsAside: Boolean, turnSign: TurnSign, pencil: ((Seat) -> Pencil)?) {
    // None for a link that only watches, from the first seat
    val own = links.first().seat
    // No one seat is the player of a phone that is shared, even while it shows one seat's view
    val mine = own.takeIf { role !is Role.OnePhone && links.size == 1 }
    var isFirstGame by rememberSaveable { mutableStateOf(false) }
    val newest = links.associate { it.seat to it.onTable.collectAsState(initial = null) }.mapValues { (_, now) ->
        remember(now) { derivedStateOf { now.value?.run { if (isFirstGame) this else hushed() } } }
    }
    val snapshots = newest.mapValues { (_, now) -> remember(now) { derivedStateOf(AlikeButForMarbles) { now.value } }.value }
    val returning = role is Role.Guest && role.returning
    // The table is drawn as the first seat here sees it. Several seats are here only for a game that shows every seat the same
    val shown = snapshots[own]
    val isReplay = shown?.isReplay == true
    val lastMove = links.first().lastMove
    // With no line, while the game holds, or while the last move is played again, there is nothing to offer, and what is offered after is offered afresh
    val settled = snapshots.mapNotNull { (seat, snapshot) -> seat?.to(settled(snapshot.takeUnless { returning || isReplay || it?.hold != null })) }.toMap()
    // A guest's own lost line comes before a hold, which it knows of only as it was when the line dropped
    val hold = shown?.hold.takeUnless { returning }
    val others = onlookers.map { it.onTable.collectAsState(initial = null).value?.view ?: return }
    val open = shown?.view?.seenAlsoBy(others)
    val peeked = shown?.view?.peeked
    val peek = rememberPeek(hides = own != null && open != peeked, shown?.view?.secrets.orEmpty())
    // The last look at a hand is for what a move made of it, which is nothing if it was words, or on a board that everyone watches
    var hasSpoken by remember { mutableStateOf(false) }
    val isDone = onlookers.isNotEmpty() && shown != null && shown.outcome == null && own !in shown.toAct && (hasSpoken || shown.view.hasBoard)
    val hidden = peek?.isOpen == false || isDone

    // What can be played would tell of the cards it can be played with
    fun openly(moves: List<Move>) = if (!hidden) moves else if (onlookers.isEmpty()) moves.filterNot { shown?.view?.isSecret(it) == true } else emptyList()

    val over = shown?.outcome != null
    val resultDue by produceState(initialValue = false, over) {
        if (over) {
            delay(if (shown.view.hasBoard || shown.view.piles.any { it.isWhole }) BOARD_MILLIS else LAST_PLAY_MILLIS)
            value = true
        }
    }
    var isResultAside by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val isCovered = shown?.isCovered(aside = returning || leaving) == true
    var reading by rememberSaveable { mutableStateOf(false) }
    val read = { reading = true }.takeUnless { guide.isEmpty }
    var lookingBack by rememberSaveable { mutableStateOf(false) }
    var counting by rememberSaveable { mutableStateOf(false) }
    var noting by rememberSaveable(hidden) { mutableStateOf(false) }
    var order by remember { mutableStateOf(orders?.get(game)) }
    // Also while it lies hidden until its player peeks
    val isSorted = shown?.view?.piles.orEmpty().filter { it.isHand && it.id.seat == own }.all { it.pieces.haveOrders }
    val fresh = orders?.fresh ?: remember { FreshHands() }
    val racks = orders?.racks ?: remember { Racks() }
    val chosen = remember { mutableStateMapOf<Seat, Move>() }
    val phone = phone()
    val shareFailed = stringResource(R.string.share_failed)
    val scope = rememberCoroutineScope()

    val leave = {
        when (role) {
            // A game that is over has nothing to lose, nor to pause
            is Role.Runner -> if (over) role.onEnd() else leaving = true

            // The others may be waiting on its seat
            is Role.Guest -> leaving = true
        }
    }

    // Where saying anything is part of the game, as in Mao, it is a move of the seat here too, which a remark closes the chat on
    val chat = LocalChat.current
    val remarkIsAMove = shown?.moves.orEmpty().contains(Move.Use(Feature.CHAT))
    DisposableEffect(chat, remarkIsAMove) {
        chat?.closesIt = remarkIsAMove
        onDispose { chat?.closesIt = false }
    }

    Confiding(chat, links.first(), players, shown?.view?.confides.orEmpty())
    Nudged(links.first(), players)
    val nudges by links.first().nudges.collectAsState(emptyMap())

    // While it holds, or once it is over, no game offers anything
    val readingIsAMove = readingIsAMove(shown?.takeIf { own != null && it.hold == null && !over }?.moves)
    if (readingIsAMove == false) guide.goal?.let { FirstGame(game, it, onFirst = { isFirstGame = true }) { reading = true } }

    val wayOut = when {
        role is Role.Runner && !over -> R.string.table_put_away
        role is Role.Host -> R.string.over_lobby
        else -> R.string.leave
    }

    BackHandler(onBack = leave)

    if (shown != null) {
        KeepScreenOn()

        Box(Modifier.fillMaxSize()) {
            // Whatever the host lists, for a player who wants none
            val listed = if (setsAside && !returning) shown.premoves.filter { openly(listOf(it.first)).isNotEmpty() } else emptyList()
            val premoves = remember(listed, shown.queued, links) { Premoves(listed, shown.queued) { links.first().premove(null) } }
            // Each is touched as the move it starts with
            val first = listed.map { it.first }
            val drawings = links.first().drawings.collectAsState(emptyMap())
            // Counted, for the table to be drawn again without what has faded
            var fades by remember { mutableIntStateOf(0) }
            val newlyCome = remember(shown, fades) { own?.let { fresh.see(it, shown) }.orEmpty() }

            // What a last move brings may be long in coming as it is played again
            LaunchedEffect(newlyCome, hidden, isReplay) {
                if (own != null && newlyCome.isNotEmpty() && !hidden && !isReplay) {
                    delay(FRESH_MILLIS)
                    fresh.fade(own)
                    fades++
                }
            }

            val typesOnDevice = shown.view.hasKeyboard && typesOnDevice()

            // As a new one each time that the last move is played again, for nothing to go back to where it was in sight. What its player has
            // arranged and typed since is as it was once that is over
            key(shown.replays) {
                GameTable(
                    TableUi(
                        view = (if (hidden) checkNotNull(open) else checkNotNull(peeked).keptFrom(onlookers.mapNotNull { it.seat }.zip(others).toMap().filterKeys { it in shown.toAct })).marking(newlyCome, own),
                        seats = players.map { SeatUi(it.seat, it.name, toAct = it.seat in shown.toAct, here = it.seat in settled, it.away, isNudged = nudges[it.seat] != null) },
                        moves = settled.mapValues { openly(it.value.moves) + first },
                        holdup = when {
                            // The card over the table says what holds it, and how to go on
                            !over && hold == null -> holdup(role, players, shown.toAct, here = settled.keys, onWayOut = { leaving = true })
                            isResultAside -> Holdup(words = null, stringResource(R.string.over_result), onWayOut = { isResultAside = false })
                            else -> null
                        },
                        live = settled.mapValues { openly(it.value.live) + if (it.value.isSeen) first else emptyList() },
                        offered = settled.mapValues { it.value.offer },
                        peek = peek,
                        timer = shown.timer,
                        drawings = remember { Drawings(drawings, links.first()::draw) },
                        newest = newest.getValue(own),
                        // Not while a slap that lands low could open it, where a button is clear of it
                        onNotice = { lookingBack = true }.takeIf { told.any { it != shown.view.notice } && shown.raced.none { it !is Move.Say || it.at.isNotEmpty() } },
                        isRace = snapshots.values.any { it?.raced?.isNotEmpty() == true },
                        // Which the result says while it shows
                        watching = role.watching?.takeUnless { over && !isResultAside },
                        // An older host shows nothing of some games to one that watches
                        apart = own == null && !over && shown.view.piles.isEmpty() && shown.view.notice == null,
                        unsure = shown.unsure.orEmpty(),
                        isAhead = shown.isAhead,
                        premoves = premoves,
                        turn = turnSign.takeIf { mine != null && players.size > 1 && hold == null && !returning && shown.isTurnOf(mine) },
                        handled = shown.handled,
                        onHandle = { seat, change -> links.first { it.seat == seat }.handle(change) },
                        chosen = chosen.takeUnless { isReplay },
                        notes = guide.notes,
                        onNudge = links.first()::nudge.takeIf { !isReplay && hold == null && shown.toAct.any { it in nudges && nudges[it] == null } },
                        isCovered = isCovered,
                        typesOnDevice = typesOnDevice,
                    ),
                    onMove = { seat, move ->
                        val link = links.first { it.seat == seat }
                        val aside = premoves.startedBy(move)

                        if (aside != null) {
                            link.premove(aside)
                        } else {
                            settled.getValue(seat).onMove(move)
                            hasSpoken = move is Move.Say
                            fresh.moved(seat)
                            // A seat's look at its own secrets is over with the move it was for
                            if (onlookers.isEmpty()) peek?.end()
                            snapshots[seat]?.let { seen -> link.play(move, seen.version) }
                        }
                    },
                    // What some talk about in private is on the table, and stays in view over their keyboard
                    Modifier.insideRail().then(if (shown.view.confides.isEmpty() || typesOnDevice) Modifier else Modifier.imePadding()),
                    // How to play is the mark beside it
                    menu = listOfNotNull((role as? Role.Host)?.let { MenuItem(R.string.invite_back, it.onInvite) }) + LocalSettings.current.map { (setting, open) -> MenuItem(setting.title, open) } +
                        listOfNotNull(LocalPastGames.current?.let { MenuItem(R.string.history_title, it) }, links.first().log?.let { MenuItem(R.string.share_log) { scope.launch { phone.shareLog(it, shareFailed) } } }, MenuItem(wayOut, leave)),
                    watchers = watchers,
                    order = order ?: if (shown.view.bySuit) HandOrder.SUIT else HandOrder.RANK,
                    onOrder = orders?.takeIf { isSorted }?.let { kept ->
                        {
                            order = it
                            kept[game] = it
                        }
                    },
                    racks = if (isReplay) remember { racks.copy() } else racks,
                    onNotebook = { noting = true }.takeIf { pencil != null && own != null && shown.view.notebook != null && !hidden },
                    onGuide = read,
                    again = shown.hasLastMove?.let { hasLastMove -> Again(isReplay, isLive = hasLastMove && !returning && hold == null) { scope.launch { lastMove?.play(own) } } },
                )
            }

            if (isReplay) EndedByTouch(stringResource(R.string.table_replay_end)) { lastMove?.stop() }

            hold?.let { Held(it, players, onGoOn = (role as? Role.Host)?.onGoOn, onPause = { leaving = true }) }
            if (isCovered && returning) Reconnecting(onLeave = { leaving = true })

            // Below the way out of the game, which it comes before
            BackHandler(enabled = isResultAside) { isResultAside = false }
            shown.outcome?.takeIf { resultDue && !isResultAside && !isReplay }?.let { outcome ->
                GameOver(outcome, players, mine = setOfNotNull(mine), shown.view, scores) { WhatNext(role, isAlone = players.size + watchers.size == 1, onLeave = { leaving = true }, onStats = { counting = true }.takeIf { shown.results != null }, onAside = { isResultAside = true }) }
            }
        }
    }

    if (leaving) {
        Leaving(role, over, onStay = { leaving = false })
    }
    val notebook = shown?.view?.notebook
    if (noting && notebook != null && pencil != null && own != null) {
        Notebook(notebook, players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat in settled) }, pencil(own), onClose = { noting = false })
    }
    if (reading) {
        // Where reading it is part of the game, as in Mao, closing it is a move of the seat here, which comes with the table back in view
        HowToPlay(game, guide, onClose = {
            reading = false
            links.first().use(Feature.GUIDE)
        })
    }
    shown?.results?.takeIf { counting }?.let { results ->
        GameStats(game, results, players, onClose = { counting = false })
    }
    if (lookingBack) {
        WhatHappened(told, players, onClose = { lookingBack = false })
    }
}

/** Has the seat here talk to those of the [players] it [confides] in over its [link], for as long as it does. What they have said is of this game alone. */
@Composable
private fun Confiding(chat: ChatState?, link: SeatLink, players: List<Player>, confides: Set<Seat>) {
    val scope = rememberCoroutineScope()
    val names = players.associate { it.seat to it.name }
    val to by rememberUpdatedState(confides)
    val talk = remember {
        Talk(Chat(link.confidences.map { said -> said?.map { Remark(it.number, names[it.by].orEmpty(), it.text) } }.stateIn(scope, SharingStarted.Eagerly, null)) { link.confide(it, to) })
    }

    DisposableEffect(chat, confides) {
        talk.only = confides.mapNotNull(names::get)
        chat?.confide(talk.takeIf { confides.isNotEmpty() })
        onDispose { chat?.confide(null) }
    }
}

/** Says which of the [players] nudges the seat here over its [link], beside what is heard and felt of that. */
@Composable
private fun Nudged(link: SeatLink, players: List<Player>) {
    val popUps = LocalPopUps.current ?: return
    val said by rememberUpdatedState(players.associate { it.seat to stringResource(R.string.table_nudged_you, it.name) })

    LaunchedEffect(link) {
        link.nudgedBy.collectLatest { by -> said[by]?.let { popUps.showSnackbar(PopUp(title = null, it, onTouch = {})) } }
    }
}

/** Whether reading how to play is a move of the seat here, as in Mao, which the first [moves] of a game in play tell, though there be none, and null until then. */
@Composable
private fun readingIsAMove(moves: List<Move>?): Boolean? {
    var known by remember { mutableStateOf<Boolean?>(null) }

    if (known == null) known = moves?.contains(Move.Use(Feature.GUIDE))

    return known
}

/** Pops up what [game] is all for, its [goal], with a way to [read][onRead] how it is played, the first time this phone shows it, until it is put away, and says that it is the [first][onFirst]. */
@Composable
private fun FirstGame(game: String, goal: String, onFirst: () -> Unit, onRead: () -> Unit) {
    val popUps = LocalPopUps.current ?: return
    val chat = LocalChat.current
    val firstTime = LocalFirstTime.current
    val wording = LocalWording.current
    val title = stringResource(R.string.how_to_play_first, wording.of(game))
    val action = stringResource(R.string.how_to_play)

    LaunchedEffect(Unit) {
        // Not under the chat, where it would go unseen
        snapshotFlow { chat?.open }.first { it == null }
        if (firstTime("goal.$game")) {
            onFirst()
            popUps.showSnackbar(PopUp(title, wording.of(goal), onRead, mostLines = 3, actionLabel = action, duration = SnackbarDuration.Indefinite))
        }
    }
}

/** The lost line that keeps the player here from playing on: their own, or on the host's phone a guest's. */
@Composable
private fun holdup(role: Role, players: List<Player>, toAct: Set<Seat>, here: Set<Seat>, onWayOut: () -> Unit): Holdup? = when {
    role is Role.Guest && role.returning -> Holdup(stringResource(R.string.reconnecting), stringResource(R.string.leave), onWayOut)

    // Not while the host has a move of its own to make, which is what it should be looking at
    role is Role.Host && here.none { it in toAct } && players.any { it.away && it.seat in toAct } -> Holdup(words = null, stringResource(R.string.table_put_away), onWayOut)

    else -> null
}

@Composable
internal fun Leaving(role: Role, over: Boolean, onStay: () -> Unit) {
    val stay = stringResource(if (over) R.string.stay else R.string.table_stay)

    fun onceClosed(action: () -> Unit) = {
        onStay()
        action()
    }

    when (role) {
        is Role.Runner -> LeaveDialog(
            title = stringResource(R.string.table_end_title),
            text = stringResource(R.string.table_end_text),
            stay = stay,
            leave = stringResource(R.string.table_end),
            onStay = onStay,
            onLeave = onceClosed(role.onEnd),
            instead = listOf(
                stringResource(R.string.table_pause) to onceClosed(role.onPause),
                stringResource(R.string.table_restart) to onceClosed(role.onPlayAgain),
            ),
        )

        is Role.Guest -> LeaveDialog(
            title = stringResource(R.string.leave_title, role.host),
            // A host keeps a seat only through the game it was dealt into
            text = stringResource(R.string.table_guest_leave_text).takeUnless { over || role.watching != null },
            stay = stay,
            leave = stringResource(R.string.leave),
            onStay = onStay,
            onLeave = role.onLeave,
        )
    }
}

/** Alike but for what moves in a pile that is live, which is drawn by itself from the newest snapshot, many times a second. */
private object AlikeButForMarbles : SnapshotMutationPolicy<Snapshot?> {
    override fun equivalent(a: Snapshot?, b: Snapshot?) = a != null && b != null && a.still() == b.still()

    // A move answers the older version as well, since what it is offered is the same
    private fun Snapshot.still() = if (view.piles.none { it.kind.isLive }) this else copy(version = 0, view = view.copy(piles = view.piles.map { if (it.kind.isLive) it.still() else it }))

    private fun PileView.still() = copy(pieces = pieces.map { (it as? Stick)?.copy(out = 0) })
}

/**
 * A seat's [moves], the version it was last [offered][offer] them at, those of them that are [live], and what is to be told of one it makes.
 * Until the offer [isSeen], a second tap on what its own last move was may still be on its way, and is not to set the same aside.
 */
private class Settled(val moves: List<Move>, val offer: Int, val live: List<Move>, val isSeen: Boolean, val onMove: (Move) -> Unit)

/**
 * A new move can be touched once it has been on screen a moment, so that a tap already on its way lands on nothing, or at once on a table that holds none back.
 * None can while a move is shown ahead of the host, since what they would do is for the host to say.
 */
@Composable
private fun settled(snapshot: Snapshot?): Settled {
    val scope = rememberCoroutineScope()
    var offered by remember(snapshot == null) { mutableStateOf(Offered()) }
    var seen by remember(snapshot == null) { mutableIntStateOf(Offered.NONE) }
    var glimpsed by remember(snapshot == null) { mutableIntStateOf(Offered.NONE) }
    val now = if (snapshot == null || snapshot.isAhead) offered else offered.then(snapshot.offeredSince, snapshot.moves, snapshot.prompted)
    // What the phone makes of a premove is made as a tap makes it, so a tap that lands as it goes cannot make it again
    val premoved = snapshot?.queued?.moves?.lastOrNull { move -> snapshot.raced.isEmpty() && snapshot.moves.any { it.covers(move) } }

    SideEffect { offered = now }

    LaunchedEffect(now.offer, premoved) { if (premoved != null) offered = offered.making(premoved) }

    LaunchedEffect(snapshot == null, now.offer) {
        // Not cut short by the next offer, or moves in a game of quick ones would never settle
        scope.launch {
            delay(GLIMPSE_MILLIS)
            glimpsed = now.offer
            delay(SETTLE_MILLIS - GLIMPSE_MILLIS)
            seen = now.offer
        }
    }

    if (snapshot?.isAhead == true) return Settled(snapshot.moves, now.offer, live = emptyList(), isSeen = false, onMove = {})

    val live = if (snapshot?.view?.holdsTaps == false) now.moves else now.live(seen) { glimpsed }

    return Settled(now.moves, now.offer, live, isSeen = now.offer <= seen, onMove = { offered = offered.making(it) })
}

/** How the game ended, over the table as the last [view] has it. What that says comes first, since only the game knows what its result means. */
@Composable
private fun GameOver(outcome: Outcome, players: List<Player>, mine: Set<Seat>, view: TableView, scores: @Composable () -> Unit, next: @Composable () -> Unit) {
    val said = view.notice

    OverTable {
        // What to do next stays in view under it, however long it is
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Text(stringResource(R.string.over_title), style = MaterialTheme.typography.headlineSmall)

            if (said != null) {
                Text(said.about(players.firstOrNull { it.seat == said.seat }?.name, LocalWording.current), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }

            // One place for all is a draw, which the game has mostly said
            if (outcome.places.size > 1 || said == null && players.size > 1) outcome.places.forEachIndexed { place, seats ->
                val names = players.filter { it.seat in seats }.joinToString { it.name }
                val ordinal = nth(place).let { if (place in outcome.tied) stringResource(R.string.over_tied, it) else it }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.over_place, ordinal, names),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (seats.any { it in mine }) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    )
                    view.scoreOf(seats)?.let { SmallPrint(listOf(it)) }
                    outcome.tiebreaks[place]?.let { SmallPrint(listOf(stringResource(R.string.over_tiebreak, it))) }
                }
            }

            scores()
        }

        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            next()
        }
    }
}

/** A card over the table, which unless it is covered is still seen, and touched, around it. */
@Composable
private fun OverTable(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f)).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.BottomCenter) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally, content = content)
        }
    }
}

/** Who a game that [holds][Hold] is waiting for, which the host can [go on][onGoOn] without or [pause][onPause], or the seconds left until it goes on. */
@Composable
private fun Held(hold: Hold, players: List<Player>, onGoOn: ((Set<Seat>) -> Unit)?, onPause: () -> Unit) = OverTable {
    val goesOn = hold.goesOn

    if (goesOn != null) {
        val left by goesOn.left()

        Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.held_going_on), style = MaterialTheme.typography.titleMedium)
            Text("${goesOn.seconds(left).coerceAtLeast(1)}", style = MaterialTheme.typography.displayMedium)
        }
    } else {
        val names = players.filter { it.seat in hold.awaiting }.map { it.name }

        HeldFor(pluralStringResource(R.plurals.table_offline, names.size, allOf(names)))
        Text(stringResource(if (onGoOn == null) R.string.held_until_back else R.string.held_or_without), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (onGoOn != null) {
            Buttons(alignment = Alignment.CenterHorizontally) {
                OutlinedButton(onClick = onPause) { Text(stringResource(R.string.table_put_away)) }
                Button(onClick = { onGoOn(hold.awaiting) }) { Text(pluralStringResource(R.plurals.held_go_on, names.size, allOf(names))) }
            }
        }
    }
}

/** Read out as it comes, since what the table says of that itself may be covered. */
@Composable
private fun HeldFor(why: String) = Text(why, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)

/** Says over a table that is covered what it else would itself. */
@Composable
private fun Reconnecting(onLeave: () -> Unit) = OverTable {
    HeldFor(stringResource(R.string.reconnecting))
    OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.leave)) }
}

@Composable
private fun WhatNext(role: Role, isAlone: Boolean, onLeave: () -> Unit, onStats: (() -> Unit)?, onAside: () -> Unit) {
    role.next.forEach { Text(it, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
    if (role is Role.Guest) {
        Text(if (role.returning) stringResource(R.string.reconnecting) else stringResource(R.string.lobby_waiting, role.host), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }

    // On as few lines as they fit, as on a phone held sideways each takes one from the places above
    Buttons(alignment = Alignment.CenterHorizontally) {
        when (role) {
            is Role.OnePhone -> Choices(R.string.over_again, role.onPlayAgain, R.string.over_done to role.onEnd)
            is Role.Host if isAlone -> Choices(R.string.over_again, role.onPlayAgain, R.string.over_lobby to role.onEnd)
            is Role.Host -> Choices(R.string.over_again, role.onPlayAgain, R.string.over_lobby to role.onEnd, R.string.vote to role.onVote)
            is Role.Guest -> OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.leave)) }
        }

        onStats?.let { TextButton(it) { Text(stringResource(R.string.over_stats)) } }
        LocalPastGames.current?.let { TextButton(it) { Text(stringResource(R.string.history_title)) } }
        TextButton(onAside) { Text(stringResource(R.string.over_aside)) }
        ChatButton()
    }
}

@Composable
private fun Choices(main: Int, onMain: () -> Unit, vararg others: Pair<Int, () -> Unit>) {
    for ((other, onOther) in others) {
        OutlinedButton(onClick = onOther) { Text(stringResource(other)) }
    }
    Button(onClick = onMain) { Text(stringResource(main)) }
}

/** Or says that it [failed], as on a phone that is full, where it must not end the game. */
internal suspend fun Phone.shareLog(log: Sequence<String>, failed: String) = try {
    share("game-log.txt", sequenceOf("Game Night $appVersion") + log)
} catch (_: IOException) {
    say(failed)
}
