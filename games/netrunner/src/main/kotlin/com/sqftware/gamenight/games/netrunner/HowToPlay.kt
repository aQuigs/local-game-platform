package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare

internal val lessons: List<Lesson> get() = listOf(
    Lesson(
        "One of you is the Corp, who scores its agendas, and the other the Runner, who steals them. Whoever has 7 points first wins. " +
            "The Runner also wins when the Corp has to draw and has no cards left, and the Corp when it does the Runner more damage than they have cards in hand.",
        title = "Agendas",
        shows = listOf("priority_requisition", "private_security_force", "hostile_takeover").map(::card).map { Scene(TableView(listOf(it.alone())), if (it.points == 1) "1 point" else "${it.points} points") }
            .let { Illustration(it, "Priority Requisition is worth 3 points, Private Security Force 2 and Hostile Takeover 1.") },
    ),
    Lesson(
        "The Corp's hand is a server, called HQ, and so are its deck, R&D, and its discard pile, Archives. It can start any number of others, to put an agenda or another card in. " +
            "The ice before a server protects it. All that the Corp installs lies face down, where the Runner can only guess what it is, and does nothing until the Corp pays its cost to turn it up, which is called rezzing.",
        title = "Servers",
        shows = Illustration(
            listOf(Side.CORP to "Corp's view", Side.RUNNER to "Runner's view").map { (by, caption) -> Scene(example.serverAs(by), caption) },
            "Server 1 has an agenda in it and two pieces of ice before it. The Corp sees what is face down there, and the Runner only the ice that has been turned up.",
        ),
    ),
    Lesson(
        "The Corp's turn starts with drawing a card. Then it has 3 clicks. With one it can take 1¢, draw a card, install a card, play an operation, or pay 1¢ to put a token on an agenda in a server. " +
            "An agenda with as many tokens as the number in its top corner can be scored, which takes no click. All 3 clicks together take every virus counter away. The Corp keeps no more than 5 cards at the end of its turn.",
        title = "The Corp's turn",
        shows = Illustration(
            listOf(0 to "Installed", 1 to "Advanced", 2 to "Scored").map { (tokens, caption) -> Scene(example.advanced(tokens), caption) },
            "Hostile Takeover asks for 2 tokens. It is installed, then advanced twice, and then scored.", inOrder = true,
        ),
    ),
    Lesson(
        "The Runner has 4 clicks. With one they can take 1¢, draw a card, play an event, install a card or make a run. " +
            "Programs, such as icebreakers, take up memory, of which there is 4 to start with. The Runner keeps no more than 5 cards at the end of their turn.",
        title = "The Runner's turn",
    ),
    Lesson(
        "A run goes past the ice of one server, from the outside in. The Corp may turn up each piece as the Runner comes to it. The Runner then breaks its lines with an icebreaker, for what that asks, and every line that is not broken happens, from the top down. " +
            "Between two pieces the Runner may give up the run. Past all of the ice, they look at what is in the server: all of it, but in R&D only the top card, and in HQ one at random. They steal any agenda, and may pay the number in the bottom corner of another card to trash it.",
        title = "Running",
        shows = running,
    ),
    Lesson(
        "An icebreaker breaks only one kind of ice: a fracter breaks barriers, a decoder code gates, a killer sentries, and an AI any kind. It must be at least as strong as the ice, and most can be made stronger for a price.",
        title = "Icebreakers",
        shows = listOf(Triple("wall_of_static", "corroder", "Barrier"), Triple("enigma", "gordian_blade", "Code gate"), Triple("rototurret", "ninja", "Sentry"))
            .map { (ice, breaker, kind) -> Scene(TableView(listOf(ice, breaker).mapIndexed { column, id -> card(id).alone(column) }), kind) }
            .let { Illustration(it, "Corroder breaks barriers such as Wall of Static, Gordian Blade code gates such as Enigma, and Ninja sentries such as Rototurret.") },
    ),
    Lesson(
        "Each damage takes a card at random from the Runner's hand, and brain damage also lets them keep one card fewer for the rest of the game. " +
            "While the Runner has a tag, the Corp can use some cards against them, and can pay a click and ${TAG_COST}¢ to trash one of their resources. The Runner can pay as much to remove a tag.",
        title = "Damage and tags",
    ),
    Lesson("Tap a server or a card on the table to see what you can do with it, or hold any card for a closer look."),
)

/** So many cells of a picture are as wide as a card, and as high. */
private const val CARD = 6

private fun Card.alone(column: Int = 0): PileView = lying(PileId(id), name, listOf(piece()), bare(column * CARD, 0, CARD, CARD), if (side == Side.CORP) Deck.CORP else Deck.RUNNER)

private const val SHOWN = ARCHIVES + 1

/** The Corp has an agenda behind two pieces of ice, of which the inner one is face up, and the Runner what it takes to break in. */
private val example: Table get() {
    val things = listOf(
        "building_a_better_world" to Spot.Before, "kate_mac_mccaffrey" to Spot.Before,
        "hostile_takeover" to Spot.Root(SHOWN), "wall_of_static" to Spot.Ice(SHOWN), "enigma" to Spot.Ice(SHOWN), "gordian_blade" to Spot.Rig, "corroder" to Spot.Rig,
    ).mapIndexed { number, (id, at) -> Thing(number, card(id), at, isUp = id != "hostile_takeover" && id != "enigma") }

    return Table(Player(credits = 9), Player(credits = 9), things, Turn(Side.RUNNER, clicks = 4, phase = Phase.ACTS), born = things.size, seed = 1)
}

private fun Table.thing(id: String): Thing = things.first { it.card.id == id }

/** Only the piles that [are] of interest, as close to the corner as they come. */
private fun TableView.only(are: (PileId) -> Boolean): TableView {
    val kept = piles.filter { are(it.id) }.associateWith { it.place as PilePlace.Cell }
    val (left, top) = kept.values.minOf { it.column } to kept.values.minOf { it.row }

    // A fan would take all of the height below it
    return TableView(kept.map { (pile, cell) -> pile.copy(layout = PileLayout.STACK, place = cell.copy(column = cell.column - left, row = cell.row - top)) })
}

private fun Table.serverAs(by: Side): TableView = seen(seat(by)).only { id -> id == rootPile(SHOWN) || ice(SHOWN).indices.any { id == icePile(SHOWN, it) } }

/** The agenda with so many tokens, or before the Corp once it is scored. */
private fun Table.advanced(tokens: Int): TableView {
    val agenda = thing("hostile_takeover").copy(advanced = tokens)
    val isScored = tokens == agenda.card.advance

    return TableView(listOf(agenda.card.alone().copy(counters = mapOf(0 to tokens).filterValues { it > 0 && !isScored }, faded = if (isScored) emptySet() else setOf(0))))
}

/** Past Enigma, which the Corp turns up, and Wall of Static to the agenda. */
private val running: Illustration get() {
    val comes = example.after(Action.Runs(SHOWN))
    val meets = comes.goesOn { it.run?.encounter != null }
    val breaks = meets.goesOn { it.run?.encounter?.broken?.isNotEmpty() == true }
    val access = breaks.goesOn { it.run?.access != null }

    return Illustration(
        listOf(comes.serverAs(Side.RUNNER) to "Approach", meets.met() to "Encounter", breaks.met() to "Break", access.seen(access.seat(Side.RUNNER)).only { it == laidPile(0) } to "Steal").map { (table, caption) -> Scene(table, caption) },
        "The Runner approaches a face-down piece of ice. The Corp turns it up: it is Enigma. The Runner breaks its lines one by one with Gordian Blade. Past all of the ice, they find Hostile Takeover and steal it.", inOrder = true,
    )
}

/** Until [isThere], with the Corp turning up its ice and the Runner breaking all of it. */
private fun Table.goesOn(isThere: (Table) -> Boolean): Table = generateSequence(this) { table ->
    table.afterAnswer(checkNotNull(table.asked).question.options.run { firstOrNull { it is Pick.Rezzes || it is Pick.Breaks } ?: first { it is Pick.Word || it == Pick.Seen } })
}.first(isThere)

private fun Table.met(): TableView = seen(seat(Side.RUNNER)).only { it == metPile || it == linePile(0) || it == linePile(1) }
