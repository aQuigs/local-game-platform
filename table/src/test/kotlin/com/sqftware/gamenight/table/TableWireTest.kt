package com.sqftware.gamenight.table

import com.sqftware.gamenight.cards.cards
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moves and views as they cross a line, one for them all: `WireWordsTest` has what each is written with. */
class TableWireTest {
    @Test
    fun aViewCrossesWithItsHiddenCardsStillHidden() {
        val view = TableView(
            listOf(
                PileView(PileId("hand", Seat(0)), "Hand", PileLayout.ROW, cards("7H KS")),
                PileView(PileId("deck"), "Deck", PileLayout.STACK, listOf(null, null)),
            ),
            Notice("wins the round", Seat(1)),
        )

        val written = Json.encodeToString(TableView.serializer(), view)

        assertEquals(
            """{"piles":[{"id":{"name":"hand","seat":0},"label":"Hand","layout":"ROW","pieces":[{"type":"card","rank":"SEVEN","suit":"HEARTS"},""" +
                """{"type":"card","rank":"KING","suit":"SPADES"}]},{"id":{"name":"deck"},"label":"Deck","layout":"STACK","pieces":[null,null]}],""" +
                """"notice":{"text":"wins the round","seat":1}}""",
            written,
        )
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
    }

    /** A screen draws what it is told, so what it could not draw must not reach it. */
    @Test
    fun aPieceThatThereIsNoneOfIsNotRead() {
        val pieces = mapOf(
            """{"type":"die","face":6}""" to """{"type":"die","face":7}""",
            """{"type":"triomino","first":0,"second":3,"third":5}""" to """{"type":"triomino","first":0,"second":6,"third":5}""",
            """{"type":"numberTile","color":"RED","number":7}""" to """{"type":"numberTile","color":"RED","number":14}""",
            """{"type":"mahjongTile","suit":"DRAGONS","number":3}""" to """{"type":"mahjongTile","suit":"DRAGONS","number":4}""",
            """{"type":"domino","first":6,"second":4}""" to """{"type":"domino","first":13,"second":4}""",
            """{"type":"oddDie","shape":"SMALL","color":"RED","face":"6"}""" to """{"type":"oddDie","shape":"SMALL","color":"RED","face":"7"}""",
            """{"type":"oddDie","shape":"ROUNDED","color":"RED","face":"6"}""" to """{"type":"oddDie","shape":"ROUNDED","color":"RED","face":"06"}""",
            """{"type":"colorcard","sign":"NUMBER","number":7}""" to """{"type":"colorcard","sign":"NUMBER","number":700}""",
        )

        for ((piece, none) in pieces) {
            Json.decodeFromString(Piece.serializer(), piece)
            assertThrows(none, IllegalArgumentException::class.java) { Json.decodeFromString(Piece.serializer(), none) }
        }
    }

    @Test
    fun aBidOnAFaceNoDieHasIsNotRead() {
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(Move.serializer(), """{"type":"say","word":"Bid","bid":{"count":4,"face":7}}""") }
    }

    @Test
    fun aPlayThatNamesItsCardsInAnotherOrderOrTwiceIsNoMove() {
        val hand = PileId("hand", Seat(1))
        val pile = PileId("pile")

        assertThrows(IllegalArgumentException::class.java) { Move.Play(hand, listOf(2, 0), pile) }
        assertThrows(IllegalArgumentException::class.java) { Move.Play(hand, listOf(1, 1), pile) }
        assertThrows(IllegalArgumentException::class.java) { Move.Roll(pile, listOf(2, 0)) }
        assertThrows(IllegalArgumentException::class.java) {
            Json.decodeFromString(Move.serializer(), """{"type":"play","from":{"name":"hand","seat":1},"positions":[2,0],"to":{"name":"pile"}}""")
        }
    }

    @Test
    fun aRollMayKeepAnyOfTheDiceItIsOfferedWith() {
        val offered = Move.Roll(PileId("dice"), listOf(0, 1, 2))

        assertEquals(listOf(true, true, false), listOf(listOf(), listOf(0, 2), listOf(0, 3)).map { offered.covers(Move.Roll(PileId("dice"), it)) })
    }

    @Test
    fun aFlickIsOfAnyFingerThatGoesAwayFromItsPlayer() {
        val offered = Move.Flick(PileId("desk"))

        assertEquals(listOf(true, false, false, false), listOf(-3000 to 500, 3000 to 50, 0 to -2000, 0 to 20_001).map { (aside, ahead) -> offered.covers(Move.Flick(PileId("desk"), aside, ahead)) })
    }

    @Test
    fun aShotGoesAnyWayFromAnyPlaceAlongTheLineOrShortOfItWhereThatIsChosen() {
        val (anywhere, fromThere) = listOf(Move.Shoot(PileId("ring"), from = 0), Move.Shoot(PileId("ring")))
        val shortOfIt = Move.Shoot(PileId("alley"), from = 0, behind = 0)

        assertEquals(listOf(true, true, false, false, false), listOf(0 to 999, 3599 to 0, 3600 to 0, 0 to 1000, 0 to null).map { (toward, from) -> anywhere.covers(Move.Shoot(PileId("ring"), toward, 2000, from)) })
        assertEquals(listOf(true, false, false, false), listOf(2000 to null, 2000 to 0, 50 to null, 20_001 to null).map { (fast, from) -> fromThere.covers(Move.Shoot(PileId("ring"), 900, fast, from)) })
        assertEquals(listOf(true, false, false), listOf(999, 1000, null).map { shortOfIt.covers(Move.Shoot(PileId("alley"), 0, 2000, 0, it)) })
        assertFalse(anywhere.covers(Move.Shoot(PileId("ring"), 0, 2000, 0, 0)))
    }

    @Test
    fun aTiltIsOfAnyWayAsFarAsItGoes() {
        val offered = Move.Tilt(PileId("board", Seat(0)))

        assertEquals(listOf(true, true, false, false), listOf(-1000 to 1000, 0 to -300, 1001 to 0, 0 to -1001).map { (aside, ahead) -> offered.covers(Move.Tilt(PileId("board", Seat(0)), aside, ahead)) })
        assertFalse(offered.covers(Move.Tilt(PileId("board", Seat(1)), 100, 0)))
    }

    @Test
    fun aHoldIsOfItsPileWhateverIsHeldThere() {
        val offered = Move.Hold(PileId("toy"))

        assertTrue(offered.covers(Move.Hold(PileId("toy"), Monkeys(emptyList()))))
        assertFalse(offered.covers(Move.Hold(PileId("heap"))))
    }

    @Test
    fun aPullIsOfAnyTurnAndAnyWayBack() {
        val offered = Move.Pull(PileId("board"))

        assertEquals(
            listOf(true, true, false, false, false),
            listOf(-1800 to 1, 1800 to 1000, 1801 to 500, 0 to 0, 0 to 1001).map { (turn, far) -> offered.covers(Move.Pull(PileId("board"), turn, far)) },
        )
        assertFalse(offered.covers(Move.Pull(PileId("ring"), 0, 500)))
    }

    @Test
    fun aPieceIsLaidOnlyOfTheSetAndTheShapesOfferedAndWhereThereIsRoomIfThatIsTold() {
        val board = PileId("board")
        val anywhere = Move.Lay(board, 0, listOf(Polyomino.I2))
        val inRoom = anywhere.copy(room = listOf("*.", "##"))
        val laid = listOf(Laid(0, Polyomino.I2), Laid(0, Polyomino.I2, lie = 1), Laid(0, Polyomino.I2, y = 1), Laid(0, Polyomino.I1), Laid(1, Polyomino.I2)).map(anywhere::with)

        assertEquals(listOf(true, true, true, false, false), laid.map(anywhere::covers))
        assertEquals(listOf(true, false, false, false, false), laid.map(inRoom::covers))
        assertEquals("a try is as good as what it is a try of", listOf(true, false), listOf(inRoom, anywhere).map(anywhere::covers))
        assertFalse(anywhere.copy(pile = PileId("other")).covers(laid.first()))
    }
}
