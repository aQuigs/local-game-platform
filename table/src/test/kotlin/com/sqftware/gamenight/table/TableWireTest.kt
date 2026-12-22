package com.sqftware.gamenight.table

import com.sqftware.gamenight.cards.cards
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moves and views as they cross a line. A change here is a change every app already out there has to follow. */
class TableWireTest {
    private fun written(piece: Piece) = Json.encodeToString(Piece.serializer(), piece)

    @Test
    fun eachKindOfMoveIsWrittenLikeThis() {
        val hand = PileId("hand", Seat(1))
        val pile = PileId("pile")
        val moves = mapOf(
            Move.Flip(PileId("deck", Seat(1)), pile) to """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""",
            Move.Flip(pile, hand, "Lay face down") to """{"type":"flip","from":{"name":"pile"},"to":{"name":"hand","seat":1},"word":"Lay face down"}""",
            Move.Play(hand, listOf(0, 2), pile) to """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,2],"to":{"name":"pile"}}""",
            Move.Play(hand, listOf(0, 1), pile, most = 1, word = "Play as 8s") to
                """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1],"to":{"name":"pile"},"most":1,"word":"Play as 8s"}""",
            Move.Arrange(listOf(PiecePlace(hand, 1), PiecePlace(pile, 0)), listOf(pile, hand)) to
                """{"type":"arrange","pieces":[{"pile":{"name":"hand","seat":1},"position":1},{"pile":{"name":"pile"},"position":0}],"to":[{"name":"pile"},{"name":"hand","seat":1}]}""",
            Move.Take(pile, hand) to """{"type":"take","from":{"name":"pile"},"to":{"name":"hand","seat":1}}""",
            Move.Take(pile, hand, "Slap") to """{"type":"take","from":{"name":"pile"},"to":{"name":"hand","seat":1},"word":"Slap"}""",
            Move.Swap(hand, 2, pile, 0) to """{"type":"swap","from":{"name":"hand","seat":1},"position":2,"with":{"name":"pile"},"other":0}""",
            Move.Say("Pass") to """{"type":"say","word":"Pass"}""",
            Move.Say("Collect", listOf(pile)) to """{"type":"say","word":"Collect","at":[{"name":"pile"}]}""",
            Move.Say("Bid four 5s", bid = Bid(4, 5)) to """{"type":"say","word":"Bid four 5s","bid":{"count":4,"face":5}}""",
            Move.Say("Bid 3 hearts", bid = Bid(3, suit = Suit.HEARTS)) to """{"type":"say","word":"Bid 3 hearts","bid":{"count":3,"suit":"HEARTS"}}""",
            Move.Say("Bid 3 no trump", bid = Bid(3)) to """{"type":"say","word":"Bid 3 no trump","bid":{"count":3}}""",
            Move.Say("Buy", listOf(pile), token = Token(3, "Yes")) to """{"type":"say","word":"Buy","at":[{"name":"pile"}],"token":{"picture":3,"name":"Yes"}}""",
            Move.Say("Red", color = CardColor.RED) to """{"type":"say","word":"Red","color":"RED"}""",
            Move.Roll(PileId("dice")) to """{"type":"roll","pile":{"name":"dice"}}""",
            Move.Roll(PileId("dice"), listOf(0, 3)) to """{"type":"roll","pile":{"name":"dice"},"kept":[0,3]}""",
            Move.Flick(PileId("desk")) to """{"type":"flick","pile":{"name":"desk"}}""",
            Move.Flick(PileId("desk"), aside = -40, ahead = 1900) to """{"type":"flick","pile":{"name":"desk"},"aside":-40,"ahead":1900}""",
            Move.Shoot(PileId("ring"), from = 0) to """{"type":"shoot","pile":{"name":"ring"},"from":0}""",
            Move.Shoot(PileId("ring"), toward = 3415, fast = 2600) to """{"type":"shoot","pile":{"name":"ring"},"toward":3415,"fast":2600}""",
            Move.Press(PileId("lenses"), button = 4) to """{"type":"press","pile":{"name":"lenses"},"button":4}""",
            Move.Tilt(PileId("board", Seat(1))) to """{"type":"tilt","pile":{"name":"board","seat":1}}""",
            Move.Tilt(PileId("board", Seat(1)), aside = 250, ahead = -1000) to """{"type":"tilt","pile":{"name":"board","seat":1},"aside":250,"ahead":-1000}""",
            Move.Strike(PileId("tray"), 4) to """{"type":"strike","pile":{"name":"tray"},"position":4}""",
            Move.Strike(PileId("tray"), 4, x = 3480, y = 510, fast = 2600) to """{"type":"strike","pile":{"name":"tray"},"position":4,"x":3480,"y":510,"fast":2600}""",
            Move.Hold(PileId("toy")) to """{"type":"hold","pile":{"name":"toy"}}""",
            Move.Hold(PileId("toy"), Monkeys(listOf(Monkeys.Monkey(450, 300)), kept = 0)) to """{"type":"hold","pile":{"name":"toy"},"held":{"type":"monkeys","monkeys":[{"x":450,"y":300}],"kept":0}}""",
            Move.Pull(PileId("board")) to """{"type":"pull","pile":{"name":"board"}}""",
            Move.Pull(PileId("board"), turn = -85, far = 640) to """{"type":"pull","pile":{"name":"board"},"turn":-85,"far":640}""",
            Move.Lay(PileId("board"), 2, listOf(Polyomino.I1, Polyomino.X)) to """{"type":"lay","pile":{"name":"board"},"set":2,"shapes":["I1","X"]}""",
            Move.Lay(PileId("board"), 0, listOf(Polyomino.I2), room = listOf("*.", "##")) to """{"type":"lay","pile":{"name":"board"},"set":0,"shapes":["I2"],"room":["*.","##"]}""",
            Move.Lay(PileId("board"), 1, laid = Laid(1, Polyomino.F, lie = 5, x = 3)) to """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"F","lie":5,"x":3}}""",
            Move.Point(Seat(1)) to """{"type":"point","seat":1}""",
            Move.PointAt(PileId("shop"), 0) to """{"type":"pointat","pile":{"name":"shop"},"position":0}""",
            Move.PointAt(PileId("cards", Seat(1)), 2, "Use") to """{"type":"pointat","pile":{"name":"cards","seat":1},"position":2,"word":"Use"}""",
            Move.Write("Guess", 2, 5) to """{"type":"write","word":"Guess","least":2,"most":5}""",
            Move.Write("Guess", 2, 5, spaced = true, text = "A B") to """{"type":"write","word":"Guess","least":2,"most":5,"spaced":true,"text":"A B"}""",
            Move.Write("Guess", 1, 1, blanks = "B_N") to """{"type":"write","word":"Guess","least":1,"most":1,"blanks":"B_N"}""",
            Move.Write("Guess", 1, 1, signs = "1^", text = "^") to """{"type":"write","word":"Guess","least":1,"most":1,"signs":"1^","text":"^"}""",
            Move.Write("Bid", 1, 1, signs = "12", letters = false) to """{"type":"write","word":"Bid","least":1,"most":1,"signs":"12","letters":false}""",
            Move.Write("Lock in", 2, 2, signs = "AB", letters = false, at = listOf(PileId("a"), PileId("b"))) to """{"type":"write","word":"Lock in","least":2,"most":2,"signs":"AB","letters":false,"at":[{"name":"a"},{"name":"b"}]}""",
            Move.Score("Full house", 25) to """{"type":"score","line":"Full house","points":25}""",
        )

        for ((move, written) in moves) {
            assertEquals(written, Json.encodeToString(Move.serializer(), move))
            assertEquals(move, Json.decodeFromString(Move.serializer(), written))
        }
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
    fun eachWayAPileLiesIsWrittenLikeThis() {
        val written = PileLayout.entries.map { Json.encodeToString(PileView.serializer(), PileView(PileId("pile"), "Pile", it, emptyList())) }

        assertEquals(listOf("STACK", "HEAP", "LOOSE", "ROW", "JOINED", "SPREAD", "SUPPLY", "CHAIN", "COLUMN", "FAN", "ASIDE").map { """{"id":{"name":"pile"},"label":"Pile","layout":"$it","pieces":[]}""" }, written)
    }

    @Test
    fun aTableThatHidesMovesIsWrittenLikeThis() {
        val view = TableView(emptyList(), hidesMoves = true)

        assertEquals("""{"piles":[],"hidesMoves":true}""", Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), """{"piles":[],"hidesMoves":true}"""))
    }

    @Test
    fun whereAPileLiesIsWrittenLikeThisAndOnlyWhereItIsNotAtItsSeat() {
        val places = mapOf(
            PilePlace.AtSeat to "",
            PilePlace.InMiddle to ""","place":{"type":"middle"}""",
            PilePlace.Looming to ""","place":{"type":"looming"}""",
            PilePlace.Owned(Seat(1)) to ""","place":{"type":"owned","seat":1}""",
            PilePlace.Over(PileId("down", Seat(1))) to ""","place":{"type":"over","pile":{"name":"down","seat":1}}""",
            PilePlace.Cell(3, 1) to ""","place":{"type":"cell","column":3,"row":1}""",
            PilePlace.Cell(0, 0, Shade.LIGHT) to ""","place":{"type":"cell","column":0,"row":0,"shade":"LIGHT"}""",
            PilePlace.Cell(0, 0, Shade.DARK) to ""","place":{"type":"cell","column":0,"row":0,"shade":"DARK"}""",
            PilePlace.Cell(0, 0, dye = Dye.RED) to ""","place":{"type":"cell","column":0,"row":0,"dye":"RED"}""",
        ) + listOf("UP", "UP_RIGHT", "RIGHT", "DOWN_RIGHT", "DOWN", "DOWN_LEFT", "LEFT", "UP_LEFT").zip(Direction.entries) { written, direction ->
            PilePlace.Around(PileId("deck"), direction) to ""","place":{"type":"around","pile":{"name":"deck"},"direction":"$written"}"""
        }

        for ((place, written) in places) {
            val pile = PileView(PileId("up", Seat(1)), "Up", PileLayout.ROW, emptyList(), place)
            val whole = """{"id":{"name":"up","seat":1},"label":"Up","layout":"ROW","pieces":[]$written}"""

            assertEquals(whole, Json.encodeToString(PileView.serializer(), pile))
            assertEquals(pile, Json.decodeFromString(PileView.serializer(), whole))
        }
    }

    @Test
    fun theGapsInAPileAreWrittenLikeThis() {
        val pile = PileView(PileId("up"), "Up", PileLayout.ROW, listOf(null), gaps = setOf(0, 2))
        val written = """{"id":{"name":"up"},"label":"Up","layout":"ROW","pieces":[null],"gaps":[0,2]}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun theChipsOnAPileAreWrittenLikeThis() {
        val pile = PileView(PileId("hand"), "Hand", PileLayout.ROW, emptyList(), chips = listOf(25, 5))
        val written = """{"id":{"name":"hand"},"label":"Hand","layout":"ROW","pieces":[],"chips":[25,5]}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun aPileOfAnotherDeckThanTheTableIsWrittenLikeThis() {
        val pile = PileView(PileId("played"), "", PileLayout.ROW, listOf(null), deck = Deck.MISSION)
        val written = """{"id":{"name":"played"},"label":"","layout":"ROW","pieces":[null],"deck":"MISSION"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun whatAPileShowsOnlyToOneWhoPeeksIsWrittenLikeThis() {
        val pile = PileView(PileId("hand", Seat(1)), "", PileLayout.SPREAD, listOf(null), secret = listOf(PrintedCard(Print.DUKE)))
        val written = """{"id":{"name":"hand","seat":1},"label":"","layout":"SPREAD","pieces":[null],"secret":[{"type":"print","print":"DUKE"}]}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun pilesOfPiecesAllAlikeAreWrittenLikeThis() {
        fun written(piece: Piece, kind: PieceKind) = Json.encodeToString(PileView.serializer(), PileView(PileId("purse"), "", PileLayout.LOOSE, listOf(piece), kind = kind))

        assertEquals("""{"id":{"name":"purse"},"label":"","layout":"LOOSE","pieces":[{"type":"coin"}],"kind":"COIN"}""", written(Coin, PieceKind.COIN))
        assertEquals("""{"id":{"name":"purse"},"label":"","layout":"LOOSE","pieces":[{"type":"spoon"}],"kind":"SPOON"}""", written(Spoon, PieceKind.SPOON))
    }

    @Test
    fun aPileOfDiceIsWrittenLikeThis() {
        val pile = PileView(PileId("dice"), "Dice", PileLayout.ROW, listOf(Die(6), null), kind = PieceKind.DIE, faded = setOf(0), rolls = listOf(3, 1))
        val written = """{"id":{"name":"dice"},"label":"Dice","layout":"ROW","pieces":[{"type":"die","face":6},null],"kind":"DIE","faded":[0],"rolls":[3,1]}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(PileView.serializer(), written.replace("6", "7")) }
    }

    @Test
    fun aTriominoIsWrittenLikeThis() {
        val pile = PileView(PileId("0,1"), "", PileLayout.STACK, listOf(Triomino(0, 3, 5, isUp = false)), PilePlace.Cell(0, 1, Shade.TRIANGLE_DOWN, columns = 2), kind = PieceKind.TRIOMINO)
        val written = """{"id":{"name":"0,1"},"label":"","layout":"STACK","pieces":[{"type":"triomino","first":0,"second":3,"third":5,"isUp":false}],"place":{"type":"cell","column":0,"row":1,"shade":"TRIANGLE_DOWN","columns":2},"kind":"TRIOMINO"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(PileView.serializer(), written.replace("3", "6")) }
    }

    @Test
    fun aPileOfNumberedTilesIsWrittenLikeThis() {
        val pile = PileView(PileId("set1"), "", PileLayout.ROW, listOf(NumberTile(TileColor.RED, 7), NumberTile(TileColor.BLACK)), kind = PieceKind.NUMBER_TILE)
        val written = """{"id":{"name":"set1"},"label":"","layout":"ROW","pieces":[{"type":"numberTile","color":"RED","number":7},{"type":"numberTile","color":"BLACK"}],"kind":"NUMBER_TILE"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(PileView.serializer(), written.replace("7", "14")) }
    }

    @Test
    fun aPileOfMahjongTilesIsWrittenLikeThis() {
        val pile = PileView(PileId("thrown"), "", PileLayout.STACK, listOf(MahjongTile(MahjongSuit.DRAGONS, 3)), kind = PieceKind.MAHJONG_TILE)
        val written = """{"id":{"name":"thrown"},"label":"","layout":"STACK","pieces":[{"type":"mahjongTile","suit":"DRAGONS","number":3}],"kind":"MAHJONG_TILE"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(PileView.serializer(), written.replace("3", "4")) }
    }

    @Test
    fun aPileOfDominoesIsWrittenLikeThis() {
        val pile = PileView(PileId("left"), "", PileLayout.CHAIN, listOf(Domino(6, 4), null), kind = PieceKind.DOMINO)
        val written = """{"id":{"name":"left"},"label":"","layout":"CHAIN","pieces":[{"type":"domino","first":6,"second":4},null],"kind":"DOMINO"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(PileView.serializer(), written.replace("6", "13")) }
    }

    @Test
    fun aPileToLookAtIsWrittenLikeThis() {
        val written = Glow.entries.map { Json.encodeToString(PileView.serializer(), PileView(PileId("a1"), "", PileLayout.STACK, emptyList(), glow = mapOf(0 to it))) }

        assertEquals(listOf("MOVED", "THREATENED", "WON").map { """{"id":{"name":"a1"},"label":"","layout":"STACK","pieces":[],"glow":{"0":"$it"}}""" }, written)
    }

    @Test
    fun aPileOfCarvedPiecesInALargeCellIsWrittenLikeThis() {
        val pile = PileView(PileId("a1"), "", PileLayout.STACK, listOf(Mark(Sign.X), Chessman(ChessRole.KNIGHT, PieceColor.WHITE)), PilePlace.Cell(0, 3, Shade.FELT, columns = 3, rows = 2, part = 4), kind = PieceKind.MARK)
        val written = """{"id":{"name":"a1"},"label":"","layout":"STACK","pieces":[{"type":"mark","sign":"X"},{"type":"chessman","role":"KNIGHT","color":"WHITE"}],""" +
            """"place":{"type":"cell","column":0,"row":3,"shade":"FELT","columns":3,"rows":2,"part":4},"kind":"MARK"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun aPileOfCheckersIsWrittenLikeThis() {
        val pile = PileView(PileId("bar"), "Bar", PileLayout.COLUMN, (PieceColor.entries - PieceColor.GRAY).map { Checker(it) } + Checker(PieceColor.RED, crowned = true) + Checker(PieceColor.WHITE, under = PieceColor.BLACK), kind = PieceKind.CHECKER)
        val written = """{"id":{"name":"bar"},"label":"Bar","layout":"COLUMN","pieces":[{"type":"checker","color":"WHITE"},{"type":"checker","color":"BLACK"},{"type":"checker","color":"RED"},{"type":"checker","color":"YELLOW"},""" +
            """{"type":"checker","color":"RED","crowned":true},{"type":"checker","color":"WHITE","under":"BLACK"}],"kind":"CHECKER"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun aTowerOfBlocksIsWrittenLikeThis() {
        val pile = PileView(PileId("c4"), "c4", PileLayout.STACK, listOf(Block(PieceColor.GRAY), Block(PieceColor.WHITE, number = 4), Block(PieceColor.BLACK, isTall = true)), PilePlace.Cell(2, 4, Shade.SHEET), kind = PieceKind.BLOCK)
        val written = """{"id":{"name":"c4"},"label":"c4","layout":"STACK","pieces":[{"type":"block","color":"GRAY"},{"type":"block","color":"WHITE","number":4},{"type":"block","color":"BLACK","isTall":true}],"place":{"type":"cell","column":2,"row":4,"shade":"SHEET"},"kind":"BLOCK"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun aHeapOfOrbsInAPitIsWrittenLikeThis() {
        val pile = PileView(PileId("Pit 1", Seat(0)), "Pit 1", PileLayout.HEAP, listOf(Orb(Dye.RED), null), PilePlace.Cell(0, 1, Shade.PIT), kind = PieceKind.GEM)
        val written = """{"id":{"name":"Pit 1","seat":0},"label":"Pit 1","layout":"HEAP","pieces":[{"type":"orb","color":"RED"},null],"place":{"type":"cell","column":0,"row":1,"shade":"PIT"},"kind":"GEM"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun aPileOfSoldiersIsWrittenLikeThis() {
        val pile = PileView(PileId("a1"), "a1", PileLayout.STACK, listOf(Soldier(Dye.RED, SoldierRole.SPY), Soldier(Dye.BLUE, lowIsBest = true)), PilePlace.Cell(0, 9, Shade.FIELD), kind = PieceKind.SOLDIER)
        val written = """{"id":{"name":"a1"},"label":"a1","layout":"STACK","pieces":[{"type":"soldier","color":"RED","role":"SPY"},{"type":"soldier","color":"BLUE","lowIsBest":true}],"place":{"type":"cell","column":0,"row":9,"shade":"FIELD"},"kind":"SOLDIER"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun aFlapIsWrittenLikeThis() {
        val pile = PileView(PileId("tile7"), "Tile 7", PileLayout.STACK, listOf(Flap(7, isUp = false)), PilePlace.Cell(6, 0), kind = PieceKind.FLAP)
        val written = """{"id":{"name":"tile7"},"label":"Tile 7","layout":"STACK","pieces":[{"type":"flap","number":7,"isUp":false}],"place":{"type":"cell","column":6,"row":0},"kind":"FLAP"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun whatIsOnPaperIsWrittenLikeThis() = assertEquals(
        listOf("""{"type":"gallows","strokes":4}""", """{"type":"written","text":"B_N"}""", """{"type":"written","text":"E","isCrossed":true}"""),
        listOf(Gallows(4), Written("B_N"), Written("E", isCrossed = true)).map(::written),
    )

    @Test
    fun whatIsDrawnOnAndFromIsWrittenLikeThis() = assertEquals(
        listOf("""{"type":"sketch","number":5,"color":"RED"}""", """{"type":"sketch","number":5,"pens":["BLACK","BROWN"]}""", """{"type":"wordCard","lines":[{"mark":"O","color":"BLUE","word":"kite"}],"at":0}"""),
        listOf(Sketch(5, PieceColor.RED), Sketch(5, pens = listOf(Dye.BLACK, Dye.BROWN)), WordCard(listOf(WordLine("O", Dye.BLUE, "kite")), at = 0)).map(::written),
    )

    @Test
    fun aLetterDieIsWrittenLikeThis() = assertEquals("""{"type":"letterDie","letters":"QU","turns":3}""", written(LetterDie("QU", turns = 3)))

    @Test
    fun aLetterTileIsWrittenLikeThis() {
        assertEquals("""{"type":"letterTile","letter":"Q","points":10}""", written(LetterTile('Q', points = 10)))
        assertEquals("""{"type":"letterTile","letter":null,"points":0}""", written(LetterTile.BLANK))
    }

    @Test
    fun aPegIsWrittenLikeThis() = assertEquals("""{"type":"peg","track":1,"hole":-1}""", written(Peg(track = 1, hole = -1)))

    @Test
    fun aMatIsWrittenLikeThis() = assertEquals(
        """{"type":"mat","held":[null,{"seat":1,"finger":"PINKY"}],"turn":0,"call":{"finger":"RING","dye":"GREEN"},"degrees":259}""",
        written(Mat(listOf(null, Mat.Fingertip(Seat(1), Finger.PINKY)), Seat(0), Mat.Call(Finger.RING, Dye.GREEN), degrees = 259)),
    )

    @Test
    fun aYardIsWrittenLikeThis() = assertEquals(
        """{"type":"yard","racers":[{"step":18,"isComingBack":true,"presses":30},{}],"balls":[{"dye":"RED","x":-38,"y":325,"z":28},{"dye":"BLUE","x":73,"y":176,"z":29,"isHome":true}]}""",
        written(Yard(listOf(Yard.Racer(18, isComingBack = true, presses = 30), Yard.Racer()), listOf(Yard.Ball(Dye.RED, -38, 325, 28), Yard.Ball(Dye.BLUE, 73, 176, 29, isHome = true)))),
    )

    @Test
    fun lensesAreWrittenLikeThis() = assertEquals(
        """{"type":"lenses","signals":[0,2],"on":480,"off":90,"presses":[{"lens":2,"seat":1}],"pressed":6,"isBuzzing":true}""",
        written(Lenses(listOf(0, 2), on = 480, off = 90, presses = listOf(Lenses.Press(2, Seat(1))), pressed = 6, isBuzzing = true)),
    )

    @Test
    fun aPondIsWrittenLikeThis() = assertEquals(
        """{"type":"pond","marbles":[{"x":-12,"y":300},{"x":0,"y":5,"isGold":true}],"heads":[{"seat":0,"reach":50,"isUp":true},{}],"strikes":3,"eaten":1}""",
        written(Pond(listOf(Pond.Marble(-12, 300), Pond.Marble(0, 5, isGold = true)), listOf(Pond.Head(Seat(0), reach = 50, isUp = true), Pond.Head()), strikes = 3, eaten = 1)),
    )

    @Test
    fun aTubeAndItsSticksAreWrittenLikeThis() {
        assertEquals("""{"type":"tube","marbles":[{"x":-12,"y":300,"z":-1080,"turned":[707,0,707,0],"spin":[0,-35,0]}],"sides":[0,null,1,null],"dye":"BLUE"}""", written(Tube(listOf(Tube.Ball(-12, 300, -1080, listOf(707, 0, 707, 0), listOf(0, -35, 0))), listOf(Seat(0), null, Seat(1), null), Dye.BLUE)))
        assertEquals("""{"type":"stick","from":{"column":3,"row":0},"to":{"column":22,"row":4},"dye":"RED","out":200}""", written(Stick(Stick.Hole(3, 0), Stick.Hole(22, 4), Dye.RED, out = 200)))
    }

    @Test
    fun aSpringTrayAndItsDiscsAreWrittenLikeThis() {
        val popped = SpringTray.Spot(DiscSize.LARGE, 9000, 2400)

        assertEquals(
            """{"type":"springTray","discs":[{"size":"SMALL","x":1000,"y":1200},null],"bar":16617,"held":0,"popped":[{"size":"LARGE","x":9000,"y":2400}]}""",
            written(SpringTray(listOf(SpringTray.Spot(DiscSize.SMALL, 1000, 1200), null), 16617, held = 0, popped = listOf(popped))),
        )
        assertEquals("""{"type":"disc","size":"MEDIUM"}""", written(Disc(DiscSize.MEDIUM)))
    }

    @Test
    fun aRingIsWrittenLikeThis() {
        val shooter = Ring.Marble(-15_240, 3, Seat(1), Ring.Shot(-15_340, 0, toward = 900), number = 14, isRolling = true, turned = listOf(707, 0, 707, 0), spin = listOf(2, 0, 0))

        assertEquals(
            """{"type":"ring","marbles":[{"x":0,"y":0},{"x":-15240,"y":3,"seat":1,"shot":{"x":-15340,"y":0,"toward":900},"number":14,"isRolling":true,"turned":[707,0,707,0],"spin":[2,0,0]}],"shooting":1,"strikes":2,"knocks":1}""",
            written(Ring(listOf(Ring.Marble(0, 0), shooter), Seat(1), strikes = 2, knocks = 1)),
        )
    }

    @Test
    fun anAlleyIsWrittenLikeThis() {
        val alley = Alley(listOf(Alley.Puck(Dye.RED, -470, 1_460)), listOf(Dye.BLUE), listOf(120, 0), clacks = 1, bumps = 2)

        assertEquals(
            """{"type":"alley","pucks":[{"dye":"RED","x":-470,"y":1460}],"inHand":["BLUE"],"slides":[120,0],"clacks":1,"bumps":2}""",
            written(alley),
        )
    }

    @Test
    fun anIceTrayIsWrittenLikeThis() {
        assertEquals("""{"type":"iceTray"}""", written(IceTray()))
        assertEquals("""{"type":"iceTray","target":7,"strikes":3,"x":2480,"y":510,"fast":4200,"hits":[12,40],"crash":58,"landed":9}""", written(IceTray(target = 7, strikes = 3, x = 2480, y = 510, fast = 4_200, hits = listOf(12, 40), crash = 58, landed = 9)))
        assertEquals("""{"type":"iceBlock","x":500,"y":5500}""", written(IceBlock(500, 5500)))
        assertEquals("""{"type":"iceBlock","x":3000,"y":3000,"down":212,"tip":-35,"isBig":true}""", written(IceBlock(3000, 3000, down = 212, tip = -35, isBig = true)))
        assertEquals("""{"type":"iceBlock","x":-210,"y":1400,"down":2400,"lean":-900,"turn":310,"isOut":true}""", written(IceBlock(-210, 1400, down = 2_400, lean = -900, turn = 310, isOut = true)))
    }

    @Test
    fun hoopsAreWrittenLikeThis() {
        val hoops = Hoops(listOf(Hoops.Ball(0, -353, 99, Hoops.BallState.CUP), Hoops.Ball(-12, 40, 140)), snaps = listOf(1, 0), hits = Hoops.Hits(rim = 2), isRolling = true)

        assertEquals(
            """{"type":"hoops","balls":[{"x":0,"y":-353,"z":99,"state":"CUP"},{"x":-12,"y":40,"z":140}],"snaps":[1,0],"hits":{"rim":2},"isRolling":true}""",
            written(hoops),
        )
    }

    @Test
    fun aTilingIsWrittenLikeThis() {
        val tiling = Tiling(20, listOf(TileSet(Dye.BLUE, Seat(0), listOf(Polyomino.V3)), TileSet(Dye.RED, Seat(1), emptyList(), isOut = true)), listOf(Laid(1, Polyomino.I1, y = 19)), turn = 0)

        assertEquals(
            """{"type":"tiling","size":20,"sets":[{"dye":"BLUE","seat":0,"left":["V3"]},{"dye":"RED","seat":1,"left":[],"isOut":true}],"laid":[{"set":1,"shape":"I1","y":19}],"turn":0}""",
            written(tiling),
        )
    }

    @Test
    fun aDeskIsWrittenLikeThis() {
        assertEquals("""{"type":"desk","near":1,"ball":{"x":-30,"y":700,"z":32,"turned":45}}""", written(Desk(Seat(1), Desk.Football(-30, 700, 32, turned = 45))))
        assertEquals("""{"type":"desk","near":0,"ball":{"x":0,"y":4000,"z":385,"tipped":57,"rolled":-9},"isGoal":true}""", written(Desk(Seat(0), Desk.Football(0, 4000, 385, tipped = 57, rolled = -9), isGoal = true)))
    }

    @Test
    fun aMazeIsWrittenLikeThis() {
        assertEquals("""{"type":"maze","x":1520,"y":2180}""", written(Maze(1520, 2180)))
        assertEquals("""{"type":"maze","x":810,"y":1850,"hole":3,"knocks":4,"round":2}""", written(Maze(810, 1850, hole = 3, knocks = 4, round = 2)))
    }

    @Test
    fun monkeysAreWrittenLikeThis() {
        val lying = Monkeys(listOf(Monkeys.Monkey(450, 300, turn = -200)))
        val hanging = Monkeys.Monkey(45_000, 130_000, 72_900, link = 1, by = 1, lip = 50, dx = -120, dy = 4, spin = 90)
        val held = Monkeys(listOf(hanging, Monkeys.Monkey(60_000, 30_000, link = 2, floor = 31_000), Monkeys.Monkey(70_000, 90_000, floor = 0)), Monkeys.Hand(52_000, 148_000, dx = 30), tip = 90_000, catches = 2, landings = 3, hangs = 12, isClear = true)

        assertEquals("""{"type":"monkeys","monkeys":[{"x":450,"y":300,"turn":-200}]}""", written(lying))
        assertEquals(
            """{"type":"monkeys","monkeys":[{"x":45000,"y":130000,"turn":72900,"link":1,"by":1,"lip":50,"dx":-120,"dy":4,"spin":90},{"x":60000,"y":30000,"link":2,"floor":31000},{"x":70000,"y":90000,"floor":0}],"hand":{"x":52000,"y":148000,"dx":30},"tip":90000,"catches":2,"landings":3,"hangs":12,"isClear":true}""",
            written(held),
        )
        assertEquals("""{"type":"monkeys","monkeys":[],"kept":0}""", written(Monkeys(emptyList(), kept = 0)))
    }

    @Test
    fun aTowerOfWoodenBlocksIsWrittenLikeThis() {
        val lies = listOf(listOf(0, -25_000, 7_600, 0, 0, 0, 100_000), listOf(0, 0, 7_605, 0, 0, 0, 100_000))
        val tower = BlockTower(listOf(15_000, 15_010), listOf(listOf(0, 1)), lies, mapOf(1 to listOf(-20_000, 0, 7_605, 0, 0, 0, 100_000)), BlockTower.Stage.LAY, held = 1, turn = 3, told = 40, rubs = 60, stuck = 30, knocked = 90)

        assertEquals(
            """{"type":"blockTower","thick":[15000,15010],"levels":[[0,1]],"rest":[[0,-25000,7600,0,0,0,100000],[0,0,7605,0,0,0,100000]],"moved":{"1":[-20000,0,7605,0,0,0,100000]},"stage":"LAY","held":1,"turn":3,"told":40,"rubs":60,"stuck":30,"knocked":90}""",
            written(tower),
        )
    }

    @Test
    fun aPortraitIsWrittenLikeThis() {
        val pile = PileView(PileId("ANNE", Seat(0)), "Anne", PileLayout.STACK, listOf(Portrait(Person.ANNE), Portrait(Person.TOM, Frame.BLUE, isUp = false)), PilePlace.Cell(3, 0, Shade.RED_TRAY), kind = PieceKind.PORTRAIT)
        val written = """{"id":{"name":"ANNE","seat":0},"label":"Anne","layout":"STACK","pieces":[{"type":"portrait","person":"ANNE"},{"type":"portrait","person":"TOM","frame":"BLUE","isUp":false}],""" +
            """"place":{"type":"cell","column":3,"row":0,"shade":"RED_TRAY"},"kind":"PORTRAIT"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
        assertEquals("""{"type":"portrait","person":null,"frame":"RED"}""", written(Portrait(person = null, Frame.RED)))
    }

    @Test
    fun aPrintedCardIsWrittenLikeThis() {
        val written = listOf(
            Headshot(15, "Spy", "Always Lies", traits = "Female") to """{"type":"headshot","picture":15,"name":"Spy","aside":"Always Lies","traits":"Female"}""",
            Phrase("male", lead = "Are you") to """{"type":"phrase","words":"male","lead":"Are you"}""",
            Phrase("$10", paper = Paper.GREEN) to """{"type":"phrase","words":"$10","paper":"GREEN"}""",
            PictureCard(11, "Wrench") to """{"type":"pictureCard","picture":11,"name":"Wrench"}""",
            Token(11, "Wrench") to """{"type":"token","picture":11,"name":"Wrench"}""",
            PrintedCard(Print.CAR_INSURANCE) to """{"type":"print","print":"CAR_INSURANCE"}""",
            ScannedCard(CardSet.FOUR_SOULS, "loot/a_penny-2", "A Penny!") to """{"type":"scan","set":"FOUR_SOULS","card":"loot/a_penny-2","name":"A Penny!"}""",
            Car(Dye.RED, listOf(Rider.PINK, Rider.BLUE), heading = 90) to """{"type":"car","color":"RED","riders":["PINK","BLUE"],"heading":90}""",
            Spinner(7) to """{"type":"spinner","number":7}""",
            Panel(PanelMake.CASE, "7") to """{"type":"panel","make":"CASE","words":"7"}""",
            Panel(PanelMake.SUM, "400", lead = "$") to """{"type":"panel","make":"SUM","words":"400","lead":"$"}""",
            PrizeWheel(listOf(Wedge("$500", WedgeColor.RED), Wedge("BANKRUPT", WedgeColor.BLACK)), stop = 1, turned = 7) to
                """{"type":"prizeWheel","wedges":[{"words":"$500","color":"RED"},{"words":"BANKRUPT","color":"BLACK"}],"stop":1,"turned":7}""",
            Panel(PanelMake.RED_BALL, "KILLER") to """{"type":"panel","make":"RED_BALL","words":"KILLER"}""",
            PrizeWheel(listOf(Wedge("5", WedgeColor.GREEN), Wedge("90", WedgeColor.WHITE)), turned = 42, isOnEdge = true) to
                """{"type":"prizeWheel","wedges":[{"words":"5","color":"GREEN"},{"words":"90","color":"WHITE"}],"turned":42,"isOnEdge":true}""",
            ChipDrop(listOf(16, 15, 16, 15, 14, 13, 12, 13, 12, 11, 10, 9, 8)) to """{"type":"chipDrop","path":[16,15,16,15,14,13,12,13,12,11,10,9,8]}""",
            RouletteWheel(stop = 11, pocket = "22", hasDoubleZero = false) to """{"type":"roulette","stop":11,"pocket":"22","hasDoubleZero":false}""",
            RouletteWheel(strikes = listOf(RouletteWheel.Strike(2_900, 120, 40), RouletteWheel.Strike(3_160, 0))) to """{"type":"roulette","strikes":[{"at":2900,"before":120,"high":40},{"at":3160,"before":0}]}""",
            HorseRace(3, "The Late Oats", List(8) { "H$it" }) to """{"type":"horseRace","number":3,"title":"The Late Oats","horses":["H0","H1","H2","H3","H4","H5","H6","H7"]}""",
            SlotScreen(listOf(SlotScreen.Reel("LSJF", at = 1, from = "TH")), wilds = listOf(0), lines = listOf(SlotScreen.LineWin(1, "0", 1, 20)), pays = 20, bet = 100, bubbles = SlotScreen.Bubbles(rose = listOf(0))) to
                """{"type":"slotScreen","reels":[{"ring":"LSJF","at":1,"from":"TH"}],"wilds":[0],"lines":[{"line":1,"rows":"0","count":1,"pays":20}],"pays":20,"bet":100,"bubbles":{"rose":[0]}}""",
            SlotScreen(emptyList(), free = SlotScreen.FreeGames(3, 7), bonus = SlotScreen.Bonus(5, listOf(SlotScreen.Hidden(4), SlotScreen.Hidden(0, picks = 2)))) to
                """{"type":"slotScreen","reels":[],"free":{"played":3,"of":7},"bonus":{"picks":5,"popped":[{"games":4},{"games":0,"picks":2}]}}""",
            MoneyReels(PrintedBoard.CASH_MACHINE, listOf("-1", "-Z"), from = listOf(0, 0), played = 2, bet = 5, spins = listOf(ReelSpin(listOf(1, 0), stops = listOf(700, 900)), ReelSpin(listOf(1, 1), stops = listOf(ReelSpin.STANDS, 3_400), from = 2_080, isRed = true)), pays = 100, credits = 995, waits = 400, counts = 5_000) to
                """{"type":"moneyReels","cabinet":"CASH_MACHINE","rings":["-1","-Z"],"from":[0,0],"played":2,"bet":5,"spins":[{"at":[1,0],"stops":[700,900]},{"at":[1,1],"stops":[-1,3400],"from":2080,"isRed":true}],"pays":100,"credits":995,"waits":400,"counts":5000}""",
            PopDie(5, x = -10, y = 0, turn = 2) to """{"type":"popDie","face":5,"x":-10,"y":0,"turn":2}""",
            Tower(from = 6, to = 2) to """{"type":"tower","from":6,"to":2}""",
            Tower(6, picture = TowerPicture.BRIGANDS, digits = "07", isFlashing = true, tune = TowerTune.BEEP, isFast = true) to
                """{"type":"tower","from":6,"picture":"BRIGANDS","digits":"07","isFlashing":true,"tune":"BEEP","isFast":true}""",
            Climb(from = 4, to = 9) to """{"type":"climb","from":4,"to":9}""",
            Panel(PanelMake.TRAPDOOR, "12") to """{"type":"panel","make":"TRAPDOOR","words":"12"}""",
            Badge("River", Agent.RED) to """{"type":"badge","word":"River","agent":"RED"}""",
        )

        for ((piece, text) in written) {
            assertEquals(text, Json.encodeToString(Piece.serializer(), piece))
            assertEquals(piece, Json.decodeFromString(Piece.serializer(), text))
        }
    }

    @Test
    fun aPigIsWrittenLikeThis() {
        val pile = PileView(PileId("dice"), "", PileLayout.ROW, listOf(Pig(PigPose.SNOUTER), Pig(PigPose.JOWLER, isTurned = true, isTouching = true)), kind = PieceKind.PIG)
        val written = """{"id":{"name":"dice"},"label":"","layout":"ROW","pieces":[{"type":"pig","pose":"SNOUTER"},{"type":"pig","pose":"JOWLER","isTurned":true,"isTouching":true}],"kind":"PIG"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun anOddDieIsWrittenLikeThis() {
        val dice = listOf(OddDie(DieShape.TWENTY, Dye.RED), OddDie(DieShape.CUBE, Dye.WHITE, "K", Dye.RED))
        val pile = PileView(PileId("hand"), "", PileLayout.SPREAD, dice, kind = PieceKind.DIE, counts = listOf(1, 2))
        val written = """{"id":{"name":"hand"},"label":"","layout":"SPREAD","pieces":[{"type":"oddDie","shape":"TWENTY","color":"RED"},{"type":"oddDie","shape":"CUBE","color":"WHITE","face":"K","ink":"RED"}],"kind":"DIE","counts":[1,2]}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))

        for (face in listOf("x", "7")) {
            assertThrows(IllegalArgumentException::class.java) { OddDie(DieShape.SMALL, Dye.RED, face) }
        }
    }

    @Test
    fun whatAPileComesToIsWrittenLikeThis() {
        val pile = PileView(PileId("dice"), "", PileLayout.ROW, emptyList(), tally = "+17")
        val written = """{"id":{"name":"dice"},"label":"","layout":"ROW","pieces":[],"tally":"+17"}"""

        assertEquals(written, Json.encodeToString(PileView.serializer(), pile))
        assertEquals(pile, Json.decodeFromString(PileView.serializer(), written))
    }

    @Test
    fun whatIsHeardWithANoticeIsWrittenLikeThis() {
        for ((sound, written) in Sound.entries.zip(listOf("KNOCK", "BUST", "CHEER", "BLAST", "TIME_UP", "BUZZER", "CLICK", "TWANG", "PULL", "DROP", "POUR", "FLICK", "SLIDE", "LAND", "SHOT", "NIGHTFALL", "DAWN"), ::Pair)) {
            val notice = Notice("knocks", Seat(1), sound)

            assertEquals("""{"text":"knocks","seat":1,"sound":"$written"}""", Json.encodeToString(Notice.serializer(), notice))
            assertEquals(notice, Json.decodeFromString(Notice.serializer(), """{"text":"knocks","seat":1,"sound":"$written"}"""))
        }
    }

    @Test
    fun aNoticeThatIsPassingIsWrittenLikeThis() =
        assertEquals("""{"text":"drops a marble","seat":1,"isPassing":true}""", Json.encodeToString(Notice.serializer(), Notice("drops a marble", Seat(1), isPassing = true)))

    /** A screen draws the face that is bid on, so one it could not draw must not reach it. */
    @Test
    fun aBidOnAFaceNoDieHasIsNotRead() {
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(Move.serializer(), """{"type":"say","word":"Bid","bid":{"count":4,"face":7}}""") }
    }

    @Test
    fun whatATableKeepsIsWrittenLikeThisAndOnlyWhereItKeepsAnything() {
        val facts = listOf(Fact("Trump", "♠"), Fact("Score", "45", setOf(Seat(0), Seat(2))), Fact("Dealer", seats = setOf(Seat(1))), Fact("Unmatched", "8", setOf(Seat(0)), isSecret = true))
        val written = """{"piles":[],"facts":[{"label":"Trump","value":"♠"},{"label":"Score","value":"45","seats":[0,2]},{"label":"Dealer","seats":[1]},{"label":"Unmatched","value":"8","seats":[0],"isSecret":true}]}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), TableView(emptyList(), facts = facts)))
        assertEquals(TableView(emptyList(), facts = facts), Json.decodeFromString(TableView.serializer(), written))
        assertEquals("""{"piles":[]}""", Json.encodeToString(TableView.serializer(), TableView(emptyList())))
    }

    @Test
    fun partnersTheScoresKeptOnCardsAndHowAHandIsSortedAreWrittenLikeThis() {
        val view = TableView(emptyList(), partners = setOf(Seat(2)), scores = listOf(SideScore(setOf(Seat(0), Seat(2)), 4)), acesLow = true, bySuit = true)
        val written = """{"piles":[],"partners":[2],"scores":[{"side":[0,2],"points":4}],"acesLow":true,"bySuit":true}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
    }

    @Test
    fun aSheetOfScoresIsWrittenLikeThis() {
        val view = TableView(emptyList(), sheet = Sheet(listOf(SheetLine("Sixes", listOf("18", "")), SheetLine("Total", listOf("18", "0"), sum = true))))
        val written = """{"piles":[],"sheet":{"lines":[{"label":"Sixes","marks":["18",""]},{"label":"Total","marks":["18","0"],"sum":true}]}}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
    }

    @Test
    fun aPrintedBoardAndANotebookAreWrittenLikeThis() {
        val view = TableView(emptyList(), board = PrintedBoard.MANSION, notebook = Sheet(listOf(SheetLine("Rope", listOf("", "✓")))))
        val written = """{"piles":[],"board":"MANSION","notebook":{"lines":[{"label":"Rope","marks":["","✓"]}]}}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
    }

    @Test
    fun theCashOfEachSeatIsWrittenLikeThis() {
        val view = TableView(emptyList(), cash = listOf(1500, 0))
        val written = """{"piles":[],"cash":[1500,0]}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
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

    @Test
    fun aTableThatHoldsNoTapsIsWrittenLikeThis() {
        val view = TableView(emptyList(), holdsTaps = false)
        val written = """{"piles":[],"hasChoices":false}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
    }

    @Test
    fun aDeckIsWrittenLikeThis() {
        val view = TableView(emptyList(), deck = Deck.OVAL)
        val written = """{"piles":[],"deck":"OVAL"}"""

        assertEquals(written, Json.encodeToString(TableView.serializer(), view))
        assertEquals(view, Json.decodeFromString(TableView.serializer(), written))
    }

    @Test
    fun eachRankIsWrittenLikeThisAndAJokerWithTheSuitThatSaysWhichItIs() {
        val ranks = listOf("TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT", "NINE", "TEN", "JACK", "QUEEN", "KING", "ACE", "JOKER")

        assertEquals(ranks, Rank.entries.map { it.name })
        assertEquals(listOf("HEARTS", "SPADES").map { """{"type":"card","rank":"JOKER","suit":"$it"}""" }, cards("*H *S").map(::written))
    }

    @Test
    fun aColorCardIsWrittenLikeThis() {
        val cards = mapOf(
            ColorCard(CardSign.NUMBER, 7, CardColor.RED) to """{"type":"colorcard","sign":"NUMBER","number":7,"color":"RED"}""",
            ColorCard(CardSign.SKIP, color = CardColor.BLUE) to """{"type":"colorcard","sign":"SKIP","color":"BLUE"}""",
            ColorCard(CardSign.WILD) to """{"type":"colorcard","sign":"WILD"}""",
        )

        for ((card, written) in cards) {
            assertEquals(written, written(card))
            assertEquals(card, Json.decodeFromString(Piece.serializer(), written))
        }
        assertThrows(IllegalArgumentException::class.java) { Json.decodeFromString(Piece.serializer(), """{"type":"colorcard","sign":"NUMBER","number":700}""") }
    }

    @Test
    fun aDeedIsWrittenLikeThis() {
        val deeds = mapOf(
            Deed(Property.ST_JAMES) to """{"type":"deed","property":"ST_JAMES"}""",
            Deed(Property.ST_JAMES, isMortgaged = true) to """{"type":"deed","property":"ST_JAMES","isMortgaged":true}""",
        )

        for ((deed, written) in deeds) {
            assertEquals(written, written(deed))
            assertEquals(deed, Json.decodeFromString(Piece.serializer(), written))
        }
    }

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
}
