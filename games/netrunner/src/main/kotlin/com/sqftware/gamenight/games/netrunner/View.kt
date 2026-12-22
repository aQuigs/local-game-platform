package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.WIDE_PLACE
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.inRows
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats

/** The middle of the table is so many cells across and down, each as wide for its height as a card. */
private const val ACROSS = 96
private const val DOWN = 40

/** How high the name of a server is, at most a piece of ice, and what the Runner draws from and trashes, in the corners on their side. */
private const val NAME = 4
private const val ICE = 9
private const val CORNER = 8

/** The room there is at least to put another piece of ice before a server. */
private const val FRONT = 4

/** How high a card or a piece of ice is that a player is asked about, and where what is beside it starts. */
private const val READ = 34
private const val BESIDE = 42

internal val stackPile = PileId("stack")
internal val heapPile = PileId("heap")

/** As large as the servers are together, under what lies over them. */
private val coverPile = PileId("cover")

/** The piece of ice being met, large, how strong it is, and each of its lines. */
internal val metPile = PileId("met")
private val strengthPile = PileId("strength")
internal fun linePile(line: Int) = PileId("line $line")
internal fun laidPile(index: Int) = PileId("laid out $index")

internal fun handPile(seat: Seat) = PileId("hand", seat)
internal fun ownPile(seat: Seat) = PileId("played", seat)

/** Of a central server, what is in it: a deck, a trash pile, or the identity of whose hand it is. */
internal fun centerPile(server: Int) = PileId(server.serverName)
internal fun rootPile(server: Int) = PileId("root ${server.serverName}")
internal fun namePile(server: Int) = PileId("name of ${server.serverName}")

/** One for each piece of ice, from the innermost out, and the room before them all. */
internal fun icePile(server: Int, at: Int) = PileId("ice $at of ${server.serverName}")
internal fun frontPile(server: Int) = PileId("before ${server.serverName}")
private fun hostPile(server: Int, at: Int) = PileId("on ice $at of ${server.serverName}")

internal fun Card.piece() = ScannedCard(CardSet.NETRUNNER, id, name)

/** Its picture as [by] sees it, who may know what lies face down. */
private fun Table.piece(thing: Thing, by: Side): ScannedCard? = thing.card.piece().takeIf { thing.isUp || by == Side.CORP || thing.number == exposed || end != null }

/** How many tokens lie on it, of which the Runner's tags lie on their identity. */
private fun Table.tokensOn(thing: Thing): Int = thing.run { advanced + counters + credits } + if (thing == identity(Side.RUNNER)) tags else 0
private fun <T> List<T>.positions(of: (T) -> Boolean): Set<Int> = indices.filterTo(mutableSetOf()) { of(this[it]) }

/** What [side] has in front of them: the Runner their identity, then their agendas and all they use, each with what it hosts after it. */
internal fun Table.cardsOf(side: Side): List<Thing> =
    if (side == Side.CORP) scored(side) else listOfNotNull(identity(side)) + scored(side) + things.filter { it.at == Spot.Rig }.flatMap { listOf(it) + hostedOn(it) }

/** What the run, or a question, is about. */
private val Table.aimedAt: Set<Int> get() = setOfNotNull(asked?.question?.about, run?.at, run?.access?.thing)

// The servers

/**
 * Where each of the servers lies, as the Runner sees them: the names at the far end, then what is in each and its ice, out toward the Runner. The Corp sees all of it the other way
 * around, and a place for one more.
 */
private class Ground(private val table: Table, private val by: Side) {
    // The central ones as they lie before the Corp
    val servers = listOf(ARCHIVES, RND, HQ) + table.servers.filter { it.isRemote } + if (by == Side.CORP) listOf(table.nextServer) else emptyList()

    private val wide = minOf(ACROSS / servers.size, WIDE_PLACE * ICE + 4)
    private fun left(server: Int) = (ACROSS - wide * servers.size) / 2 + wide * servers.indexOf(server)

    /** How high ice is for all of it to have room, clear of what lies in the corners. */
    private val ice = (minOf((wide - 1) / WIDE_PLACE, ICE) downTo 1).firstOrNull { ice ->
        servers.all { front(it, ice) + (if (by == Side.CORP) FRONT else 0) <= deep(it) }
    } ?: 1

    /** How far out a server may reach. */
    private fun deep(server: Int) = DOWN - if (left(server) < CORNER || left(server) + wide > ACROSS - CORNER) CORNER else 0

    private fun front(server: Int, ice: Int = this.ice) = NAME + upright(ice) + 1 + table.ice(server).size * (ice + 1)

    /** How high, and so how wide, a card stands that is as large as such a piece of ice. */
    private fun upright(ice: Int) = ice * 7 / 5

    private fun cell(column: Int, row: Int, columns: Int, rows: Int) = bare(column, if (by == Side.CORP) DOWN - row - rows else row, columns, rows)

    fun name(server: Int) = cell(left(server), 0, wide, NAME - 1)
    fun corner(isLeft: Boolean) = cell(if (isLeft) 0 else ACROSS - CORNER, DOWN - CORNER, CORNER, CORNER)

    /** Leaves room for upgrades beside it, if there are any. */
    fun center(server: Int) = upright(ice).let { cell(left(server) + if (table.root(server).isEmpty()) (wide - it) / 2 else 0, NAME, it, it) }

    /** One card in the middle, or several each on the one before. */
    fun root(server: Int): PilePlace.Cell {
        val high = upright(ice)
        val many = table.root(server).size
        val beside = center(server)

        return when {
            !server.isRemote -> cell(beside.column + beside.columns, NAME, left(server) + wide - beside.column - beside.columns, high)
            many < 2 -> cell(left(server) + (wide - high) / 2, NAME, high, high)
            else -> minOf(high, (wide - 1) * 2 / 3).let { cell(left(server), NAME, wide - 1, it) }
        }
    }

    fun ice(server: Int, at: Int) = cell(left(server) + (wide - WIDE_PLACE * ice) / 2, NAME + upright(ice) + 1 + at * (ice + 1), WIDE_PLACE * ice, ice)
    fun front(server: Int) = front(server, ice).let { cell(left(server), it, wide, maxOf(deep(server) - it, 1)) }

    /** Over the far half of a piece of ice. */
    fun hosted(server: Int, at: Int) = ice(server, at).run { bare(column + rows, row + 1, columns - rows, rows - 1) }
}

internal fun lying(id: PileId, label: String, pieces: List<ScannedCard?>, cell: PilePlace.Cell, deck: Deck, layout: PileLayout = PileLayout.STACK, kind: PieceKind = PieceKind.CARD) =
    PileView(id, label, layout, pieces, cell, kind = kind, deck = deck)

/** With all that is to be told of these [things] of the Corp's, which it knows even while they lie face down. */
private fun PileView.with(things: List<Thing>, table: Table) = copy(
    faded = things.positions { !it.isUp },
    glow = things.positions { it.number in table.aimedAt }.associateWith { Glow.THREATENED },
    counters = things.indices.associateWith { table.tokensOn(things[it]) }.filterValues { it > 0 },
)

/** How many there are of the cards squared up here. */
private fun PileView.counted() = copy(counters = if (pieces.isEmpty()) emptyMap() else mapOf(pieces.lastIndex to pieces.size))

private fun Table.trashOf(side: Side, by: Side): List<ScannedCard?> =
    this[side].trash.map { (card, isUp) -> card.piece().takeIf { isUp || by == Side.CORP || end != null } } + listOfNotNull(playing?.takeIf { it.side == side }?.piece())

private fun Table.inMiddle(by: Side): List<PileView> {
    val ground = Ground(this, by)
    val isAtServer = run?.run { at == null && access?.thing == null } == true

    return ground.servers.flatMap { server ->
        val center = when (server) {
            HQ -> listOfNotNull(identity(Side.CORP)).let { lying(centerPile(HQ), "HQ", it.map { corp -> corp.card.piece() }, ground.center(HQ), Deck.CORP).with(it, this) }
            RND -> lying(centerPile(RND), "R&D", corp.deck.map { null }, ground.center(RND), Deck.CORP).counted()
            ARCHIVES -> lying(centerPile(ARCHIVES), "Archives", trashOf(Side.CORP, by), ground.center(ARCHIVES), Deck.CORP).counted().copy(faded = corp.trash.positions { !it.isUp })
            else -> null
        }?.run { if (isAtServer && run?.server == server) copy(glow = mapOf(pieces.lastIndex to Glow.THREATENED).filterKeys { it >= 0 }) else this }
        val inRoot = root(server)
        val root = lying(rootPile(server), if (server.isRemote) server.serverName else "", inRoot.map { piece(it, by) }, ground.root(server), Deck.CORP, PileLayout.FAN).with(inRoot, this)
        val ice = ice(server).flatMapIndexed { at, ice ->
            val (hosted, marks) = hostedOn(ice) to marking(ice)
            val lies = lying(icePile(server, at), "Ice", listOf(piece(ice, by)), ground.ice(server, at), Deck.CORP, kind = PieceKind.WIDE_CARD).with(listOf(ice), this)

            listOf(lies) + if (hosted.isEmpty() && marks.isEmpty()) emptyList() else {
                // A card that marks it lies elsewhere
                listOf(lying(hostPile(server, at), "On it", (hosted.map { it.card } + marks).map { it.piece() }, ground.hosted(server, at), Deck.RUNNER, PileLayout.SPREAD).with(hosted, this).copy(faded = marks.indices.map { hosted.size + it }.toSet()))
            }
        }
        val front = if (by == Side.CORP) lying(frontPile(server), "", emptyList(), ground.front(server), Deck.CORP, kind = PieceKind.WIDE_CARD) else null

        listOfNotNull(front, Panel(PanelMake.PLAIN, if (server == nextServer) "New server" else server.serverName).at(ground.name(server), namePile(server)), center, root.takeIf { server.isRemote || inRoot.isNotEmpty() }) + ice
    } + lying(stackPile, "Stack", runner.deck.map { null }, ground.corner(isLeft = true), Deck.RUNNER).counted() + lying(heapPile, "Heap", trashOf(Side.RUNNER, by), ground.corner(isLeft = false), Deck.RUNNER)
}

// What lies over them

private fun PilePlace.Cell.over() = copy(shade = Shade.CHOICE)

/** Cards that lie over the servers for [by] alone, each with what picking it answers, if anything. */
private fun Table.laidOut(by: Side): List<Pair<Card, Pick?>> {
    if (opening != null) return if (by in opening) emptyList() else identities(by).mapIndexed { at, card -> card to Pick.Laid(at) }
    val question = asked?.question
    val isAsked = question?.by == by
    if (question != null && (isAsked || question.by == null) && question.cards.isNotEmpty()) return question.cards.mapIndexed { at, card -> card to Pick.Laid(at) }

    // What lies before another is too small there to be picked from, and a program of theirs on ice would lie under the rest
    val theirs = question?.options?.takeIf { isAsked }.orEmpty().mapNotNull { pick -> (pick as? Pick.It)?.let { this[it.number] }?.takeIf { it.card.side != by }?.let { it to pick } }
    if (theirs.any { (thing) -> isInRig(thing.at) }) return theirs.map { (thing, pick) -> thing.card to pick }

    // The Corp misses a card of its hand
    return listOfNotNull(run?.access?.card?.takeIf { (by == Side.RUNNER || run.server == HQ || it.does.isRevealed) && !isAsked }?.let { it to null })
}

/** All that lies over the servers for [by], which is as large as they are: what is [laidOut], or for the Runner the ice they meet. */
private fun Table.over(by: Side): List<PileView> {
    if (end != null) return emptyList()
    val laid = laidOut(by)
    val over = if (laid.isNotEmpty()) {
        laid.zip(inRows(listOf(laid.size), ACROSS, DOWN)).mapIndexed { index, (card, cell) -> lying(laidPile(index), "", listOf(card.first.piece()), cell.over(), if (by == Side.CORP) Deck.CORP else Deck.RUNNER) }
    } else {
        met?.takeIf { by == Side.RUNNER }?.let { met(it, checkNotNull(run?.encounter)) } ?: return emptyList()
    }

    return over + lying(coverPile, "", emptyList(), bare(0, 0, ACROSS, DOWN).over(), Deck.CORP)
}

private fun Table.met(ice: Thing, met: Encounter): List<PileView> {
    val top = (DOWN - READ) / 2
    val lines = ice.card.subroutines
    val high = minOf((READ - top * 2) / lines.size, READ / 4)

    return listOf(
        lying(metPile, ice.card.name, listOf(ice.card.piece()), bare(top, top, READ, READ).over(), Deck.CORP).copy(counters = mapOf(0 to tokensOn(ice)).filterValues { it > 0 }),
        Panel(PanelMake.PLAIN, "Strength ${strength(ice)}").at(bare(BESIDE, top, ACROSS - BESIDE - 1, top * 2).over(), strengthPile),
    ) + lines.mapIndexed { line, says ->
        Panel(PanelMake.PLAIN, says.readable).at(bare(BESIDE, top * 3 + high * line, ACROSS - BESIDE - 1, high - 1).over(), linePile(line), isFaded = line in met.broken || met.firing != null && line != met.firing)
    }
}

/** As it is printed, in words. */
private val String.readable: String get() = replace("[click]", "a click").replace("[credit]", "¢").removeSuffix(".")

// The table as each side sees it

internal fun Table.seen(seat: Seat): TableView {
    val by = side(seat)

    return TableView(
        inMiddle(by) + over(by) + listOf(seat, seat.other).map { PileView(ownPile(it), "", PileLayout.ROW, cardsOf(side(it)).map { thing -> thing.card.piece() } + listOfNotNull(installing?.piece().takeIf { _ -> side(it) == Side.RUNNER }), deck = Deck.RUNNER).with(cardsOf(side(it)), this).copy(glow = emptyMap()) } +
            PileView(handPile(seat), "", PileLayout.SPREAD, this[by].hand.map { it.piece() }, deck = if (by == Side.CORP) Deck.CORP else Deck.RUNNER),
        notice = said,
        facts = seats(sides.size).flatMap { whose -> factsOf(side(whose), isOwn = whose == seat).map { Fact(it, seats = setOf(whose)) } } + Fact(detail),
        ask = when {
            end != null -> ""
            opening != null -> "Pick a deck".takeIf { by !in opening }.orEmpty()
            asked != null -> asked.question.takeIf { it.by == by }?.says.orEmpty()
            turn.side != by -> ""
            else -> if (turn.clicks > 0) "Spend a click" else "No clicks left"
        },
        deck = Deck.CORP,
    )
}

internal fun counted(many: Int, what: String): String = Count(many, what, "${what}s").toString()

private fun Table.factsOf(side: Side, isOwn: Boolean): List<String> {
    if (opening != null) return emptyList()
    val isRunner = side == Side.RUNNER
    val name = capitalized(side.name).takeIf { !isOwn }
    // Whoever is flatlined, out of cards or resigns loses whatever the score, which would be taken for the result
    if (end != null && points(end.winner) < Table.WINS_AT) return listOfNotNull(name)

    return listOfNotNull(
        name,
        counted(points(side), "point"),
        "${this[side].credits}¢",
        run?.credits?.takeIf { isRunner && it > 0 }?.let { "$it¢ for this run" },
        counted(this[side].hand.size, "card").takeIf { !isOwn },
        "link $link".takeIf { isRunner && link > 0 },
        "memory $memoryUsed of $memory".takeIf { isRunner && isOwn && run?.encounter == null },
        counted(tags, "tag").takeIf { isRunner && tags > 0 },
        "$brain brain damage".takeIf { isRunner && brain > 0 },
        "$badPublicity bad publicity".takeIf { !isRunner && badPublicity > 0 },
        corp.trash.count { !it.isUp }.takeIf { !isRunner && !isOwn && it > 0 }?.let { "$it face down in Archives" },
    ) + rig.filter { isRunner && run?.encounter != null && it.card.strength != null && strength(it) != it.card.strength }.map { "${it.card.name} at ${strength(it)}" }
}

private val Table.said: Notice get() {
    val agenda = won?.let { this[it] } ?: return Notice(told)
    val by = (agenda.at as Spot.Scored).by

    return Notice("${if (by == Side.CORP) "scores" else "steals"} ${counted(agenda.card.points, "point")}!", seat(by), Sound.CHEER)
}

/** What goes on, for both to read, who are told nothing that only one of them knows. */
private val Table.told: String get() {
    val (corp, runner) = Side.entries.map { seat(it).named }
    val met = met
    val near = run?.at?.let { this[it] }
    val access = run?.access

    return when {
        end != null -> end.how
        opening != null -> "Everyone picks a deck"
        asked?.deed == Deed.Deals -> "Everyone draws five cards"
        asked != null && asked.question.by == null && asked.question.cards.isNotEmpty() -> "${seat(turn.side).named} shows ${asked.question.cards.single().name}"
        exposed != null -> "$runner exposes ${this[exposed]?.card?.name}"
        met != null -> run?.encounter?.firing?.let { "${met.card.name}: ${met.card.subroutines[it].substringBefore(" - ").readable}" } ?: "$runner encounters ${met.card.name}"
        access != null -> "$runner accesses " + if (access.thing == null && run.server != ARCHIVES && !access.card.does.isRevealed) "a card in ${run.server.serverName}" else access.card.name
        near != null -> "$runner approaches ${if (near.isUp) near.card.name else "a piece of ice"}"
        run != null -> "$runner runs on ${run.server.serverName}"
        playing != null -> "${seat(playing.side).named} plays ${playing.name}"
        else -> "${seat(turn.side).named}'s turn"
    }
}

private val Table.detail: String get() = when {
    opening != null || end != null -> ""
    trace != null -> "Trace $trace against link $link"
    else -> listOfNotNull(
        run?.let { "On ${it.server.serverName}" },
        run?.at?.let { this[it] }?.takeIf { it.isUp }?.let { "strength ${strength(it)}" },
        turn.clicks.takeIf { it > 0 }?.let { "${counted(it, "click")} left" },
    ).joinToString(" · ")
}

/** Where [thing] lies for [by], if anywhere. */
internal fun Table.placeOf(thing: Thing): PiecePlace {
    val at = thing.at
    val host = (at as? Spot.On)?.let { this[it.number] }?.takeIf { it.isIce }

    return when {
        host != null -> PiecePlace(checkNotNull(host.server).let { hostPile(it, ice(it).indexOf(host)) }, hostedOn(host).indexOf(thing))
        at is Spot.Ice -> PiecePlace(icePile(at.server, ice(at.server).indexOf(thing)), 0)
        at is Spot.Root -> PiecePlace(rootPile(at.server), root(at.server).indexOf(thing))
        at == Spot.Before && thing.card.side == Side.CORP -> PiecePlace(centerPile(HQ), 0)
        else -> (if (at is Spot.Scored) at.by else Side.RUNNER).let { PiecePlace(ownPile(seat(it)), cardsOf(it).indexOf(thing)) }
    }
}

/** The place of the card laid out for [by] that answers so, if one does. */
internal fun Table.laidFor(by: Side, pick: Pick): PiecePlace? = laidOut(by).indexOfFirst { it.second == pick }.takeIf { it >= 0 }?.let { PiecePlace(laidPile(it), 0) }
