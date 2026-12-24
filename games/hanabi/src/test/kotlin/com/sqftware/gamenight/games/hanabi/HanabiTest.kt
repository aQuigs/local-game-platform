package com.sqftware.gamenight.games.hanabi

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.hanabi.Hanabi.deck
import com.sqftware.gamenight.games.hanabi.Hanabi.discards
import com.sqftware.gamenight.games.hanabi.Hanabi.firework
import com.sqftware.gamenight.games.hanabi.Hanabi.hand
import com.sqftware.gamenight.games.hanabi.Hanabi.multicolorOption
import com.sqftware.gamenight.games.hanabi.Hanabi.pastCluesOption
import com.sqftware.gamenight.games.hanabi.Hanabi.played
import com.sqftware.gamenight.games.hanabi.Hanabi.stormsOption
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fireworks
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val colors = FireworkColor.entries.associateBy { it.title.first() }

private fun cards(all: String) = all.split(" ").filter { it.isNotEmpty() }.map { HanabiCard(colors.getValue(it[0]), it.drop(1).toInt()) }

private fun Snapshot.pile(id: PileId) = view.piles.first { it.id == id }

class HanabiContractTest : DeckGameContract<HanabiState, ScannedCard>(Hanabi) {
    override fun pack(players: Int, rules: Rules) = Hanabi.pack(rules)

    /** The others' hands lie on the board. */
    override fun asOnTable(pile: PileView) = pile.copy(place = if (pile.id.name == "hand") PilePlace.AtSeat else pile.place, counters = emptyMap())

    /** Mostly plays what fits as far as they were told, tells of what fits, and discards for more clues. */
    override fun choose(snapshot: Snapshot, random: Random): Move? {
        val moves = snapshot.moves.filterIsInstance<Move.PointAt>()
        if (moves.isEmpty() || random.nextInt(12) == 0) return snapshot.moves.randomOrNull(random)

        val next = FireworkColor.entries.mapNotNull { color -> snapshot.view.piles.find { it.id == firework(color) }?.let { color to it.pieces.size + 1 } }.toMap()
        fun Tag.fits() = text.last().digitToIntOrNull()?.let { number -> if (text.length > 1) next[colors[text[0]]] == number else number in next.values } == true
        val own = moves.filter { it.word == "Play" }
        val useful = moves.filter { move -> move.pile !in own.map { it.pile } && (snapshot.pile(move.pile).pieces[move.position] as ScannedCard).printed.let { next[it.color] == it.number } }

        return own.firstOrNull { snapshot.pile(it.pile).tags[it.position]?.fits() == true }
            ?: useful.randomOrNull(random)?.takeIf { random.nextInt(3) > 0 }
            ?: moves.filter { it.word == "Discard" }.randomOrNull(random)
            ?: moves.filter { it.word != "Play" }.random(random)
    }
}

class HanabiTest {
    private val pair = seats(2)
    private val ann = pair[0]
    private val bea = pair[1]
    private val wild = Rules.DEFAULT.with(multicolorOption, Hanabi.WILD)

    private fun game(ann: String = "R1 Y2 G3 B4 W5", bea: String = "R1 R2 G1 B1 W4", next: String = "G4 G4 G4 G4", fireworks: Map<FireworkColor, Int> = emptyMap(), rules: Rules = Rules.DEFAULT) =
        Hanabi.laidOut(listOf(cards(ann), cards(bea)), cards(next).reversed(), fireworks, rules)

    private fun HanabiState.makes(move: Move) = Hanabi.making(this, turn, move)
    private fun HanabiState.plays(position: Int) = makes(Hanabi.play(turn, position))
    private fun HanabiState.discards(position: Int) = makes(Hanabi.discard(turn, position))
    private fun HanabiState.tells(seat: Seat, position: Int, word: String) = makes(Move.PointAt(hand(seat), position, word))
    private fun HanabiState.words(seat: Seat, position: Int) = Hanabi.legalMoves(this, turn).filterIsInstance<Move.PointAt>().filter { it.pile == hand(seat) && it.position == position }.map { it.word.orEmpty() }
    private fun HanabiState.pile(id: PileId, seat: Seat) = Hanabi.view(this, seat).piles.first { it.id == id }
    private fun HanabiState.tags(of: Seat, seat: Seat = of) = pile(hand(of), seat).tags.mapValues { it.value.text }
    private fun HanabiState.held(seat: Seat) = table[hand(seat)].map { it.printed }

    @Test
    fun aColorHasThreeOnesTwoOfTheNextAndOneFive() {
        val pack = Hanabi.pack(Rules.DEFAULT).map { it.printed }

        assertEquals(50, pack.size)
        assertEquals(mapOf(1 to 3, 2 to 2, 3 to 2, 4 to 2, 5 to 1), pack.filter { it.color == FireworkColor.WHITE }.groupingBy { it.number }.eachCount())
        assertEquals(listOf(50, 60, 55, 60), multicolorOption.choices.map { Hanabi.pack(Rules.DEFAULT.with(multicolorOption, it)).size })
    }

    @Test
    fun everyCardIsDrawn() = assertEquals(emptyList<ScannedCard>(), Hanabi.pack(wild).filter { Fireworks.of(it) == null })

    @Test
    fun twoOrThreeHaveFiveCardsAndMoreHaveFour() {
        assertEquals(listOf(5, 5, 4, 4), (2..5).map { Hanabi.start(it, Rules.DEFAULT, 1).held(Seat(0)).size })
    }

    @Test
    fun everyoneSeesAllCardsButTheirOwn() {
        val game = game()

        assertEquals(List(5) { null }, game.pile(hand(ann), ann).pieces)
        assertEquals(cards("R1 R2 G1 B1 W4").map { it.piece }, game.pile(hand(bea), ann).pieces)
        assertTrue(game.pile(deck, ann).pieces.all { it == null })
    }

    @Test
    fun aClueIsOfAColorOrANumberOfAnotherPlayersCardAndTellsOfAllThatMatch() {
        val game = game()
        assertEquals(listOf("Red", "1"), game.words(bea, 0))
        assertEquals(listOf("White", "4"), game.words(bea, 4))

        val told = game.tells(bea, 0, "1")
        assertEquals(7, told.clues)
        assertEquals(mapOf(0 to "1", 2 to "1", 3 to "1"), told.tags(bea))
        assertEquals(told.tags(bea), told.tags(bea, seat = ann))
        assertEquals(setOf(0, 2, 3), told.pile(hand(bea), bea).glow.keys)
        assertEquals("tells {1} 3 cards are 1s", told.said?.text)
        assertEquals(bea, told.turn)

        val more = told.discards(4).tells(bea, 0, "Red")
        assertEquals(mapOf(0 to "R1", 1 to "R", 2 to "1", 3 to "1"), more.tags(bea))
        assertEquals("tells {1} 2 cards are red", more.said?.text)
    }

    @Test
    fun withoutAClueTokenThereIsNoClueAndWithAllOfThemNoDiscard() {
        assertEquals(listOf("Play"), game().words(ann, 0))
        assertEquals(listOf("Discard", "Play"), game().copy(clues = 7).words(ann, 0).sorted())
        assertEquals(emptyList<String>(), game().copy(clues = 0).words(bea, 0))
    }

    @Test
    fun aDiscardGetsAClueTokenBackAndAnotherCardComesLast() {
        val before = game().copy(clues = 3)
        // First seen to go, by a player who sees only backs
        val going = Hanabi.play(before, ann, Hanabi.discard(ann, 1))
        assertEquals(cards("R1 G3 B4 W5"), going.held(ann))
        assertEquals(before.table[deck], going.table[deck])
        assertEquals(emptyList<Move>(), pair.flatMap { Hanabi.legalMoves(going, it) })

        val gone = Hanabi.settled(going)
        assertEquals(4, gone.clues)
        assertEquals(cards("Y2").map { it.piece }, gone.table[discards(FireworkColor.YELLOW)])
        assertEquals(cards("R1 G3 B4 W5 G4"), gone.held(ann))
        assertEquals("discards the yellow 2", gone.said?.text)
    }

    @Test
    fun aPlayerIsToldWhatTheyCanTap() {
        assertEquals("Tap anyone's card", Hanabi.view(game(), ann).ask)
        assertEquals("Tap one of your cards", Hanabi.view(game().copy(clues = 0), ann).ask)
    }

    @Test
    fun whatIsKnownOfACardStaysWithItAsOthersGo() {
        val told = game().tells(bea, 4, "4").discards(0)

        assertEquals(mapOf(3 to "4"), told.tags(bea))
        assertEquals(5, told.told.getValue(bea).size)
    }

    @Test
    fun aCardThatIsNextGoesOnItsFirework() {
        val before = game(fireworks = mapOf(FireworkColor.YELLOW to 1))
        val lying = Hanabi.play(before, ann, Hanabi.play(ann, 1))
        assertEquals(cards("Y2").map { it.piece }, lying.table[played])
        assertEquals(emptyList<Move>(), pair.flatMap { Hanabi.legalMoves(lying, it) })

        val after = Hanabi.settled(lying)
        assertEquals(cards("Y1 Y2").map { it.piece }, after.table[firework(FireworkColor.YELLOW)])
        assertEquals(2, after.score)
        assertEquals(0, after.storms)
        assertEquals(cards("R1 G3 B4 W5 G4"), after.held(ann))
        assertEquals(bea, after.turn)
    }

    @Test
    fun aCardThatIsNotNextIsDiscardedAndTurnsAStormTokenOver() {
        val after = game().plays(1)

        assertEquals(1, after.storms)
        assertEquals(8, after.clues)
        assertEquals(cards("Y2").map { it.piece }, after.table[discards(FireworkColor.YELLOW)])
        assertEquals(Notice("plays the yellow 2, but it doesn't fit", ann, Sound.BUST), after.said)
        assertEquals(listOf("Storm token", "Storm token", "Lightning"), after.tokens.last().pieces.map { (it as Token).name })
        assertEquals(1, game(fireworks = mapOf(FireworkColor.RED to 1)).plays(0).storms)
    }

    @Test
    fun theLastStormTokenEndsTheShowWithNoPoints() {
        val risky = game(fireworks = mapOf(FireworkColor.RED to 4)).copy(storms = 2)
        assertEquals(4, risky.score)

        val over = risky.plays(1)
        assertEquals(0, over.score)
        assertEquals(drawn(2), Hanabi.outcome(over))
        assertEquals("The storm breaks, so the show is off: 0 points", over.said?.text)
        assertEquals(cards("R1 G3 B4 W5"), over.held(ann))
        assertEquals(over.held(ann).map { it.piece }, over.pile(hand(ann), ann).pieces)

        assertNull(Hanabi.outcome(game().plays(1)))
        assertTrue(game(rules = Rules.DEFAULT.with(stormsOption, 1)).plays(1).isOver)
    }

    @Test
    fun aFinishedFireworkGetsAClueTokenBackUnlessAllAreThere() {
        val white = mapOf(FireworkColor.WHITE to 4)

        assertEquals(6, game(fireworks = white).copy(clues = 5).plays(4).clues)
        assertEquals("finishes the white firework", game(fireworks = white).plays(4).said?.text)
        assertEquals(8, game(fireworks = white).plays(4).clues)
    }

    @Test
    fun everyoneHasOneMoreTurnOnceTheLastCardIsDrawn() {
        val drawn = game(next = "G4").plays(0)
        assertEquals(2, drawn.turnsLeft)

        val then = drawn.tells(ann, 4, "Green")
        assertEquals(1, then.turnsLeft)
        assertNull(Hanabi.outcome(then))

        val over = then.tells(bea, 0, "Red")
        assertEquals(drawn(2), Hanabi.outcome(over))
        assertEquals("1 point: horrible, the crowd boos", over.said?.text)
        assertEquals(emptyList<Move>(), pair.flatMap { Hanabi.legalMoves(over, it) })
    }

    @Test
    fun theShowIsOverAsSoonAsEveryFireworkIsFinished() {
        val all = FireworkColor.entries.take(5).associateWith { 5 } + (FireworkColor.WHITE to 4)
        val over = game(fireworks = all).plays(4)

        assertEquals(25, over.score)
        assertTrue(over.isOver)
        assertEquals("25 points: legendary, with stars in everyone's eyes!", over.said?.text)
    }

    @Test
    fun aSixthColorIsToldOfLikeAnyOther() {
        val sixth = game(bea = "M1 R1", rules = Rules.DEFAULT.with(multicolorOption, Hanabi.SIXTH))

        assertEquals(listOf("Multicolor", "1"), sixth.words(bea, 0))
        assertEquals(mapOf(1 to "R"), sixth.tells(bea, 1, "Red").tags(bea))
    }

    @Test
    fun aWildCardIsOfEveryColorNamedButIsNeverCalledMulticolor() {
        val game = game(ann = "M1 Y2 G3 B4 W5", bea = "M2 R1 B1 G1 W4", rules = wild)
        assertEquals(listOf("Red", "Yellow", "Green", "Blue", "White", "2"), game.words(bea, 0))

        val told = game.tells(bea, 1, "Red")
        assertEquals(mapOf(0 to "R", 1 to "R"), told.tags(bea))

        val twice = told.plays(2).tells(bea, 0, "Blue")
        assertEquals(Tag("M", Dye.PURPLE), twice.pile(hand(bea), bea).tags[0])
        assertEquals(1, game.plays(0).table[firework(FireworkColor.MULTICOLOR)].size)
    }

    @Test
    fun pastCluesAreMarkedUnlessTheTablePlaysFromMemory() {
        val told = game(rules = Rules.DEFAULT.with(pastCluesOption, false)).tells(bea, 0, "1")

        assertEquals(emptyMap<Int, String>(), told.tags(bea))
        assertEquals(setOf(0, 2, 3), told.pile(hand(bea), bea).glow.keys)
        assertFalse(told.discards(4).pile(hand(bea), bea).glow.isNotEmpty())
    }
}
