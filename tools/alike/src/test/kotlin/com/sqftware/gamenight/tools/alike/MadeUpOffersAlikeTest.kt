package com.sqftware.gamenight.tools.alike

import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import java.lang.reflect.Modifier
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TABLES = 5_000L

/** What an offer tells that follows from the rest of it or is in its view, or that only makes a touch. */
private val FOLLOWS = setOf("bids", "bidKinds", "picks", "isEmpty", "isLive", "onlyTurns", "press", "picking", "lifting", "leaving", "touch", "lift", "type", "showsMoves")

/** [OfferedAlike], of what no game may offer yet. */
class MadeUpOffersAlikeTest : OfferedAlike() {
    @Test
    fun ofAllThatAnOfferTells() {
        val members = Offer::class.java.declaredMethods.filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }.map { it.name.removePrefix("get").replaceFirstChar(Char::lowercase) }

        assertEquals("neither compared nor known to follow from what is", emptySet<String>(), members.toSet() - Offer(TableView(emptyList()), emptyList()).told(emptyMap()).keys - FOLLOWS)
    }

    @Test
    fun whateverAGameMayOfferYet() {
        val piles = listOf(PileId("hand", Seat(0)) to PileLayout.SPREAD, PileId("deck") to PileLayout.STACK, PileId("row") to PileLayout.ROW, PileId("rack") to PileLayout.SUPPLY)

        for (seed in 1..TABLES) {
            val random = Random(seed)
            val places = List(piles.size) { if (random.nextBoolean()) PilePlace.Cell(it, 0) else PilePlace.AtSeat }
            val view = TableView(piles.zip(places) { (id, layout), place -> PileView(id, id.name, layout, List(3) { null }, place, playsAtTouch = random.nextBoolean(), picked = List(random.nextInt(3)) { random.nextInt(3) }.toSortedSet()) }, hidesMoves = random.nextBoolean())

            // There are always more of a supply, so it never goes whole
            val moves = List(random.nextInt(1, 5)) { random.move(piles.map { it.first }) }.distinct().filterNot { it is Move.Take && it.from == PileId("rack") }
            // No game offers the same play twice
            ask("Made up, seed $seed", view, if (moves.any { it is Move.Arrange }) moves.filterNot { it is Move.Play } else moves, fresh = true, random)
        }

        assertAlike()
    }

    private fun Random.move(piles: List<PileId>): Move {
        val (from, to) = piles.shuffled(this)
        val (some, other) = (0..2).shuffled(this)

        return when (nextInt(26)) {
            // Or a worded one onto itself, which turns a piece of it once that is picked
            0 -> if (nextBoolean()) Move.Flip(from, to) else Move.Flip(from, from, "Turn")
            1 -> Move.Take(from, to)
            2 -> Move.Play(from, listOf(some, other).take(nextInt(1, 3)).sorted(), to)
            3 -> Move.Play(from, listOf(0, 1, 2), to, most = 2)
            4 -> Move.Point(Seat(0))
            5 -> Move.Swap(from, some, listOf(from, to).random(this), other)
            6 -> Move.Write("Lock in", 1, 2, signs = "A7", letters = false, at = listOf(from, to))
            7 -> Move.Flick(from)
            8 -> Move.Arrange(listOf(some, other).sorted().map { PiecePlace(from, it) } + PiecePlace(to, some), piles)
            9 -> Move.Use(Feature.entries.random(this))
            10 -> Move.Press(from, nextBoolean(), button = nextInt(2))
            11 -> Move.Shoot(from, from = 0.takeIf { nextBoolean() }, behind = 0.takeIf { nextBoolean() })
            12 -> Move.Tilt(from)
            13 -> Move.Strike(from, some)
            14 -> Move.Touch(from, some, nextBoolean())
            15 -> Move.Hold(from)
            16 -> Move.Pull(from)
            17 -> Move.Fill(from, lines = 3, most = 5)
            18, 19 -> Move.PointAt(from, some, listOf(null, "Use", "Give").random(this))
            20 -> EarlyEnd.RESIGNING.ask
            21 -> Move.Play(from, listOf(0, 1, 2), to, most = nextInt(2, 4), word = "Lay", isSpelled = true)
            22 -> Move.Play(from, listOf(some), to, word = "Lay it", turn = 90 * nextInt(4))
            23 -> Move.Play(from, listOf(0, 1, 2), to, most = nextInt(2, 4), word = listOf("Lay", "Drop").random(this), least = 2)
            24 -> Move.Like(from, some)
            else -> Move.Say("Pass", listOf(from).filter { nextBoolean() }, token = Token(0, "Key").takeIf { nextBoolean() })
        }
    }
}
