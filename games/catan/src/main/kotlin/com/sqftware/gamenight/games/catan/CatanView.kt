package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.named

// Where each kind starts on Catan's token sheet, after the numbers
private const val ROBBER = 10
private const val HARBORS = 11
private const val BUILDINGS = 23
private const val MARKERS = 41

// And on that of Seafarers, after a ship in each color
private const val PIRATE = 6
private const val CHIT = 8
private const val MARKS = 9
private const val LANDINGS = 12
private const val WARSHIPS = 18

private fun token(picture: Int, name: String, turn: Int = 0, sheet: TokenSheet = TokenSheet.CATANTOKENS) = Token(sheet.picture(picture), name, turn)

private fun numbered(number: Int) = token((2..12).filter { it != 7 }.indexOf(number), "$number")

internal val robberToken = token(ROBBER, "Robber")
private val pirateToken = token(PIRATE, "Pirate", sheet = TokenSheet.SEAFARERTOKENS)
private val chitToken = token(CHIT, "1 point", sheet = TokenSheet.SEAFARERTOKENS)
private val tradeToken = chitToken.copy(name = "Trade token")
private val clothToken = chitToken.copy(name = "Cloth")
private val lairToken = chitToken.copy(name = "Pirates")

/** A circle in that [color], for what it marks. */
internal fun circleToken(color: Color, what: String) = token(LANDINGS + color.ordinal, "${color.title} $what", sheet = TokenSheet.SEAFARERTOKENS)

/** The ship of a harbor with what it trades on its sail, drawn as most are or [isOver] the other way round. */
internal fun trading(resource: Resource?, turn: Int = 0, isOver: Boolean = false) =
    token(HARBORS + 2 * (resource?.let { it.ordinal + 1 } ?: 0) + (if (isOver) 1 else 0), if (resource == null) "3:1 harbor" else "2:1 ${resource.word.lowercase()} harbor", turn)

internal fun piece(color: Color, build: Build, turn: Int = 0) = "${color.title} ${build.title.lowercase()}".let { name ->
    when (build) {
        Build.ROAD, Build.SETTLEMENT, Build.CITY -> token(BUILDINGS + 3 * color.ordinal + build.ordinal, name, turn)
        Build.SHIP -> token(color.ordinal, name, turn, TokenSheet.SEAFARERTOKENS)
        Build.BRIDGE -> bridgeToken(color, turn)
        Build.RIDER -> riderToken(color)
        else -> knightly(color, build)
    }
}

/** A city that is one no more lies on its side, as does whatever [isConquered]. */
private fun piece(color: Color, building: Building, isConquered: Boolean) =
    piece(color, if (building.isCity || building.isToppled) Build.CITY else Build.SETTLEMENT, turn = if (building.isToppled || isConquered) 90 else 0)

/** A ship on its side, where one that stands is turned so far. */
private fun warship(color: Color, turn: Int) = token(WARSHIPS + color.ordinal, "${color.title} warship", turn, TokenSheet.SEAFARERTOKENS)

/** What marks whose turn it is and who plays after them in it, where 5 or 6 players are paired. */
internal fun CatanState.stone(seat: Seat) = paired?.let { listOf(roller, it).indexOf(seat) }?.takeIf { it >= 0 }?.let { token(MARKERS + it, "Player ${it + 1}") }

internal val CatanState.frame get() = Frame.of(island, own)

/** The island, the bank and the dice alike for every seat, and each seat's hand and development cards face up only to its own player until the game is over. */
internal fun CatanState.seenBy(viewer: Seat): TableView {
    val shown = shownTo(viewer)
    // The bank first, since a pile is looked up from the front
    val board = bank() + dicePiles() + eventPiles() + island.terrain.map { (hex, terrain) -> frame.tile(hex, terrain, own.tile(hex)) } + numbers() + waiting() + harbors() + extras() + chits() + corners(reach) + sides(reach)
    val theirs = seats.flatMap { seat(it, viewer) }.map { if (it.id == shown) it.heldOut() else it }

    return TableView(board + theirs, ending?.word ?: notice, facts(), deck = Deck.RESOURCE, board = frame.printed, ask = ask(viewer))
}

/** For the mover to take from. */
private fun PileView.heldOut() = copy(id = Piles.heldOut, layout = PileLayout.ROW, place = PilePlace.Owned(id.seat!!))

/** The number on each hex, beside another where there is one, with the robber standing on it, and the desert or the sea only while the robber or the pirate is there or may go there. */
private fun CatanState.numbers(): List<PileView> {
    val open = if (phase == Phase.Robbing || (phase as? Phase.Aside)?.isOnLand == true) island.open + pirateTargets() else emptySet()

    return island.terrain.filterKeys { it in island.numbers || it == robber || it == pirate || it in open }.map { (hex, terrain) ->
        val pieces = listOfNotNull(island.numbers[hex]?.let { if (hex in own.conquered) coveredToken else numbered(it) }, robberToken.takeIf { hex == robber }, pirateToken.takeIf { hex == pirate })

        PileView(Piles.number(hex), island.numbers[hex]?.toString() ?: terrain.title, PileLayout.STACK, pieces, frame.number(hex, beside = if (hex in island.also) -1 else 0, below = hex in (own as? Invasion)?.barbarians.orEmpty()), kind = PieceKind.TOKEN)
    } + island.also.map { (hex, number) -> pile(Piles.also(hex), "$number", numbered(number), frame.number(hex, beside = 1)) }
}

/** The robber beside the board. */
private fun CatanState.waiting() = listOfNotNull(pile(Piles.robber, "Robber", robberToken, frame.robber).takeIf { robber == null && scenario.hasRobber })

/** With where the mover may put the one it is to place: on the coast, since out where they would lie, those of a bay are too close to tell apart. */
private fun CatanState.harbors(): List<PileView> {
    val placed = island.harbors.map { (side, resource) -> frame.harbor(island, side, resource) }
    if (phase !is Phase.Harboring) return placed

    return placed + harborSides.map { side ->
        val next = frame.harbor(island, side, phase.harbor)

        if (next.id == aimed) next.copy(faded = next.pieces.indices.toSet()) else next.copy(pieces = emptyList(), place = frame.quay(side))
    }
}

/** What only its scenario has on the table. */
private fun CatanState.extras(): List<PileView> = when (own) {
    is Tribe -> gifts(own)
    is Cloth -> villages(own)
    is Wonders -> wonders(own)
    is Pirates -> fortresses(own)
    is Realm -> realmPiles(own)
    is Fishery -> fisheryPiles(own)
    is Invasion -> invasionPiles(own)
    is Wagons -> wagonPiles(own)
    is Caravans -> caravanPiles(own)
    is Rivers, Plain -> emptyList()
}

/** What the forgotten [tribe] still has for whoever comes to it. */
private fun CatanState.gifts(tribe: Tribe): List<PileView> = tribe.chits.map { side -> pile(Piles.gift(side), "Point", chitToken, frame.gift(side)) } +
    tribe.cards.keys.map { side -> PileView(Piles.gift(side), "Development card", PileLayout.STACK, listOf(null), frame.gift(side, isCard = true), deck = Deck.DEVELOPMENT) }

/** Each village of the tribe that trades cloth, what it has left, and what the supply has, where the Longest Road is not to be won. */
private fun CatanState.villages(cloth: Cloth): List<PileView> = cloth.villages.flatMap { (corner, village) ->
    listOf(
        pile(Piles.village(corner), "Village", numbered(village.number), frame.village(corner)),
        counted(Piles.cloth(corner), clothToken, village.cloth, PileLayout.SPREAD, frame.cloth(corner, island.barren)),
    )
} + counted(Piles.supply, clothToken, cloth.supply, PileLayout.SPREAD, frame.specials.first())

/** The card of each wonder with its builder's ship and how far it has come on it, and what marks the corners where two of them are built, and while everyone sets up the rest where nobody starts. */
private fun CatanState.wonders(wonders: Wonders): List<PileView> = wonders.run {
    val row = CardRow(frame.printed, CARD_ROWS.getValue(island.widest), works.size)

    works.flatMapIndexed { at, work ->
        val title = work.wonder.title

        listOf(
            pile(Piles.wonder(at), title, card(work.wonder), row.card(at), PieceKind.SECTION),
            pile(Piles.builder(at), "$title's builder", work.builder?.let { piece(color(it), Build.SHIP) }, row.ship(at)),
        ) + listOfNotNull(work.levels.takeIf { it > 0 }?.let { level -> pile(Piles.level(at), "$title's level", chitToken.copy(name = "Level $level"), row.level(at, level)) })
    } + closed.filter { it !in buildings && (it in strait || it in wasteland || !isSetUp) }.map { corner ->
        pile(Piles.mark(corner), "Mark", if (corner in strait) marks[0] else if (corner in wasteland) marks[1] else marks[2], frame.mark(corner))
    }
}

/** Each seat's circle, until it settles there, its fortress, as a settlement on a chit for each lair, with how many are left, and what marks where the fleet raids nobody. */
private fun CatanState.fortresses(pirates: Pirates): List<PileView> = buildList {
    for ((color, quest) in colors.zip(pirates.quests)) {
        if (quest.landing !in buildings) add(pile(Piles.mark(quest.landing), "Landing", circleToken(color, "landing"), frame.mark(quest.landing)))
        if (quest.lairs > 0) {
            add(counted(Piles.chits(quest.fortress), lairToken, quest.lairs, PileLayout.SPREAD, frame.chits(quest.fortress)))
            add(pile(Piles.corner(quest.fortress), "Fortress", piece(color, Build.SETTLEMENT), frame.building(quest.fortress)))
        }
    }

    pirates.calm?.takeIf { it != pirate }?.let { add(pile(Piles.calm, "No raids here", marks[2].copy(name = "No raids here"), frame.number(it))) }
}

internal fun card(wonder: Wonder) = Token(TokenSheet.WONDERCARDS.picture(wonder.ordinal), wonder.title)

private val marks = listOf("Purple square", "Brown square", "Nobody starts here").mapIndexed { at, name -> token(MARKS + at, name, sheet = TokenSheet.SEAFARERTOKENS) }

/** One thing, or the place for it. */
internal fun pile(id: PileId, label: String, token: Token?, place: PilePlace, kind: PieceKind = PieceKind.TOKEN) = PileView(id, label, PileLayout.STACK, listOfNotNull(token), place, kind = kind)

/** So many alike, as one of them with how many there are. */
internal fun counted(id: PileId, token: Token, count: Int, layout: PileLayout, place: PilePlace) =
    PileView(id, "", layout, listOfNotNull(token.takeIf { count > 0 }), place, kind = PieceKind.TOKEN, counts = listOf(count).filter { it > 0 })

/** In its place for its own player, and with what else lies before that seat for the others. */
internal fun PileView.before(isOwn: Boolean) = if (isOwn) this else copy(layout = PileLayout.ROW, place = PilePlace.AtSeat)

/** One of each of these with how many there are, for its player to take from. */
internal fun supply(id: PileId, label: String, tokens: List<Token>, counts: List<Int>, place: PilePlace) =
    PileView(id, label, PileLayout.SUPPLY, tokens, place, kind = PieceKind.TOKEN, faded = counts.indices.filterTo(mutableSetOf()) { counts[it] == 0 }, counts = counts)

/** Under each settlement that earned any. */
private fun CatanState.chits() = buildings.filterValues { it.chits > 0 }.map { (corner, building) ->
    PileView(Piles.chits(corner), "Points", PileLayout.STACK, List(building.chits) { chitToken }, frame.chits(corner), kind = PieceKind.TOKEN)
}

/** Only where something stands or the mover may build now. */
private fun CatanState.corners(reach: Set<PileId>): List<PileView> = island.corners.filter { !isEmpty(it) || Piles.corner(it) in reach }.map { corner ->
    val isAimed = Piles.corner(corner) == aimed
    val building = if (isAimed) Building(turn, isCity = placing(turn) == Build.CITY) else buildings[corner]
    val knight = (own as? Realm)?.knights?.get(corner)
    val pieces = listOfNotNull(building?.let { piece(color(it.seat), it, isConquered(corner)) } ?: knight?.let(::token))
    // An active knight stays active as it is promoted
    val rising = knight?.takeIf { it.seat == turn && it.isActive && !it.isGreatest }?.promoted

    PileView(Piles.corner(corner), "Corner", PileLayout.STACK, pieces, frame.building(corner), kind = PieceKind.TOKEN, faded = if (isAimed) setOf(0) else emptySet(), turned = rising?.let { mapOf(suppliedAt(it.build) to token(it)) }.orEmpty())
}

/** Which of the pieces that the mover may put on the board one for [build] is: the only one while that is all it may place, or else by its place in the supply. */
private fun CatanState.suppliedAt(build: Build) = if (placing(turn) != null) 0 else scenario.builds.indexOf(build)

/** Likewise, each empty one with what the mover may put there lying as it would, by its place in the supply, or first as the one piece to place. A coast has a place for a road and one for a ship. */
private fun CatanState.sides(reach: Set<PileId>): List<PileView> = scenario.routes.flatMap { build ->
    island.sides(build).filter { routes[it]?.build == build || Piles.route(it, build) in reach }.map { side ->
        val owner = routes[side]?.seat
        val isWarship = (own as? Pirates)?.warships?.contains(side) == true
        val isDamaged = routes[side]?.isDamaged == true
        val turned = frame.turn(side, build) + if (isDamaged) 90 else 0
        val kind = pieceOn(side, build)
        fun lying(seat: Seat) = piece(color(seat), kind, turned)
        val there = owner?.let { if (isWarship) warship(color(it), turned) else lying(it).run { if (isDamaged) copy(name = "Damaged ${name.lowercase()}") else this } }

        PileView(
            Piles.route(side, build), kind.title, PileLayout.STACK, listOfNotNull(there), if (isWarship) frame.warship(side) else frame.route(side, build), kind = PieceKind.TOKEN,
            turned = if (owner != null) emptyMap() else if (phase is Seconding) seconds.withIndex().filter { it.value.second == kind }.associate { (at, next) -> at to lying(next.first) } else mapOf(suppliedAt(kind) to lying(turn)),
        )
    }
}

/** The bank's stacks, the development cards yet to be bought, what the mover asks for, and each award while no player has it, with a road on it of a neutral color that does. */
private fun CatanState.bank(): List<PileView> {
    val stacks = scenario.kinds.cards.mapIndexed { at, resource -> PileView(Piles.stack(resource), resource.word, PileLayout.STACK, List(bank(resource)) { resource.card }, frame.bank[at]) }
    val honors = listOf(Triple(Print.LONGEST_ROAD, Piles.longest, longest), Triple(Print.LARGEST_ARMY, Piles.largest, largest)).zip(frame.specials) + (Triple(Print.HARBORMASTER, Piles.harbormaster, harbormaster) to frame.harbormaster)

    return stacks + listOfNotNull(
        PileView(Piles.deck, "Development cards", PileLayout.STACK, List(deck.size) { null }, frame.bank.last(), deck = Deck.DEVELOPMENT).takeIf { scenario.hasDevelopments },
        PileView(Piles.ask, "Asked for", PileLayout.SPREAD, trade.asked.cards.map { it.card }, frame.asked),
    ) + bankGold() + honors.filter { (award) -> award.first in awards }.flatMap { (award, place) ->
        val (card, id, holder) = award
        val isLeft = holder !in seats

        listOfNotNull(
            PileView(id, if (isLeft) card.word else "", PileLayout.STACK, listOfNotNull(PrintedCard(card).takeIf { isLeft }), place, deck = Deck.DEVELOPMENT),
            holder?.takeIf { isLeft }?.let { PileView(Piles.claimed, "", PileLayout.STACK, listOf(piece(color(it), Build.ROAD, turn = 60)), marking(place), kind = PieceKind.TOKEN) },
        )
    }
}

/** On the board's table, but for the roll for who starts, which each seat rolls in front of it. Dice yet to be rolled are blank, and count no rolls. */
private fun CatanState.dicePiles(): List<PileView> {
    if (phase is Phase.Opening || events != null && !own.needsDice && dice.isEmpty()) return emptyList()

    // Of three, the first two add up to what a card says in their place
    val unused = if (own is Realm && events != null && (events.open != null || dice.isEmpty())) 1 else 0
    val shown = showing(dice) + if (own is Realm) listOf(eventDie()) else emptyList()

    return listOf(PileView(Piles.dice, "Dice", PileLayout.SPREAD, shown.drop(unused), dicePlace, kind = PieceKind.DIE, rolls = dice.drop(unused).map { rolls }))
}

private val CatanState.dicePlace get() = if (events == null) frame.dice else frame.turning.dice

/** Those yet to be turned over, and those that have been this year, the last on top. */
private fun CatanState.eventPiles(): List<PileView> = events?.run {
    listOf(
        PileView(Piles.events, "Event cards", PileLayout.STACK, List(deck.size) { null }, frame.turning.deck, deck = Deck.EVENT),
        PileView(Piles.turned, "Event", PileLayout.STACK, turned.map(::PrintedCard), frame.turning.turned, deck = Deck.EVENT),
    )
}.orEmpty()

private fun showing(faces: List<Int>) = listOf(Dye.YELLOW, Dye.RED).mapIndexed { at, dye -> OddDie(DieShape.LARGE, dye, faces.getOrNull(at)?.toString().orEmpty()) }

/** The pile of another seat that [viewer] is to take from. */
private fun CatanState.shownTo(viewer: Seat) = (phase as? Taking)?.pile?.takeIf { viewer == turn }

private fun CatanState.seat(seat: Seat, viewer: Seat): List<PileView> {
    fun isSeen(pile: PileId) = seat == viewer || isOver || pile == shownTo(viewer)
    // In front of the viewer is the board's bare table, so its roll for who starts lies where the dice do, and its cards there as large as the bank's,
    // which leaves its hand all the width
    val isOwn = seat == viewer
    val layout = if (isOwn) PileLayout.SPREAD else PileLayout.ROW
    fun own(place: PilePlace.Cell, elsewhere: PilePlace = PilePlace.AtSeat) = if (isOwn) place else elsewhere

    val opening = (phase as? Phase.Opening)?.let { phase ->
        PileView(Piles.dice(seat), "Roll", layout, showing(phase.faces[seat.index]), own(dicePlace), kind = PieceKind.DIE, rolls = phase.faces[seat.index].map { phase.times[seat.index] })
    }
    // What stays lies first, since a card that is played is at once seen last
    val played = listOfNotNull(
        Print.LONGEST_ROAD.takeIf { longest == seat },
        Print.LARGEST_ARMY.takeIf { largest == seat },
        Print.HARBORMASTER.takeIf { harbormaster == seat },
    ) + this.own.lasting(seat) + List(knights[seat.index]) { this.own.knight } + this.own.played(this, seat)
    val stone = stone(seat)?.takeIf { isSetUp }?.let { pile(Piles.stone(seat), "", it, own(if (events == null) frame.stone else frame.turning.stone)) }
    val tokens = duel?.takeIf { phase !is Phase.Opening }?.tokens?.getOrNull(seat.index)?.let { count ->
        PileView(Piles.tokens(seat), "", if (isOwn) PileLayout.STACK else PileLayout.ROW, listOf(tradeToken), own(if (events == null) frame.stone else frame.turning.stone), kind = PieceKind.TOKEN, faded = if (count == 0) setOf(0) else emptySet(), counts = listOf(count))
    }
    val fresh = if (isOwn && seat == turn) (heldBy(seat).size - bought until heldBy(seat).size).toSet() else emptySet()

    // Unnamed, as nothing marks where these lie until there is something there
    return listOfNotNull(opening, stone, tokens, if (isOwn) pieces(seat) else null) + listOf(
        PileView(Piles.hand(seat), "", PileLayout.SPREAD, hand(seat).cards.map { if (isSeen(Piles.hand(seat))) it.card else null }),
        PileView(Piles.held(seat), "", layout, heldBy(seat).map { if (isSeen(Piles.held(seat))) PrintedCard(it) else it.back?.let(::PrintedCard) }, own(frame.held), deck = Deck.DEVELOPMENT, faded = fresh),
        PileView(Piles.played(seat), "", layout, played.map(::PrintedCard), own(frame.played), deck = Deck.DEVELOPMENT),
        PileView(Piles.setOut(seat), "", layout, setOutBy(seat).cards.map { it.card.takeIf { isOwn || phase !is Passing } }, own(frame.given, PilePlace.InMiddle)),
    ) + goldPiles(seat, isOwn) + when (this.own) {
        is Tribe -> listOf(
            counted(Piles.won(seat), chitToken, this.own.taken[seat.index], layout, own(frame.won)),
            PileView(Piles.kept(seat), "", layout, this.own.kept[seat.index].map { trading(it) }, own(frame.kept), kind = PieceKind.TOKEN),
        )
        is Cloth -> listOf(counted(Piles.won(seat), clothToken, this.own.bolts[seat.index], layout, own(frame.won)))
        is Realm -> markers(this.own, seat, isOwn)
        is Fishery -> catchPiles(this.own, seat, isOwn)
        is Rivers -> settlerPiles(seat, isOwn)
        is Invasion -> prisonerPiles(this.own, seat, isOwn)
        is Wagons -> loadPiles(this.own, seat, isOwn)
        is Wonders, is Pirates, is Caravans, Plain -> emptyList()
    }
}

/** What is [standing] on the paths, over any road there, with wherever the mover may put or move it now, and what it puts there as it [would] stand, if that is not as it is. */
internal fun CatanState.paths(standing: Map<Side, List<Token>>, would: Map<Side, Token> = emptyMap()): List<PileView> {
    val shown = island.sides.filter { it in standing || Piles.path(it) in reach }
    // So many rings would touch each other
    val isMost = shown.size > island.sides.size / 2

    return shown.map { side ->
        val there = standing[side].orEmpty()

        PileView(
            Piles.path(side), "Path", PileLayout.SPREAD, there, frame.path(side, there.size).run { if (isMost && there.isEmpty()) copy(shade = Shade.GRID) else this }, kind = PieceKind.TOKEN,
            turned = would[side]?.let { mapOf(0 to it) }.orEmpty(),
        )
    }
}

/**
 * A seat's own pieces on the table beside the frame, as large as on the board, each with how many are left, for every build to start from a large target,
 * or in their place the one it must place now, picked already.
 */
private fun CatanState.pieces(seat: Seat): PileView {
    if (phase is Seconding && seat == turn) return supply(Piles.neutral(seat), "Pieces", seconds.map { (its, build) -> piece(color(its), build) }, seconds.map { (its, build) -> left(its, build) }, frame.pieces)

    val placed = (phase as? Phase.Aside)?.takeIf { isUpTo(seat) }?.piece(this, seat) ?: placing(seat)?.let { build -> if (phase is Phase.Harboring) trading(phase.harbor) else piece(color(seat), build) }

    return placed?.let { pile(Piles.placing(seat), "Piece", it, frame.pieces) }
        ?: supply(Piles.supply(seat), "Pieces", scenario.builds.map { piece(color(seat), it) }, scenario.builds.map { left(seat, it) }, frame.pieces)
}

/** Points that everyone can see, and once the game is over all of them, what else its scenario tells, and who would take the trade offered. */
private fun CatanState.facts(): List<Fact> = seats.flatMap { seat ->
    listOfNotNull(
        Fact("Points", "${if (isOver) points(seat) else publicPoints(seat)}", setOf(seat)),
        Fact("Gold", "${gold(seat)}", setOf(seat)).takeIf { scenario.hasGold },
        own.told(this, seat)?.let { (what, count) -> Fact(what, "$count", setOf(seat)) },
        Fact("Accepts", seats = setOf(seat)).takeIf { seat in trade.accepted },
    )
}

private const val AIMED = "Touch it again to place it there"

private fun CatanState.ask(viewer: Seat): String {
    if (isOver) return ""
    if (phase is Phase.Opening) return if (viewer in phase.rolling) "Roll for who starts" else ""
    if (phase is Phase.Discarding) return phase.owed[viewer]?.let { "Give back $it ${if (it == 1) "card" else "cards"}" }.orEmpty()
    if (phase is Phase.Mining) return if (viewer == miner(phase)) phase.owed.getValue(viewer).let { "Take any ${if (it == 1) "card" else "$it cards"} ${phase.why}" } else ""
    if (phase is Phase.Aside) return if (isUpTo(viewer)) phase.ask(this, viewer) else ""
    if (viewer == trade.putTo) return if (mayAccept(viewer)) "Take this trade?" else "You don't have what they ask for"
    if (viewer != turn) return ""

    return when (phase) {
        is Phase.Placing -> when {
            phase.settlement != null -> if (placing(turn) == null) "Place a road or a ship beside it" else "Place a road beside it"
            aimed != null -> AIMED
            else -> "Place a ${placing(turn)!!.title.lowercase()}"
        }
        is Phase.Harboring -> if (aimed != null) AIMED else if (isSetUp) "Place the harbor by a building of yours" else "Place a harbor"
        Phase.Playing -> when {
            !hasRolled -> if (events == null) if (duel?.earlier == null) "Roll the dice" else "Roll again" else if (duel?.earlier == null) "Turn over an event card" else "Turn over another"
            onlyBuilds -> "Build, or end your part"
            !tradesWithAll -> "Trade with the bank and build"
            isOffered && trade.accepted.isEmpty() -> "Touch a player to ask them to trade"
            isOffered -> "Choose whom to trade with"
            else -> own.ask(this).ifEmpty { if (damaged(turn) != null && affords(Build.ROAD.cost)) "Repair your road" else "" }
        }
        Phase.Robbing -> if (pirateTargets().isEmpty()) "Move the robber" else "Move the robber or the pirate"
        is Phase.Stealing -> "Choose whom to steal from"
        is Phase.Plundering -> "Steal from ${phase.victim.named}"
        is Phase.RoadBuilding -> if (damaged(turn) != null) "Repair your road${if (spots.isEmpty()) "" else " or build a ship"}" else scenario.routes.map { it.title.lowercase() }.let { if (phase.left == 1) "Build a free ${it.joinToString(" or ")}" else "Build ${phase.left} free ${it.joinToString(" or ") { each -> "${each}s" }}" }
        is Phase.YearOfPlenty -> if (phase.left == 1) "Take a card from the bank" else "Take ${phase.left} cards from the bank"
        Phase.Monopoly -> "Name a resource to take from everyone"
        else -> ""
    }
}
