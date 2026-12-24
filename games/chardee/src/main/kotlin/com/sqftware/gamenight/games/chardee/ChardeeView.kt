package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.games.chardee.Chardee.offenses
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.members

// Where things lie on the plank, and on the bare table under it

/** The room for what is played, and the parts of that. */
private const val TOP = 78
private const val LEFT = 33
private const val WIDE = 86
private const val TALL = 77

internal val CARD = bare(LEFT, TOP, WIDE, 52)
private val PAGE = bare(LEFT, TOP, WIDE, TALL)
internal val CLUES = listOf(bare(LEFT, TOP + 54, 38, 23), bare(LEFT + WIDE - 38, TOP + 54, 38, 23))
internal val GLOBE = bare(LEFT + 5, TOP, TALL, TALL)
private val COIN = bare(LEFT + WIDE / 2 - 11, TOP + 54, 22, 22)
private val VICTIM = bare(LEFT + WIDE / 2 - 23, TOP, 46, TALL)

private val CLOCK = bare(1, TOP, 28, 15)
private val DECK = bare(1, TOP + 20, 28, 17)
private val COUNTDOWN = bare(1, TOP + 42, 28, 15)

/** How tall a line of the Book of Rules is, under its title. */
private const val LINE = 13

/** The middle of each level's circle, where the teams' pieces stand side by side. At Start and at Finish, one stands behind the other. */
private val CIRCLES = listOf(28, 60, 92)
private const val PIECE = 13
private const val PIECE_TALL = 22

/** Where the piece of [team] stands at each stop on its way from Start to Finish. */
private fun stops(team: Int) = listOf(end(1, team)) + CIRCLES.map { bare(it - PIECE * team.other, 17, PIECE, PIECE_TALL) } + end(106, team)
private fun end(column: Int, team: Int) = bare(column, 1 + team * PIECE_TALL, PIECE, PIECE_TALL)

/** Where each shard of the bottle goes on its board, and the middle of where each lies before that. */
internal val SHARDS = listOf(bare(54, 5, 12, 25), bare(42, 25, 36, 39), bare(42, 59, 21, 39), bare(59, 54, 19, 42), bare(42, 91, 23, 54), bare(57, 89, 21, 56))
internal val SPOTS = listOf(18 to 28, 102 to 28, 18 to 75, 102 to 75, 18 to 121, 102 to 121)
internal val BY_THE_NECK = bare(69, 4, 18, 13)

internal fun Pair<Int, Int>.around(columns: Int, rows: Int) = bare(first - columns / 2, second - rows / 2, columns, rows)

internal val cardPile = PileId("card")
internal val deck = PileId("pack")
internal val victim = PileId("victim")

internal fun tape(team: Int) = PileId("team$team")
internal fun clue(artist: Seat) = PileId("clue", artist)
internal fun ingredient(index: Int) = PileId("ingredient$index")
internal fun rule(offense: Offense) = PileId("rule${offense.ordinal}")

internal fun PilePlace.pile(id: PileId, label: String, piece: Piece?, kind: PieceKind) = PileView(id, label, PileLayout.STACK, listOfNotNull(piece), this, kind = kind)

/** The card in play. */
internal fun Phrase.laid() = CARD.pile(cardPile, "Card", this, PieceKind.SLIP)

internal fun Card.face(words: String = text, lead: String = category) = Phrase(words, lead, Paper.RULED)

private val INGREDIENT_NAMES = listOf("Flour", "Sugar", "Butter", "Raw eggs", "Oil", "Frosting")
private val SIGNS = listOf("🟡", "🔵")
private val TAPES = listOf(PanelMake.GOLD_TAPE, PanelMake.BLUE_TAPE)

/** The looks of a team's piece, in the order that its pictures have them. */
private enum class Shape { STANDING, IN_JAIL, CRACKED, SMASHED }

private fun ChardeeState.piece(team: Int, shape: Shape) = Token(TokenSheet.CHARDEEDOLLS.picture(team * Shape.entries.size + shape.ordinal), "Piece of ${sides[team].name}")

internal fun ChardeeState.viewOf(seat: Seat): TableView {
    val toy = (trial as? HandsOn)?.takeIf { (stage as? Stage.Ended)?.isAtPlank != true }
    val facts = sides.mapIndexed { team, side -> Fact("${SIGNS[team]} ${side.name.substringAfterLast(' ')}", seats = teams.members(team)) } + if (isOver) scores { it.passed }.facts("Levels") else emptyList()
    val view = TableView(emptyList(), notice(), facts, deck = Deck.SCRAWLED, holdsTaps = false, ask = ask(seat))

    return if (toy != null) view.copy(piles = toy.piles(seat), facts = facts + Fact("Clock", clock(left)) + toy.facts, board = toy.board) else view.copy(
        piles = plank() + strips() + clocks() + pack() + played(seat),
        holdsTaps = timeOut?.culprit == null && stage !is Stage.Jail && stage !is Stage.Smash,
        board = PrintedBoard.PLANK,
        hasKeyboard = timeOut == null && ((stage as? Stage.Playing)?.trial as? Rename)?.typist == seat,
    )
}

private fun ChardeeState.plank() = sides.flatMapIndexed { team, side ->
    val at = if (stage is Stage.Ritual) 0 else side.passed + 1
    val isGone = (stage as? Stage.Smash)?.winner == team.other

    stops(team).mapIndexed { stop, place ->
        val piece = if (stop == at && !isGone) piece(team, if (side.eaten == null) Shape.STANDING else Shape.IN_JAIL) else null

        place.pile(PileId("stop$stop of $team"), "", piece, PieceKind.MODEL)
    }
}

/** The name of each team, how it is doing, and the cards that it has won on its level. */
private fun ChardeeState.strips() = sides.flatMapIndexed { team, side ->
    val left = team * 61
    val states = listOfNotNull("In jail".takeIf { side.eaten != null }, spoken?.let { "Accent: ${it.accents[team]}" })
    val lead = if (states.isNotEmpty()) states.joinToString(". ") else if (side.passed == Level.entries.size) "Finish" else "${side.won.size} of ${side.level.cards} cards"

    listOf(Panel(TAPES[team], side.name, lead).at(bare(left, 49, 59, 14), tape(team), "Team")) +
        (side.won + listOfNotNull(cardOnItsWay(team))).mapIndexed { slot, card -> bare(left + slot * 20, 65, 18, 11).pile(PileId("won$slot of $team"), "Card won", card.face(), PieceKind.SLIP) }
}

/** The card that [team] is told to have won, which it takes as that is told. */
private fun ChardeeState.cardOnItsWay(team: Int) = (stage as? Stage.Ended)?.takeIf { (it.ending as? Ending.Won)?.team == team }?.trial?.card

private fun ChardeeState.clocks() = listOfNotNull(
    Panel(PanelMake.STOPWATCH, clock(left), if (timeOut != null || stage is Stage.Ritual || stage is Stage.Break) "Stopped" else "Clock").at(CLOCK, PileId("clock"), "Clock"),
    timeLeft()?.let { countdown(it, COUNTDOWN) },
)

private fun ChardeeState.timeLeft(): Int? = when (stage) {
    is Stage.Playing -> stage.trial.left
    is Stage.Jail -> stage.left
    else -> null
}

internal fun countdown(seconds: Int, place: PilePlace.Cell) = Panel(PanelMake.STOPWATCH, clock(seconds), "Time").at(place, PileId("countdown"), "Time left")

private fun ChardeeState.pack(): List<PileView> {
    val level = sides[turn].level
    val many = decks.getValue(level).size.coerceAtLeast(1)

    return listOf(PileView(deck, "${level.word} cards", PileLayout.STACK, List(many) { null }, if (stage is Stage.Draw && timeOut == null) CARD else DECK, kind = PieceKind.SLIP))
}

/** What goes on in the middle of it all. */
private fun ChardeeState.played(seat: Seat): List<PileView> {
    if (timeOut != null) return timeOut.culprit?.let(::penalty) ?: book()

    return when (stage) {
        is Stage.Ritual -> listOf(page("The Ritual of Sportsmanship", "Shake hands and wish each other luck. Ask your questions now: once the clock runs, each one costs your team ${penalties()}."))
        is Stage.Break -> listOf(page("Post-level break", (if (rules[Chardee.drinksOption]) "Pour ${sides[stage.team].level.drink} and make" else "Make") + " polite conversation. When the clock is stopped, all rules are off and civility reigns."))
        is Stage.Draw -> emptyList()
        is Stage.Chance -> listOf(stage.card.face().laid())
        is Stage.Playing -> stage.trial.piles(seat)
        is Stage.Steal -> listOf(stage.card.face().laid())
        is Stage.Ended -> if (stage.ending is Ending.Won) emptyList() else listOf(stage.trial.card.face().laid())
        is Stage.Jail -> cake()
        is Stage.BlackCard -> listOf(
            Phrase("In the event of a tie, a winner must be chosen. Flip a coin.", "The black card", Paper.BLACK).laid(),
            COIN.pile(PileId("coin"), "Coin", if (stage.isHeads == null || showsHeads(stage)) Token(TokenSheet.FLIPPEDCOIN.picture(0), "Heads") else Token(TokenSheet.FLIPPEDCOIN.picture(1), "Tails"), PieceKind.TOKEN),
        )
        is Stage.Smash -> listOf(VICTIM.pile(victim, "Smash it", piece(stage.winner.other, if (stage.hits < CRACKS) Shape.STANDING else if (stage.hits < SMASHES) Shape.CRACKED else Shape.SMASHED), PieceKind.MODEL))
    }
}

private fun page(title: String, words: String) = Panel(PanelMake.PAGE, words, title).at(PAGE, PileId("page"))

private fun ChardeeState.penalties() = if (rules[Chardee.drinksOption]) "a five-second drink" else "five seconds on one leg"

/** As it is for the other team of whoever stopped the clock. */
private fun ChardeeState.costs(offense: Offense) = if (offense == Offense.CHEAT && timeOut?.let { isOnLast(teamOf(it.caller)) } == true) "They go back a level" else offense.costs

/** The Book of Rules, open where it says what there is a penalty for. */
private fun ChardeeState.book() = listOf(Panel(PanelMake.PLAIN, "The Book of Rules").at(bare(LEFT, TOP, WIDE, 9), PileId("book"))) + offenses.mapIndexed { index, offense ->
    val line = Panel(if (timeOut?.offense == offense) PanelMake.GOLD_TAPE else PanelMake.PAGE, offense.did.replaceFirstChar(Char::uppercase), costs(offense))

    line.at(bare(LEFT, TOP + 10 + index * LINE, WIDE, LINE), rule(offense), "Penalty")
}

private fun ChardeeState.penalty(culprit: Seat): List<PileView> {
    val how = if (rules[Chardee.drinksOption]) "drink" else "stand on one leg"

    return listOf(Panel(PanelMake.STOPWATCH, "${timeOut?.drunk}", "${sides[teamOf(culprit)].name} $how").at(CARD, PileId("count"), "Count"))
}

/** Each ingredient gets smaller with each bite. */
private fun ChardeeState.cake() = sides[turn].eaten.orEmpty().mapIndexed { index, bites ->
    val (across, down) = WIDE / 3 to TALL / 2
    val size = 27 - 16 * bites / BITES
    val token = Token(TokenSheet.CAKEINGREDIENTS.picture(index), INGREDIENT_NAMES[index]).takeIf { bites < BITES }

    bare(LEFT + index % 3 * across + (across - size) / 2, TOP + index / 3 * down + (down - size) / 2, size, size).pile(ingredient(index), INGREDIENT_NAMES[index], token, PieceKind.MODEL)
}

private fun ChardeeState.notice(): Notice? = if (timeOut != null) timeOut.told() else said ?: when (stage) {
    is Stage.Ritual -> Notice("Shake hands, then start the clock")
    is Stage.Break -> Notice("${sides[stage.team].name} ${stage.why}. On to ${sides[stage.team].level.word}!", sound = Sound.CHEER)
    is Stage.Draw -> Notice("${sides[turn].name} draw a card")
    is Stage.Chance -> Notice(told(stage.card.task))
    is Stage.Playing -> stage.trial.notice
    is Stage.Steal -> Notice("${sides[turn].name} ${stage.how}. ${sides[turn.other].name} can steal it")
    is Stage.Ended -> Notice(if (stage.ending is Ending.Nobody || stage.ending is Ending.Speaking) stage.ending.how else "${sides[(stage.ending as? Ending.Won)?.team ?: stage.trial.cast.by].name} ${stage.ending.how}", sound = stage.ending.sound)
    is Stage.Jail -> Notice("${sides[turn].name} are in jail until they have eaten all of a cake")
    is Stage.BlackCard -> if (stage.isHeads == null) Notice("${sides[turn].name} call it") else if (stage.times == FLIPS) Notice(if (showsHeads(stage)) "Heads" else "Tails", sound = Sound.LAND) else Notice(if (stage.isHeads) "Heads, they say" else "Tails, they say")
    is Stage.Smash -> Notice("${sides[stage.winner].name} ${stage.how} and win!", sound = Sound.CHEER)
}

private fun TimeOut.told() = if (culprit != null) Notice(offense?.did ?: "", culprit) else Notice("stops the clock", caller)

private fun ChardeeState.told(chance: Task): String = sides[turn].name + when (chance) {
    Task.JAIL -> " are locked in the dog kennel"
    Task.SKIP -> " move up a level"
    Task.GAIN -> " get a card"
    else -> if (sides[turn].won.isEmpty()) " have none to lose" else " lose a card"
}

private fun ChardeeState.ask(seat: Seat): String {
    val isUp = teamOf(seat) == turn

    return when {
        timeOut?.culprit != null -> if (isCountedOut(timeOut.culprit) && teamOf(seat) != teamOf(timeOut.culprit)) "Count to five, as slowly as you like" else ""
        timeOut != null -> if (seat != timeOut.caller) "" else if (timeOut.offense == null) "What did they do?" else "Point at whoever did it"
        else -> when (stage) {
            is Stage.Playing -> stage.trial.ask(seat)
            is Stage.Steal -> if (isUp) "" else "Steal the card?"
            is Stage.Jail -> if (isUp) "Eat!" else ""
            is Stage.BlackCard -> if (isUp && stage.isHeads == null) "Heads or tails?" else ""
            is Stage.Smash -> if (teamOf(seat) == stage.winner && !isOver) "Smash their piece!" else ""
            else -> ""
        }
    }
}
