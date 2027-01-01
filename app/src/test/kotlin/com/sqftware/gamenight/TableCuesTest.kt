package com.sqftware.gamenight

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.dotsandboxes.DotsAndBoxes
import com.sqftware.gamenight.games.dotsandboxes.DotsState
import com.sqftware.gamenight.games.whosit.Asked
import com.sqftware.gamenight.games.whosit.Phase
import com.sqftware.gamenight.games.whosit.Question
import com.sqftware.gamenight.games.whosit.Role
import com.sqftware.gamenight.games.whosit.Whosit
import com.sqftware.gamenight.games.whosit.WhositState
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.TestCues
import com.sqftware.gamenight.platform.Tune
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.ChipDrop
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.Clacked
import com.sqftware.gamenight.table.Climb
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Flap
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.SpringTray
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.TileSet
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.atOnce
import com.sqftware.gamenight.table.backToYours
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.ui.table.ADDED_MILLIS
import com.sqftware.gamenight.ui.table.GOES_ON
import kotlin.math.round
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private val me = Seat(0)
private val other = Seat(1)
private val pile = PileId("pile")

/** The table as one of its two seats is shown it: with [cards] played, and a move to make if it is [mine], which [bothMayAct] then have. */
private fun shown(cards: String = "", mine: Boolean = false, bothMayAct: Boolean = false, offeredSince: Int = 0, over: Boolean = false, said: String? = null) = Snapshot(
    version = 0,
    view = TableView(
        listOf(PileView(pile, "Pile", PileLayout.STACK, cards(cards))) + listOf(me, other).map { PileView(PileId("hand", it), "Hand", PileLayout.SPREAD, emptyList()) },
        said?.let { Notice(it) },
    ),
    moves = if (mine) listOf<Move>(Move.Take(pile, PileId("hand", me))) else emptyList(),
    offeredSince,
    toAct = setOfNotNull(me.takeIf { mine }, other.takeIf { bothMayAct || !mine && !over }),
    outcome = if (over) wonBy(setOf(me)) else null,
)

/** A table of dice that show [faces], once they have been rolled so many [times]. */
private fun dice(vararg faces: Int?, times: Int = 1) = shown().copy(
    view = TableView(listOf(PileView(PileId("dice", me), "", PileLayout.ROW, faces.map { it?.let(::Die) }, kind = PieceKind.DIE, rolls = faces.map { times }))),
)

private fun checkers(count: Int) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.COLUMN, List(count) { Checker(PieceColor.WHITE) }, kind = PieceKind.CHECKER))))

/** A set on which a [prop] has been set going so many [times]. */
private fun set(prop: Prop, times: Int) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(prop), kind = PieceKind.PROP, rolls = listOf(times)))))

private val puck = Alley.Puck(Dye.RED, 600, 2_620)

/** Lenses that light [signals], or buzz. */
private fun lenses(vararg signals: Int, isBuzzing: Boolean = false) = shown().copy(
    view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Lenses(signals.toList(), 480, 90, isBuzzing = isBuzzing)), kind = PieceKind.LENSES))),
)

/** An alley that [pucks] lie on, once they have been heard to hit each other, a cushion or a wall, and to drop into the pit so many times. */
private fun alley(vararg pucks: Alley.Puck, clacks: Int = 0, bumps: Int = 0, knocks: Int = 0, drops: Int = 0) = shown().copy(
    view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Alley(pucks.toList(), clacks = clacks, bumps = bumps, knocks = knocks, drops = drops)), kind = PieceKind.ALLEY))),
)

private fun ice(tray: IceTray) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(tray), kind = PieceKind.ICE_TRAY))))

/** A board with a pawn and a [tower] on it, or if that is out with its keypad, once it has done so many [things], while a seat has so many [keys]. */
private fun towered(tower: Tower, things: Int, keys: Int = 1): Snapshot {
    fun tokens(id: PileId, count: Int, place: PilePlace = PilePlace.AtSeat) = PileView(id, "", PileLayout.SPREAD, List(count) { Token(it, "$it") }, place, kind = PieceKind.TOKEN)
    val standing = PileView(PileId("tower"), "", PileLayout.STACK, listOf(tower), if (tower.isOut) PilePlace.Looming else bare(5, 5, 1, 1), kind = PieceKind.PROP, rolls = listOf(things))
    val board = if (tower.isOut) tokens(PileId("keypad"), 0, bare(0, 0, 1, 1)) else tokens(PileId("space"), 1, bare(6, 5, 1, 1))

    return shown().copy(view = TableView(listOf(standing, tokens(PileId("keys", me), keys), board)))
}

/** A board with a checker on each square named, or a king where it is in capitals, and so many more that have been [taken] off it. */
private fun board(vararg squares: String, taken: Int = 0): Snapshot {
    val cells = listOf("a", "b", "c").mapIndexed { column, name ->
        val checker = squares.firstOrNull { it.lowercase() == name }?.let { Checker(PieceColor.RED, crowned = it != name) }

        PileView(PileId(name), name, PileLayout.STACK, listOfNotNull(checker), PilePlace.Cell(column, 0), kind = PieceKind.CHECKER)
    }

    return shown().copy(view = TableView(cells + PileView(PileId("taken", me), "Taken", PileLayout.STACK, List(taken) { Checker(PieceColor.RED) }, kind = PieceKind.CHECKER)))
}

class CueTest {
    private fun assertCues(before: Snapshot?, now: Snapshot, vararg expected: Cue) =
        assertEquals(expected.toList(), cues(before, now, me))

    /** That nothing is heard at once of [now], as [before] was last shown, and [expected] as the board glides there, each so many milliseconds after it sets off. */
    private fun assertHeardGliding(before: Snapshot, now: Snapshot, vararg expected: Pair<Heard, Int>) {
        assertCues(before, now)
        assertEquals(expected.toList(), later(before.view, now.view))
    }

    @Test
    fun aSeatGivenAMoveAfterHavingNoneIsToldItIsItsTurn() {
        assertCues(shown(), shown("7H", mine = true), Cue.CARD_MOVED, Cue.YOUR_TURN)
        assertCues(before = null, shown(mine = true), Cue.YOUR_TURN)
    }

    @Test
    fun whatIsToldOfACardMakesNoSound() =
        assertCues(shown("7H"), shown("7H").run { copy(view = view.copy(piles = view.piles.map { it.copy(tags = mapOf(0 to Tag("7")), heading = "One", liked = setOf(0), likes = mapOf(0 to 2)) })) })

    @Test
    fun aCheckerSoundsLikeOneAndNotLikeACard() = assertCues(checkers(2), checkers(1), Cue.CHECKER_MOVED)

    @Test
    fun aMoveShownAtOnceIsNotHeardAgainAsTheHostAgreesAndPassesThePenOn() {
        val state = DotsState(1, 2, me, said = null)
        val line = DotsAndBoxes.legalMoves(state, me).first()
        val before = DotsAndBoxes.view(state, me)
        val atOnce = checkNotNull(before.atOnce(line)).view

        assertEquals(listOf(Cue.PEN_USED), moves(before, atOnce))
        assertEquals(emptyList<Cue>(), moves(atOnce, DotsAndBoxes.view(DotsAndBoxes.play(state, me, line), me)))
    }

    @Test
    fun aPondIsHeardAsAHeadSetsOffAMarbleIsEatenOrTwoStrikeEachOther() {
        fun pond(x: Int = 0, reach: Int = 0, isUp: Boolean = false, eaten: Int = 0, strikes: Int = 0) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Pond(listOf(Pond.Marble(x, 0)), listOf(Pond.Head(me, reach, isUp)), strikes, eaten)), kind = PieceKind.POND))),
        )
        val out = pond(reach = 50, isUp = true)

        assertHeardGliding(pond(), pond(x = 9))
        assertHeardGliding(pond(), out, Cue.HEAD_SENT to 0)
        assertHeardGliding(out, pond(reach = 100, isUp = true))
        assertHeardGliding(pond(reach = 100, isUp = true), pond(reach = 100, eaten = 1), Cue.DROP to 33)
        assertHeardGliding(pond(strikes = 1), pond(x = 9, strikes = 3), Cue.MARBLES_MET to 33)
        assertHeardGliding(pond(reach = 100), pond())
    }

    @Test
    fun aYardIsHeardAsAnotherRacerStepsAlongOrFlipsOverAndAsABallLandsHome() {
        fun yard(theirs: Yard.Racer, mine: Yard.Racer = Yard.Racer(), ball: Yard.Ball = Yard.Ball(Dye.RED, 38, 330, 28)) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Yard(listOf(mine, theirs), listOf(ball))), kind = PieceKind.YARD))),
        )
        val going = Yard.Racer(3, presses = 3)
        val nearBowl = Yard.Racer(Yard.STEPS - 1, presses = Yard.STEPS - 1)
        val atBowl = nearBowl.pressed(isHard = false)
        val rolling = Yard.Ball(Dye.RED, 60, 220, 28)
        val home = Yard.Ball(Dye.RED, 73, 176, 28, isHome = true)

        assertCues(yard(going), yard(going, ball = rolling))
        assertCues(yard(going, ball = rolling), yard(going, ball = home), Cue.PIECE_DROPPED)
        assertCues(yard(going), yard(going.pressed(isHard = false)), Cue.PRESS)
        assertCues(yard(nearBowl), yard(nearBowl.pressed(isHard = true)), Cue.PRESS, Cue.FLIP)
        assertCues(yard(atBowl), yard(atBowl.pressed(isHard = false)), Cue.PRESS)
        assertCues(yard(going, ball = home), yard(going, ball = home))
        // This seat's own is heard as it is pressed
        assertCues(yard(going, mine = nearBowl), yard(going, mine = nearBowl.pressed(isHard = true)))
    }

    @Test
    fun aCourtIsHeardAsMarblesHitAndAtOnceAsThoseWonVanish() {
        val shooter = Ring.Marble(0, -15_000, me)
        fun ring(x: Int = 0, isWon: Boolean = false, strikes: Int = 0, knocks: Int = 0) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Ring(listOfNotNull(Ring.Marble(x, 0).takeUnless { isWon }, shooter), strikes = strikes, knocks = knocks)), kind = PieceKind.RING))),
        )

        assertHeardGliding(ring(), ring(x = 9))
        assertHeardGliding(ring(strikes = 1), ring(x = 9, strikes = 2), Cue.GLASS_CLICKED to 33)
        assertHeardGliding(ring(), ring(knocks = 1), Cue.BORDER_KNOCKED to 33)
        assertCues(ring(), ring(isWon = true), Cue.MARBLES_PICKED_UP)
        // As the page has it: the chime's recording starts with a moment of silence, for the last pickup to be heard first
        assertCues(ring(), ring(isWon = true).copy(outcome = wonBy(setOf(me))), Cue.MARBLES_PICKED_UP, Cue.GAME_OVER)
    }

    @Test
    fun aMazeIsHeardAsItsBallDropsIntoAHoleOrHitsAWallAndANewRoundStartsSilent() {
        fun maze(x: Int = 0, hole: Int? = null, knocks: Int = 0, round: Int = 0) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Maze(x, 0, hole, knocks, round)), kind = PieceKind.MAZE))),
        )

        assertHeardGliding(maze(), maze(x = 5))
        assertHeardGliding(maze(), maze(x = -50, knocks = 1), Cue.WALL_HIT to 33)
        assertHeardGliding(maze(), maze(x = 50, hole = 3), Cue.HOLE_DROP to 0)
        // The knock is lost in the fall, which is drawn at once
        assertHeardGliding(maze(), maze(x = -50, hole = 3, knocks = 1), Cue.HOLE_DROP to 0)

        // Set back at the start, from a hole or from wherever time ran out
        assertHeardGliding(maze(x = 900, hole = 3, knocks = 2), maze(round = 1))
        assertHeardGliding(maze(x = 900), maze(round = 1))
    }

    @Test
    fun anotherSeatsBoardIsHeardFromAcrossTheTable() {
        fun boards(x: Int = 0, knocks: Int = 0) =
            TableView((0..1).map { seat -> PileView(PileId("board", Seat(seat)), "", PileLayout.STACK, listOf(if (seat == 1) Maze(x, 0, knocks = knocks) else Maze(0, 0)), kind = PieceKind.MAZE) })
        val (was, now) = boards() to boards(500, knocks = 1)

        assertEquals(listOf(Softly(Cue.WALL_HIT, 20) to 33), later(was, now, seat = Seat(0)))
        assertEquals(listOf(Cue.WALL_HIT to 33), later(was, now, seat = Seat(1)))
        assertEquals("by someone without a seat", listOf(Cue.WALL_HIT to 33), later(was, now))
        assertEquals("as quick, but a fifth as loud", mapOf(Cue.ROLLING to (0.2 to rubbed(1.0))), rolling(was, now, Seat(0)))
        assertEquals(mapOf(Cue.ROLLING to (1.0 to rubbed(1.0))), rolling(was, now, Seat(1)))
    }

    @Test
    fun aFrameOfIceIsHeardAsAMalletLandsAndAsEachBlockComesDownOnTheTable() {
        val struck = IceTray(strikes = 1, x = 500, y = 500)
        val landed = struck.copy(hits = listOf(12), landed = 1)

        assertHeardGliding(ice(IceTray()), ice(struck), Cue.ICE_STRUCK to IceTray.SWING)
        assertHeardGliding(ice(struck), ice(struck.copy(hits = listOf(12, 40), landed = 2)), Cue.ICE_LANDED to 12, Cue.ICE_LANDED to 40)
        assertHeardGliding(ice(struck), ice(struck.copy(hits = listOf(12), crash = 30, landed = 2)), Cue.FIGURE_FELL to 30, Cue.ICE_LANDED to 12)
        // Another at the same moment of the next tick is heard too, but none again while no more have landed
        assertHeardGliding(ice(landed), ice(landed.copy(landed = 2)), Cue.ICE_LANDED to 12)
        assertHeardGliding(ice(landed), ice(landed))
    }

    @Test
    fun monkeysAreHeardAsTheirBarrelStartsToPourAsAHookCatchesAndAsOneLandsButForThoseItPours() {
        fun toy(x: Int = 1000, catches: Int = 0, landings: Int = 0, tip: Int = 0) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Monkeys(listOf(Monkeys.Monkey(x, 300)), tip = tip, catches = catches, landings = landings)), kind = PieceKind.MONKEYS))),
        )

        assertHeardGliding(toy(), toy(x = 1100))
        assertHeardGliding(toy(), toy(catches = 1), Cue.HOOK_CAUGHT to 33)
        assertHeardGliding(toy(), toy(landings = 2), Cue.MONKEY_LANDED to 33)
        assertHeardGliding(toy(tip = 144_000), toy(tip = Monkeys.TIPPED), Cue.MONKEYS_POURED to 0)
        assertHeardGliding(toy(tip = Monkeys.TIPPED), toy(landings = 1, tip = Monkeys.TIPPED))
        assertHeardGliding(toy(tip = Monkeys.TIPPED), toy(landings = 1, tip = 80_000))

        // Whoever was offered to hold them hears their own screen, which moves them, to the last of what they did there, and from then on the views again
        assertEquals(emptyList<Pair<Cue, Int>>(), later(toy().view, toy(catches = 1, landings = 1).view, listOf(Move.Hold(pile))))
        assertEquals(listOf(Cue.MONKEY_LANDED to 33), later(toy().view, toy(landings = 1).view, listOf(Move.Hold(PileId("other")))))
    }

    @Test
    fun aTowerOfBlocksIsHeardAsLoudAsItsBlocksStickAndKnockButNotAsTheySlideWhichIsHeardWithItsBoard() {
        fun tower(turn: Int = 1, rubs: Int = 0, stuck: Int = 0, knocked: Int = 0, stage: BlockTower.Stage = BlockTower.Stage.TAKE) = shown().copy(
            view = TableView(listOf(PileView(PileId("tower"), "", PileLayout.STACK, listOf(BlockTower(turn = turn, rubs = rubs, stuck = stuck, knocked = knocked, stage = stage)), kind = PieceKind.BLOCK_TOWER))),
        )

        assertHeardGliding(tower(), tower(rubs = 70))
        assertHeardGliding(tower(), tower(stuck = 55), Softly(Cue.BLOCK_STUCK, 55) to 0)
        assertHeardGliding(tower(knocked = 30), tower(knocked = 70), Softly(Cue.BLOCK_KNOCKED, 40) to 66)
        assertHeardGliding(tower(), tower(knocked = 300, stage = BlockTower.Stage.FELL), Softly(Cue.BLOCK_KNOCKED, 100) to 0)
        assertHeardGliding(tower(stuck = 90, knocked = 60), tower(turn = 2, knocked = 20), Softly(Cue.BLOCK_KNOCKED, 20) to 66)
        assertHeardGliding(tower(knocked = 90), tower(turn = 2))
    }

    private val trap = PileId("trap")

    private fun trap(of: Contraption, vararg beside: Piece) = shown().copy(view = TableView(listOf(PileView(trap, "", PileLayout.STACK, listOf(of) + beside, kind = PieceKind.CONTRAPTION))))

    @Test
    fun aTrapIsHeardAsAPartIsPutOnAPieceFallsAndSomeoneElseSetsOne() {
        val held = Contraption(3, lies = mapOf(LoosePiece.BOOT to Placement(0)), held = LoosePiece.BOOT)

        fun building(built: Int, at: String, part: Int) = trap(Contraption(built)).run {
            copy(view = view.copy(piles = view.piles + listOf("box", "place").map { PileView(PileId(it), "", PileLayout.STACK, listOfNotNull(Token(TokenSheet.MOUSETRAPPARTS.picture(part), "Part").takeIf { _ -> it == at }), kind = PieceKind.PART) }))
        }

        assertCues(building(3, "box", part = 3), building(3, "place", part = 3), Cue.PART_SET)
        assertCues(building(3, "place", part = 3), building(4, "box", part = 4))
        assertCues(building(3, "place", part = 3), trap(Contraption(4)))
        assertCues(trap(held), trap(Contraption(3, falls = 1)), Cue.PART_FELL)
        assertHeardGliding(trap(held), trap(held.copy(held = null)), Cue.PART_SET to 0)
        assertEquals("only as it falls", emptyList<Pair<Heard, Int>>(), later(trap(held).view, trap(Contraption(3, falls = 1)).view))
        assertEquals("on their own screen", emptyList<Pair<Heard, Int>>(), later(trap(held).view, trap(held.copy(held = null)).view, listOf(Move.Hold(trap))))
    }

    @Test
    fun aTrapThatGoesOffIsHeardAsItIsSeenToByWhoeverTurnedItsCrankToo() {
        val goes = ChainReaction(emptyMap(), listOf(Clacked(Clack.KICK, 60), Clacked(Clack.STEP, 310, 81), Clacked(Clack.TOOTH, 6_000)))
        val (was, now) = trap(Contraption(turned = 500)) to trap(Contraption(), goes)

        assertHeardGliding(was, now, Softly(Cue.BUCKET_KICKED, 100) to 60, Softly(Cue.STAIR_KNOCKED, 81) to 310, Softly(Cue.TOOTH_CAUGHT, 100) to 6_000)
        assertEquals(3, later(was.view, now.view, listOf(Move.Hold(trap))).size)
        assertHeardGliding(now, now)
        assertHeardGliding(now, trap(Contraption()))
        assertEquals("to whoever was away as it was set", emptyList<Pair<Heard, Int>>(), later(TableView(emptyList()), now.view))
    }

    @Test
    fun aCrankIsHeardAsFastAsSomeoneElseTurnsIt() {
        fun turning(from: Int, to: Int, vararg offered: Move) = rolling(trap(Contraption(turned = from)).view, trap(Contraption(turned = to)).view, offered = offered.toList())[Cue.CRANK_TURNING]

        assertEquals(1.0 to rubbed(1.0), turning(90, 126))
        assertEquals(0.5 to rubbed(0.5), turning(90, 108))
        assertEquals(0.0, turning(90, 90)!!.first, 0.0)
        assertEquals("as it goes off", 0.0, turning(500, 0)!!.first, 0.0)
        assertEquals("on their own screen", null, turning(90, 126, Move.Hold(trap)))
    }

    @Test
    fun anAlleyIsHeardHalfwayThroughItsGlideAsPucksHitSomethingButACushionOrDropIntoThePitAndARoundIsTakenUpSilent() {
        val rolled = puck.copy(y = 3_000)

        assertHeardGliding(alley(puck), alley(rolled, clacks = 1, bumps = 1, knocks = 1), Cue.BORDER_KNOCKED to 33, Cue.WALL_HIT to 33)
        assertHeardGliding(alley(rolled), alley(rolled.copy(x = -600, y = 300), drops = 1), Cue.DROP to 33)
        assertHeardGliding(alley(rolled), alley())
    }

    @Test
    fun aLaneIsHeardHalfwayThroughItsGlideAsItsDisksMeetOrFallBesideItAsWhatItsBedIsSlidOn() {
        fun lane(bed: Lane.Bed, strikes: Int = 0, falls: Int = 0) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Lane(bed, listOf(Lane.Disk(0, 0, 0)), strikes = strikes, falls = falls)), kind = PieceKind.LANE))),
        )

        for ((bed, met, fell) in listOf(Triple(Lane.Bed.TABLE, Cue.WEIGHTS_MET, Cue.WEIGHT_FELL), Triple(Lane.Bed.COURT, Cue.DISCS_MET, Cue.DISC_FELL))) {
            assertHeardGliding(lane(bed), lane(bed, strikes = 1, falls = 1), met to 33, fell to 33)
            assertHeardGliding(lane(bed, strikes = 1, falls = 1), lane(bed))
        }
    }

    @Test
    fun pucksAreHeardRollingAsFastAsTheFastestIsSeenToGoOnceItSetsOff() {
        fun rolling(before: Snapshot, now: Snapshot) = rolling(before.view, now.view)[Cue.PUCK_ROLLING]?.first ?: 0.0

        assertEquals(0.0, rolling(alley(), alley(puck)), 0.0)
        assertEquals(0.0, rolling(alley(puck), alley(puck.copy(y = 2_625))), 0.0)
        assertEquals(1.0, rolling(alley(puck), alley(puck.copy(x = 600 + 792, y = 2_620 + 1_056))), 0.0)
        assertEquals(0.5, rolling(alley(puck, puck), alley(puck.copy(y = 2_620 + 100), puck.copy(y = 2_620 - 660))), 0.0)
        assertEquals(0.0, rolling(alley(puck), alley()), 0.0)
    }

    @Test
    fun hoopsAreHeardAtEachKnockOnARimAndHalfwayThroughTheGlideAsABallHitsTheCageLandsOrKnocksIntoATrayButNotAsItFlies() {
        val ball = Hoops.Ball(0, -200, 150)
        fun hoops(at: Hoops.Ball = ball, hits: Hoops.Hits = Hoops.Hits()) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Hoops(listOf(at), hits = hits)), kind = PieceKind.HOOPS))),
        )

        assertHeardGliding(hoops(), hoops(ball.copy(y = -100)))
        assertHeardGliding(hoops(), hoops(hits = Hoops.Hits(rim = 1)), Cue.RIM_HIT to 33)
        assertHeardGliding(hoops(hits = Hoops.Hits(rim = 1)), hoops(hits = Hoops.Hits(rim = 3)), Cue.RIM_HIT to 16, Cue.RIM_HIT to 49)
        assertHeardGliding(hoops(), hoops(hits = Hoops.Hits(cage = 2, court = 1, tray = 1)), Cue.CAGE_HIT to 33, Cue.BALL_BOUNCED to 33, Cue.TRAY_KNOCKED to 33)
    }

    @Test
    fun aLeverIsHeardAsItSnapsUpButThisSeatsOwnAsItIsPulled() {
        fun hoops(vararg snaps: Int) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Hoops(emptyList(), snaps.toList())), kind = PieceKind.HOOPS))))

        assertCues(hoops(0, 0), hoops(0, 1), Cue.LEVER_SNAPPED)
        assertCues(hoops(0, 0), hoops(1, 0))
    }

    @Test
    fun aPieceIsHeardAsItIsLaidOnATilingAndNotAsAColorIsPassedOver() {
        val start = Tiling(size = 5, List(2) { TileSet(Dye.BLUE, Seat(it), Polyomino.inTray) }, turn = 0)
        fun tiled(tiling: Tiling) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(tiling), kind = PieceKind.TILING))))

        assertCues(tiled(start), tiled(start.laying(Laid(0, Polyomino.I1))), Cue.TILE_MOVED)
        assertCues(tiled(start), tiled(start.copy(turn = 1)))
    }

    @Test
    fun aQuiltIsHeardAsAPatchIsSewnOnATimeTokenGoesAndButtonsComeIn() {
        val start = Quilting(List(2) { Quilt(5) }, listOf(Patch.HEARTS), turn = 0)
        fun quilted(quilting: Quilting) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(quilting), kind = PieceKind.QUILTING))))

        assertCues(quilted(start), quilted(start.laying(Laid(Patch.HEARTS.ordinal, Patch.HEARTS.shape))), Cue.TILE_MOVED)
        assertCues(quilted(start), quilted(start.with(Quilt(5, at = 2))), Cue.CHECKER_MOVED)
        assertCues(quilted(start), quilted(start.with(Quilt(6))), Cue.CHIPS_MOVED)
        assertCues(quilted(start), quilted(start.copy(turn = 1)))
    }

    @Test
    fun aSpringTrayIsHeardAsADiscComesOutAndAsItsBarJumps() {
        fun tray(vararg left: Int, bar: Int = 16000, held: Int? = null) = shown().copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(SpringTray(List(3) { at -> SpringTray.Spot(DiscSize.SMALL, at * 3000, 0).takeIf { at in left } }, bar, held)), kind = PieceKind.SPRING_TRAY))),
        )

        assertCues(tray(0, 1, 2), tray(0, 2), Cue.LOOSE_ONE_TAKEN)
        assertCues(tray(0, 1, 2), tray(0, 1, 2, held = 1))
        assertCues(tray(0, 1, 2, held = 1), tray(0, 2, bar = 15900), Cue.HELD_ONE_TAKEN)
        assertCues(tray(0, 2), tray(0, bar = 16000 - SpringTray.TICK), Cue.BAR_JUMPED)
    }

    @Test
    fun aStoneIsHeardAsItIsPlacedAndNotBefore() {
        fun crossing(stones: Int = 1, faded: Set<Int> = emptySet()) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, List(stones) { Orb(Dye.BLACK) }, PilePlace.Cell(0, 0, Shade.CROSSING), kind = PieceKind.STONE, faded = faded))))

        assertCues(crossing(stones = 0), crossing(faded = setOf(0)))
        assertCues(crossing(faded = setOf(0)), crossing(), Cue.STONE_MOVED)
    }

    @Test
    fun aHandfulOutOfAHollowSoundsLikeOneAndNotLikeASinglePieceOrOneTaken() {
        fun hollow(held: Int, out: Int) = shown().copy(
            view = TableView(
                listOf(
                    PileView(PileId("pit"), "", PileLayout.HEAP, List(held) { Orb(Dye.RED) }, PilePlace.Cell(0, 0, Shade.PIT), kind = PieceKind.GEM),
                    PileView(PileId("hand", me), "", PileLayout.ROW, List(out) { Orb(Dye.RED) }, kind = PieceKind.GEM),
                ),
            ),
        )

        assertCues(hollow(held = 4, out = 0), hollow(held = 0, out = 4), Cue.HANDFUL_TAKEN)
        assertCues(hollow(held = 1, out = 0), hollow(held = 0, out = 1), Cue.GEM_MOVED)
        assertCues(hollow(held = 0, out = 4), hollow(held = 1, out = 3), Cue.GEM_MOVED)
    }

    @Test
    fun chipsThatAreBetSoundLikeThemAndNotLikeACard() {
        fun staked(vararg chips: Int) = shown().copy(view = TableView(listOf(PileView(pile, "Hand", PileLayout.ROW, cards("7H"), chips = chips.toList()))))

        assertCues(staked(), staked(5), Cue.CHIPS_MOVED)
        assertCues(staked(5), staked(5))
    }

    @Test
    fun penniesAreHeardAsTheyChangeHands() {
        fun has(cents: Int, inPennies: Boolean = true) = shown().copy(view = TableView(emptyList(), cash = listOf(cents), inPennies = inPennies))

        assertCues(has(3), has(4), Cue.COIN_MOVED)
        assertCues(has(4), has(1), Cue.COIN_MOVED)
        assertCues(has(4), has(4))
        assertCues(has(4, inPennies = false), has(1, inPennies = false))
    }

    @Test
    fun aBetOnAFeltIsHeardOnceWhosesoeverItIs() {
        fun felt(chips: List<Int> = emptyList(), theirs: List<Int> = emptyList(), paid: Int = 0) =
            shown().copy(view = TableView(listOf(PileView(pile, "Field", PileLayout.STACK, emptyList(), PilePlace.Cell(0, 0, Shade.BARE), chips = chips, kind = PieceKind.CASINO_CHIP, theirs = theirs, paid = paid), Stakes<PileId>(emptyMap()).rackAt(PilePlace.Cell(1, 1, Shade.BARE)))))

        assertCues(felt(), felt(chips = listOf(5)), Cue.CHIPS_MOVED)
        assertCues(felt(chips = listOf(5)), felt(chips = listOf(5), theirs = listOf(25)), Cue.CHIPS_MOVED)
        assertCues(felt(chips = listOf(5), theirs = listOf(25)), felt(), Cue.CHIPS_MOVED)
        assertCues(felt(chips = listOf(5), theirs = listOf(25)), felt(chips = listOf(5), theirs = listOf(25)))
        assertCues(felt(chips = listOf(5)), felt(chips = listOf(5), paid = 25), Cue.CHIPS_MOVED)
        assertEquals("as they go on", listOf(Cue.CHIPS_MOVED to GOES_ON), later(felt(chips = listOf(5)).view, felt(chips = listOf(5), paid = 25).view))
        assertEquals("and not again", emptyList<Pair<Cue, Int>>(), later(felt(chips = listOf(5), paid = 25).view, felt(paid = 25).view))
        assertCues(felt(chips = listOf(5), paid = 25), felt(chips = listOf(5)))
    }

    @Test
    fun aDieIsHeardToBeTurnedOnceWhatIsAddedToItIsThereAndNotToBeRolledAsItIsPutAside() {
        val (card, middle, side) = listOf("card", "middle", "side").map(::PileId)

        fun table(die: Int, isAside: Boolean = false, isAdded: Boolean = false): Snapshot {
            fun cell(id: PileId, isThere: Boolean, piece: Piece, kind: PieceKind) = PileView(id, "", PileLayout.STACK, listOf(piece).filter { isThere }, PilePlace.Cell(0, 0), kind = kind)

            return shown().copy(view = TableView(listOf(
                cell(card, true, Card(Rank.KING, Suit.SPADES), PieceKind.CARD).copy(tally = "+1"),
                cell(middle, !isAside, Die(die), PieceKind.DIE).copy(sources = if (isAdded) listOf(side, card) else listOf(side)),
                cell(side, isAside, Die(die), PieceKind.DIE).copy(rolls = listOf(1), sources = listOf(middle)),
            )))
        }

        assertCues(table(3), table(4, isAdded = true))
        assertEquals(listOf(Cue.PIECE_TURNED to ADDED_MILLIS), later(table(3).view, table(4, isAdded = true).view))
        assertCues(table(4, isAdded = true), table(4, isAside = true))
    }

    @Test
    fun aTileThatIsShutClacks() {
        fun box(isUp: Boolean) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Flap(7, isUp)), PilePlace.Cell(0, 0), kind = PieceKind.FLAP))))

        assertCues(box(isUp = true), box(isUp = false), Cue.FLAP_MOVED)
    }

    @Test
    fun whatIsHeardWithANoticeIsHeardOnceItIsSaid() {
        val knocked = shown().copy(view = shown().view.copy(notice = Notice("knocks", other, Sound.KNOCK)))

        assertCues(shown(), knocked, Cue.KNOCK)
        assertCues(knocked, knocked)
        assertCues(before = null, knocked)
    }

    @Test
    fun aPieceTakenOffABoardSoundsLikeItAndOneThatMovesOnItDoesNot() {
        assertCues(board("a"), board("c"), Cue.CHECKER_MOVED)
        assertCues(board("a", "b"), board("c", taken = 1), Cue.CHECKER_MOVED, Cue.PIECE_TAKEN)
    }

    @Test
    fun aCardDrawnFromADeckOnABoardIsNotTakenOffIt() {
        fun drawn(count: Int): Snapshot {
            val deck = PileView(PileId("deck"), "", PileLayout.STACK, List(9 - count) { null }, PilePlace.Cell(0, 0, Shade.MARQUEE), kind = PieceKind.PHRASE)

            return shown().copy(view = TableView(listOf(deck, PileView(PileId("hand", me), "", PileLayout.SPREAD, List(count) { Phrase("$it") }, kind = PieceKind.PHRASE))))
        }

        assertCues(drawn(1), drawn(2), Cue.CARD_MOVED)
    }

    @Test
    fun aQuestionThatIsChosenSoundsLikeOneCardToEverybody() {
        val start = WhositState(listOf(Role.SPY, Role.HERO, Role.JUDGE), List(3) { listOf(Question.ANY) }, emptyList(), turn = me, seed = 1)
        val choosing = start.copy(hands = List(3) { emptyList() }, phase = Phase.Choosing(other))
        val asked = choosing.copy(phase = Phase.Answering(other, Asked(Question.ANY, Question.CHILD)))

        for (seat in start.seats) {
            val (first, second, third) = listOf(start, choosing, asked).map { shown().copy(view = Whosit.view(it, seat)) }

            assertCues(first, second, Cue.CARD_MOVED)
            assertCues(second, third, Cue.CARD_MOVED)
        }
    }

    @Test
    fun onAPrintedBoardOnlyAPieceThatTravelsIsHeard() {
        fun board(red: String, reach: List<String> = emptyList(), rolls: Int = 1): Snapshot {
            fun space(name: String, pieces: List<Token>) = PileView(PileId(name), "", PileLayout.SPREAD, pieces, PilePlace.Cell(0, 0, Shade.BARE), kind = PieceKind.TOKEN)
            val spaces = listOf(Token(0, "Red"), Token(1, "Blue")).groupBy { if (it.picture == 0) red else "hall" }.map { (name, pieces) -> space(name, pieces) }

            val dice = PileView(PileId("dice"), "", PileLayout.SPREAD, listOf(Die(2)), PilePlace.Cell(1, 1, Shade.BARE), kind = PieceKind.DIE, rolls = listOf(rolls))

            return shown().copy(view = TableView(spaces + reach.map { space(it, emptyList()) } + dice, board = PrintedBoard.MANSION))
        }
        val cards = shown().copy(view = TableView(listOf(PileView(PileId("pick"), "", PileLayout.STACK, listOf(PictureCard(0, "Red")), PilePlace.Cell(0, 0, Shade.CHOICE), kind = PieceKind.PICTURE_CARD)), board = PrintedBoard.MANSION))

        assertCues(board("hall"), board("hall", reach = listOf("a1", "a2")))
        assertCues(board("hall", reach = listOf("a1", "a2")), board("a1", reach = listOf("a2")), Cue.CHECKER_MOVED)
        assertCues(board("a1"), cards)
        assertCues(cards, board("a1"))
        assertCues(board("a1"), board("a1", rolls = 2), Cue.DIE_ROLLED)
    }

    @Test
    fun aPieceTurnedOverOnABoardSoundsLikeIt() = assertCues(board("a", "b"), board("a", "B"), Cue.PIECE_TURNED)

    @Test
    fun aPieceDroppedIntoAnUprightBoardSoundsLikeItAndNotLikeOneThatIsPutDown() {
        fun upright(dropped: Int): Snapshot {
            fun discs(count: Int) = List(count) { Checker(PieceColor.RED) }
            val column = PileView(PileId("a"), "", PileLayout.COLUMN, discs(dropped), PilePlace.Cell(0, 0, Shade.HOLES, rows = 6), kind = PieceKind.CHECKER)

            return shown().copy(view = TableView(listOf(column, PileView(PileId("discs", me), "", PileLayout.STACK, discs(9 - dropped), kind = PieceKind.CHECKER))))
        }

        assertCues(upright(1), upright(2), Cue.PIECE_DROPPED)
    }

    @Test
    fun aSeatThatCanMoveOutOfTurnIsToldOnlyOfItsTurn() {
        val slap = shown(mine = true).copy(toAct = setOf(other))

        assertCues(before = null, slap)
        assertCues(slap, shown("7H", mine = true), Cue.CARD_MOVED, Cue.YOUR_TURN)
        assertCues(shown(mine = true), shown("7H", mine = true).copy(toAct = setOf(other)), Cue.CARD_MOVED)
    }

    @Test
    fun whereEverySeatMayActAtOnceItIsNobodysTurnUntilOneIsWaitedOn() {
        val everyone = shown(mine = true, bothMayAct = true)

        assertCues(before = null, everyone)
        assertCues(shown(), shown("7H", mine = true, bothMayAct = true), Cue.CARD_MOVED)
        assertCues(everyone, shown("7H", mine = true), Cue.CARD_MOVED, Cue.YOUR_TURN)
    }

    @Test
    fun aTurnThatPassesFromOneSeatToSeveralIsToldToEach() = assertCues(shown(), shown("7H", mine = true).copy(toAct = setOf(me, Seat(2))), Cue.CARD_MOVED, Cue.YOUR_TURN)

    @Test
    fun aTurnGoesOnThroughTheTimeThereIsToRespondToIt() {
        fun Snapshot.silenced(timer: Timer? = null) = copy(view = view.copy(silence = "OK"), timer = timer)
        val turn = shown(mine = true).silenced()
        val theirs = shown().silenced()
        val window = shown(mine = true).silenced(Timer(5.seconds, TimeSource.Monotonic.markNow())).copy(promptedSince = listOf(0))

        assertCues(before = null, window)
        assertCues(theirs, turn, Cue.YOUR_TURN)
        assertCues(theirs, window.copy(timer = null), Cue.YOUR_TURN)
    }

    /** As the draw of a tile that another may claim. */
    @Test
    fun whoeverTheTableWaitsForIsToldThoughOthersMayBeFaster() = assertCues(shown(), shown(mine = true).copy(promptedSince = listOf(0)), Cue.YOUR_TURN)

    @Test
    fun aSeatThatIsOutOfCardsIsNotOneTheOthersCouldBeWaitingFor() {
        fun hand(seat: Seat, cards: String) = PileView(PileId("hand", seat), "Hand", PileLayout.SPREAD, cards(cards))
        fun withOneOut(now: Snapshot) = now.copy(view = TableView(listOf(hand(me, "7H"), hand(other, "8H"), hand(Seat(2), ""))))

        assertCues(before = null, withOneOut(shown(mine = true, bothMayAct = true)))
        assertCues(before = null, withOneOut(shown(mine = true)), Cue.YOUR_TURN)
    }

    /** Whose cards alone are shown, though they are done. */
    @Test
    fun aLookAtTheCardsOfAnotherIsNoTurn() {
        val look = shown(mine = true).copy(view = TableView(listOf(PileView(PileId("hand", other), "Hand", PileLayout.SPREAD, cards("8H")))), toAct = setOf(me, Seat(2)))

        assertCues(before = null, look, Cue.YOUR_TURN)
        assertCues(before = null, look.copy(moves = listOf(backToYours)))
    }

    @Test
    fun theOneSeatWithACardLeftToPlayIsStillToldItIsItsTurn() {
        val lastCard = shown(mine = true).copy(view = TableView(listOf(PileView(PileId("hand", me), "Hand", PileLayout.SPREAD, cards("7H")))))

        assertCues(before = null, lastCard, Cue.YOUR_TURN)
    }

    @Test
    fun aCardMovedByAnyoneIsHeardEvenDuringATurn() {
        assertCues(shown(), shown("7H"), Cue.CARD_MOVED)
        assertCues(shown(mine = true), shown("7H"), Cue.CARD_MOVED)
        assertCues(shown(mine = true), shown("7H", mine = true), Cue.CARD_MOVED)
    }

    @Test
    fun diceAreHeardWhenTheyAreRolledAndNotWhenTheyAreShown() {
        assertCues(dice(null, null), dice(2, 5))
        assertCues(dice(2, 5), dice(2, 5, times = 2), Cue.DIE_ROLLED)
        assertCues(dice(2, 5, 1), dice(2, 5, 1, times = 2), Cue.DICE_ROLLED)
    }

    @Test
    fun aDominoSoundsLikeNoCard() {
        fun laid(vararg tiles: Domino) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.ROW, tiles.toList(), kind = PieceKind.DOMINO))))

        assertCues(laid(), laid(Domino(6, 6)), Cue.TILE_MOVED)
    }

    @Test
    fun theFirstRollOfAGameIsHeardAndNotOneMadeBeforeComingBackToIt() {
        assertCues(dice(null, null, times = 0), dice(2, 5), Cue.DIE_ROLLED)
        assertCues(before = null, dice(2, 5))
    }

    @Test
    fun theEndOfAGameIsHeardOnce() {
        assertCues(shown(), shown("7H", over = true), Cue.CARD_MOVED, Cue.GAME_OVER)
        assertCues(shown("7H", over = true), shown("7H", over = true, said = "wins"))
        assertCues(before = null, shown(over = true))
    }

    @Test
    fun nothingIsHeardOfWhatMovesNoCard() {
        assertCues(before = null, shown("7H"))
        assertCues(shown("7H"), shown("7H", said = "passes"))
        assertCues(shown(mine = true), shown())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TableCuesTest {
    private class WrittenLink(now: Snapshot = shown()) : SeatLink {
        override val seat = me
        override val snapshots = MutableStateFlow(now)

        override val nudges = MutableStateFlow(emptyMap<Seat, Seat?>())

        override fun play(move: Move, seen: Int) = Unit
    }

    private val cues = TestCues()
    private var settings = CueSettings()
    private val tableCues = TableCues { settings }
    private val games = MutableStateFlow(emptyList<SeatLink>())

    private fun TestScope.follow(vararg links: SeatLink, setsOff: suspend () -> Unit = {}) {
        games.value = links.toList()
        backgroundScope.launch { tableCues.follow(games, cues, setsOff) }
        runCurrent()
    }

    private fun TestScope.show(link: WrittenLink, now: Snapshot) {
        link.snapshots.value = now
        runCurrent()
    }

    /** A turn taken after another seat's card, which then ends the game. */
    private fun TestScope.playAGame() {
        val link = WrittenLink()
        follow(link)
        listOf(shown("7H"), shown("7H 8H", mine = true), shown("7H 8H 9H", over = true)).forEach { show(link, it) }
    }

    private fun TestScope.wait(seconds: Int) {
        advanceTimeBy(seconds.seconds)
        runCurrent()
    }

    private fun ticking(every: Int?, vararg cards: String) = shown(cards.joinToString(" ")).run { copy(view = view.copy(ticks = every)) }

    @Test
    fun aLastMoveThatIsPlayedAgainIsHeardAgainButCallsNobody() = runTest {
        val link = WrittenLink(shown("7H"))
        follow(link)
        show(link, shown("7H 8H", mine = true))
        assertEquals(listOf(Cue.CARD_MOVED, Cue.YOUR_TURN), cues.heard)

        show(link, shown("7H", mine = true).copy(replays = 1, isReplay = true, moves = emptyList()))
        assertEquals("nothing goes back to where it was", 2, cues.heard.size)
        show(link, shown("7H 8H", mine = true).copy(replays = 1))
        assertEquals(listOf(Cue.CARD_MOVED), cues.heard.drop(2))
    }

    @Test
    fun aTimerTicksAtItsOwnPaceWhateverIsPlayedUntilItStops() = runTest {
        val link = WrittenLink()
        follow(link)
        show(link, ticking(400))
        wait(1)
        assertEquals(3, cues.heard.size)

        show(link, ticking(400, "7H"))
        assertEquals(1, cues.heard.count { it != Cue.TICK })
        advanceTimeBy(199)
        assertEquals(3, cues.heard.count { it == Cue.TICK })

        show(link, ticking(100, "7H"))
        wait(1)
        assertEquals(14, cues.heard.count { it == Cue.TICK })

        show(link, ticking(null, "7H"))
        wait(5)
        assertEquals(14, cues.heard.count { it == Cue.TICK })
        assertEquals(emptyList<Cue>(), cues.felt)
    }

    @Test
    fun aPuckIsKeptHeardRollingAsLoudAndAsQuickAsItGoesUntilItStopsOrNoMoreIsShown() = runTest {
        settings = CueSettings(soundVolume = 0.5f)
        val link = WrittenLink(alley(puck))
        follow(link)
        listOf(1_320, 3 * 1_320, 331 + 3 * 1_320, 336 + 3 * 1_320).forEach { y -> show(link, alley(puck.copy(y = puck.y + y))) }

        assertEquals(listOf(0.5f to 1f, 0.5f to 1.414f, 0.125f to 0.501f, 0f to 0.5f), cues.kept.map { round(it.volume * 1000) / 1000 to round(it.pace * 1000) / 1000 })

        show(link, alley(puck.copy(y = 0)))
        advanceTimeBy(199)
        runCurrent()
        assertEquals(0.5f, cues.kept.last().volume)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(0f, cues.kept.last().volume)

        show(link, alley(puck))
        games.value = emptyList()
        runCurrent()
        assertEquals(listOf(Cue.PUCK_ROLLING), cues.kept.filter { it.volume > 0 }.map { it.heard }.distinct())
        assertEquals(0f, cues.kept.last { it.heard == Cue.PUCK_ROLLING }.volume)
        assertEquals(emptyList<Heard>(), cues.heard)
    }

    @Test
    fun whatIsOnTheTableIsReadyToBeHeardAsItIsFirstSeen() = runTest {
        fun at(machine: PrintedBoard) = set(MoneyReels(machine, listOf("-"), listOf(0, 0, 0), played = 3, bet = 10), times = 0)
        val link = WrittenLink(at(PrintedBoard.CASH_MACHINE))
        val turning = setOf(MoneyCue.CASH_TURNING, MoneyCue.REDHOT_TURNING)
        follow(link)
        assertEquals(setOf<Heard>(MoneyCue.CASH_TURNING), cues.readied.last() intersect turning)

        show(link, at(PrintedBoard.TRIPLE_RED_HOT))
        assertEquals(setOf<Heard>(MoneyCue.REDHOT_TURNING), cues.readied.last() intersect turning)
    }

    @Test
    fun whatAMachineKeepsGoingStopsAsItSetsOffAnewThoughThatKeepsNothing() = runTest {
        fun machine(rolls: Int, vararg stops: Int) =
            set(MoneyReels(PrintedBoard.CASH_MACHINE, listOf("-"), listOf(0, 0, 0), played = 3, bet = 10, spins = listOf(ReelSpin(listOf(0, 0, 0), stops.toList()))), rolls)
        val link = WrittenLink(machine(rolls = 0, -1, -1, -1))
        follow(link)

        show(link, machine(rolls = 1, 1_300, 2_000, 2_650))
        assertEquals(listOf(MoneyCue.CASH_TURNING to true), cues.kept.map { it.heard to (it.volume > 0) })
        show(link, machine(rolls = 2, 0, 0, 0))
        assertEquals(MoneyCue.CASH_TURNING to 0f, cues.kept.last().run { heard to volume })
        wait(5)
        assertEquals("and is not heard again", 2, cues.kept.size)
    }

    @Test
    fun aBallIsKeptHeardRollingDownAChuteAndOutToItsTrayAsLoudAndAsQuickAsRecordedButNotWhileTheTableStandsStill() = runTest {
        settings = CueSettings(soundVolume = 0.5f)
        fun hoops(z: Int, isRolling: Boolean, version: Int = 0) = shown().copy(
            version = version,
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Hoops(listOf(Hoops.Ball(0, -55, z, Hoops.BallState.CHUTE)), isRolling = isRolling)), kind = PieceKind.HOOPS))),
        )
        val link = WrittenLink(hoops(190, isRolling = false))
        follow(link)
        listOf(156, 116).forEach { z -> show(link, hoops(z, isRolling = true)) }
        // Shown again as it was, as while the game is paused
        show(link, hoops(116, isRolling = true, version = 1))
        show(link, hoops(76, isRolling = false))

        assertEquals(listOf(0.5f, 0.5f, 0f), cues.kept.map { it.volume })
        assertEquals(listOf(Cue.CHUTE_ROLLING), cues.kept.map { it.heard }.distinct())
        assertEquals(listOf(1f), cues.kept.filter { it.volume > 0 }.map { it.pace }.distinct())
    }

    @Test
    fun aSteelBallIsKeptHeardAsItRollsHoweverOftenBoardsAreTilted() = runTest {
        var version = 0
        fun mazes(x: Int, others: Int = 500) = shown().copy(
            version = version++,
            view = TableView(listOf(x, others).mapIndexed { seat, at -> PileView(PileId("board", Seat(seat)), "", PileLayout.STACK, listOf(Maze(at, 2_000)), kind = PieceKind.MAZE) }),
        )
        val link = WrittenLink(mazes(0))
        follow(link) { delay(32) }

        for (tick in 1..10) {
            show(link, mazes(tick * 50, others = 500 - tick))
            // A tilt is not seen in the view, which then is as it was
            repeat(4) {
                advanceTimeBy(16)
                show(link, mazes(tick * 50, others = 500 - tick))
            }
        }

        assertEquals("the fastest of all, without a break", List(10) { 0.4f }, cues.kept.map { it.volume })
        wait(1)
        assertEquals(0f, cues.kept.last().volume)
    }

    @Test
    fun aTimerWoundUpByHandIsHeardAsClockwork() = runTest {
        val dial = Panel(PanelMake.DIAL, "0").at(bare(0, 0, 4, 4), PileId("dial"))
        follow(WrittenLink(ticking(1_000).run { copy(view = view.copy(piles = view.piles + dial)) }))
        wait(2)

        assertEquals(List(3) { Cue.CLOCKWORK }, cues.heard)
    }

    @Test
    fun aLightClicksAsItJumpsInTimeWithTheTimer() = runTest {
        val light = SlideBoard(List(SlideBoard.SQUARES) { square -> List(3) { TokenSheet.SHOWSLIDES.picture(square + it) } }, after = null).let { PileView(PileId("board"), "", PileLayout.STACK, listOf(it), bare(0, 0, 4, 4), kind = PieceKind.PROP) }
        follow(WrittenLink(ticking(SlideBoard.JUMP).run { copy(view = view.copy(piles = view.piles + light)) }))
        wait(2)

        assertEquals(List(1 + 2_000 / SlideBoard.JUMP) { Cue.PROP_HIT }, cues.heard)
    }

    @Test
    fun everyCueIsHeardAndAllButCardsMovingAreFelt() = runTest {
        playAGame()

        assertEquals(listOf(Cue.CARD_MOVED, Cue.CARD_MOVED, Cue.YOUR_TURN, Cue.CARD_MOVED, Cue.GAME_OVER), cues.heard)
        assertEquals(listOf(Cue.YOUR_TURN, Cue.GAME_OVER), cues.felt)
    }

    @Test
    fun diceRolledAreHeardAndNotFelt() = runTest {
        val link = WrittenLink(dice(2, 5))
        follow(link)
        show(link, dice(4, 4, times = 2))

        assertEquals(listOf(listOf(Cue.DIE_ROLLED), emptyList()), listOf(cues.heard, cues.felt))
    }

    @Test
    fun aPropIsHeardEachTimeThatItHitsSomethingAndNotAfterwards() = runTest {
        val link = WrittenLink(set(Climb(), 0))
        follow(link)

        show(link, set(Climb(to = 3), 1))
        assertEquals(listOf(Cue.PROP_HIT), cues.heard)
        advanceTimeBy(Climb.STEP.milliseconds)
        runCurrent()
        assertEquals(2, cues.heard.size)
        wait(5)
        assertEquals(3, cues.heard.size)

        val chip = ChipDrop(List(ChipDrop.ROWS) { it % 2 })
        show(link, set(chip, 2))
        assertEquals(3, cues.heard.size)
        advanceTimeBy(chip.millis.milliseconds)
        assertEquals(List(3 + ChipDrop.ROWS) { Cue.PROP_HIT }, cues.heard)
    }

    @Test
    fun aRouletteBallIsHeardAsItRunsAndThenAtEachStrike() = runTest {
        val link = WrittenLink(set(RouletteWheel(), 0))
        follow(link)

        show(link, set(RouletteWheel(), 1))
        assertEquals(listOf(Cue.BALL_ROLLED), cues.heard)
        advanceTimeBy(RouletteWheel.MILLIS.milliseconds)
        assertEquals(listOf(Cue.BALL_ROLLED, Cue.BALL_STRUCK), cues.heard)

        show(link, set(RouletteWheel(strikes = listOf(RouletteWheel.Strike(2_400, 100, 50), RouletteWheel.Strike(2_600, 0, 10), RouletteWheel.Strike(2_700, 0))), 2))
        advanceTimeBy(RouletteWheel.MILLIS.milliseconds)
        assertEquals("a strike after a low flight is quieter", listOf(Cue.BALL_ROLLED, Cue.BALL_STRUCK, Cue.BALL_STRUCK, Cue.BALL_RATTLED), cues.heard.takeLast(4))
    }

    @Test
    fun whatGoesItsOwnWayIsHeardFromWhenItSetsOff() = runTest {
        val link = WrittenLink(set(RouletteWheel(), 0))
        follow(link) { delay(300.milliseconds) }

        show(link, set(RouletteWheel(), 1))
        advanceTimeBy(300.milliseconds)
        assertEquals(emptyList<Cue>(), cues.heard)
        advanceTimeBy(RouletteWheel.STRIKES.first().at.milliseconds)
        assertEquals(listOf(Cue.BALL_ROLLED), cues.heard)
        runCurrent()
        assertEquals(listOf(Cue.BALL_ROLLED, Cue.BALL_STRUCK), cues.heard)
    }

    @Test
    fun whatRollsIsNoLongerHeardOnceItsBoardIsGone() = runTest {
        val link = WrittenLink(alley(puck))
        follow(link)
        show(link, alley(puck.copy(y = puck.y + 1_320)))
        show(link, shown("7H"))
        wait(1)

        assertEquals(listOf(1f, 0f), cues.kept.map { it.volume })
    }

    @Test
    fun lensesBuzzOnceAsTheyStartToWhetherOrNotTheyLightAnything() = runTest {
        val link = WrittenLink(lenses())
        follow(link)

        listOf(lenses(isBuzzing = true), lenses(1, isBuzzing = true), lenses(), lenses(2, isBuzzing = true)).forEach { show(link, it) }
        wait(3)

        assertEquals(listOf(Cue.RAZZ, Cue.RAZZ), cues.heard)
    }

    @Test
    fun marblesInATubeAreHeardAsTheyHitSomethingAndNotAgainWhileTheyLieStill() = runTest {
        fun tube(high: Int, vararg hits: Int) = shown().copy(view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Tube(listOf(Tube.Ball(0, 0, high)), listOf(me), Dye.BLUE, hits.toList())), kind = PieceKind.TUBE))))
        val link = WrittenLink(tube(900))
        follow(link)

        show(link, tube(500, 10, 40))
        advanceTimeBy(20.milliseconds)
        assertEquals(listOf(Cue.MARBLE_STRUCK), cues.heard)
        advanceTimeBy(30.milliseconds)
        assertEquals(listOf(Cue.MARBLE_STRUCK, Cue.MARBLE_STRUCK), cues.heard)

        show(link, tube(500, 10, 40).run { copy(view = view.copy(notice = Notice("drops none"))) })
        wait(1)
        assertEquals(2, cues.heard.size)
    }

    @Test
    fun everyCueIsHeardAtTheChosenVolume() = runTest {
        settings = CueSettings(soundVolume = 0.3f)
        playAGame()

        assertEquals(List(5) { 0.3f }, cues.volumes)
    }

    @Test
    fun withSoundOffNothingIsHeard() = runTest {
        settings = CueSettings(sound = false)
        playAGame()

        assertEquals(listOf(0, 2), listOf(cues.heard.size, cues.felt.size))
    }

    @Test
    fun withTheTurnSoundOffATurnAndItsRemindersAreOnlyFelt() = runTest {
        settings = CueSettings(turnSound = false, reminder = 20.seconds)
        val link = WrittenLink()
        follow(link)

        show(link, shown("7H", mine = true))
        wait(20)
        show(link, shown("7H 8H", over = true))

        assertEquals(listOf(Cue.CARD_MOVED, Cue.CARD_MOVED, Cue.GAME_OVER), cues.heard)
        assertEquals(listOf(Cue.YOUR_TURN, Cue.YOUR_TURN, Cue.GAME_OVER), cues.felt)
    }

    @Test
    fun withTheGameInSightOnlyAReminderIsFelt() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink()
        follow(link)

        show(link, shown("7H", mine = true))
        assertEquals("as the turn comes", emptyList<Cue>(), cues.feltInSight)
        wait(20)
        show(link, shown("7H 8H", over = true))

        assertEquals(listOf(Cue.YOUR_TURN), cues.feltInSight)
    }

    private fun TestScope.nudge(link: WrittenLink, by: Seat?) {
        link.nudges.value = mapOf(me to by)
        runCurrent()
    }

    @Test
    fun aNudgeIsHeardAndFeltInSightAndCallsAPlayerBackAsTheirSettingsHaveIt() = runTest {
        val link = WrittenLink(shown(mine = true))
        follow(link)
        nudge(link, by = null)
        assertEquals("before anyone nudges", emptyList<Cue>(), cues.feltInSight)
        // The turn itself
        cues.heard.clear()
        cues.felt.clear()

        nudge(link, by = Seat(1))
        assertEquals(listOf(listOf(Cue.YOUR_TURN), listOf(Cue.YOUR_TURN)), listOf(cues.heard, cues.feltInSight))
        assertEquals(listOf(true, true), listOf(cues.isCalling, cues.isCallLoud))

        nudge(link, by = null)
        settings = CueSettings(sound = false, reminder = null)
        nudge(link, by = Seat(1))
        assertEquals("with sound off", listOf(1, 2), listOf(cues.heard.size, cues.felt.size))

        nudge(link, by = null)
        settings = CueSettings(turnSound = false, vibration = false)
        nudge(link, by = Seat(1))
        assertEquals("with neither", listOf(1, 2), listOf(cues.heard.size, cues.felt.size))
        assertEquals(false, cues.isCallLoud)
    }

    @Test
    fun aNudgeAlreadyHeardIsNotHeardAgainAsTheTableIsFollowedAnew() = runTest {
        val link = WrittenLink(shown(mine = true))
        nudge(link, by = Seat(1))
        follow(link)

        assertEquals("the turn alone", listOf(listOf(Cue.YOUR_TURN), emptyList<Cue>()), listOf(cues.heard, cues.feltInSight))
    }

    @Test
    fun nobodyIsRemindedWhileWhatTheyHoldMoves() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink()
        fun held(x: Int) = shown(mine = true).copy(
            view = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(Monkeys(listOf(Monkeys.Monkey(x, 300)))), kind = PieceKind.MONKEYS))),
            moves = listOf(Move.Hold(pile)),
        )
        follow(link)

        repeat(4) {
            show(link, held(1000 * it))
            wait(15)
        }
        assertEquals("while it moves", emptyList<Cue>(), cues.feltInSight)

        wait(5)
        assertEquals("once it has lain as long", listOf(Cue.YOUR_TURN), cues.feltInSight)
    }

    @Test
    fun withVibrationOffNothingIsFelt() = runTest {
        settings = CueSettings(vibration = false)
        playAGame()

        assertEquals(listOf(5, 0), listOf(cues.heard.size, cues.felt.size))
    }

    @Test
    fun aPhoneEveryonePlaysAroundTellsNobodyItIsTheirTurn() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val first = WrittenLink()
        follow(first, WrittenLink())

        show(first, shown(mine = true))
        show(first, shown("7H", mine = true))
        wait(60)

        assertEquals(listOf(Cue.CARD_MOVED), cues.heard)
    }

    @Test
    fun aCardThatGivesASeatItsTurnIsStillHeardOnAPhoneEveryonePlaysAround() = runTest {
        val first = WrittenLink()
        follow(first, WrittenLink())

        show(first, shown("7H", mine = true))

        assertEquals(listOf(Cue.CARD_MOVED), cues.heard)
    }

    @Test
    fun aTurnIsNotToldAgainWhenTheLineIsBackOrTheScreenIsRebuilt() = runTest {
        val link = WrittenLink(shown(mine = true))
        follow(link)

        games.value = emptyList()
        runCurrent()
        games.value = listOf(link)
        runCurrent()
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)

        follow(link)
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)
    }

    @Test
    fun aTurnIsToldOfOnceHoweverOftenThereIsTimeToRespondInIt() = runTest {
        fun Snapshot.silenced() = copy(view = view.copy(silence = "OK"))
        val turn = shown(mine = true).silenced()
        val window = turn.copy(promptedSince = listOf(0), timer = Timer(5.seconds, TimeSource.Monotonic.markNow()))
        val step = shown().silenced().copy(toAct = emptySet())
        val link = WrittenLink(shown().silenced())
        follow(link)

        for (now in listOf(turn, window, step, turn)) show(link, now)
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)

        for (now in listOf(shown().silenced(), window, step, turn)) show(link, now)
        assertEquals("another's was between", listOf(Cue.YOUR_TURN, Cue.YOUR_TURN), cues.heard)
    }

    @Test
    fun aGameThatEndedWhileTheLineWasDownIsHeardToHaveOnceItIsBack() = runTest {
        val link = WrittenLink()
        follow(link)

        games.value = emptyList()
        runCurrent()
        show(link, shown("7H", over = true))
        games.value = listOf(link)
        runCurrent()

        assertEquals(listOf(Cue.CARD_MOVED, Cue.GAME_OVER), cues.heard)
    }

    @Test
    fun theNextGameIsFollowedInPlaceOfTheLast() = runTest {
        val last = WrittenLink()
        follow(last)

        games.value = emptyList()
        runCurrent()
        show(last, shown(mine = true))
        assertEquals(emptyList<Cue>(), cues.heard)

        games.value = listOf(WrittenLink(shown(mine = true)))
        runCurrent()
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)
    }

    @Test
    fun aSeatKeptWaitingOnIsRemindedOnceAnIntervalUntilItMoves() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true))
        follow(link)

        wait(19)
        assertEquals(1, cues.heard.size)
        wait(1)
        assertEquals(2, cues.heard.size)
        wait(20)
        assertEquals(List(3) { Cue.YOUR_TURN }, cues.felt)

        show(link, shown())
        wait(100)
        assertEquals(3, cues.heard.size)
    }

    @Test
    fun anotherSeatsMoveDoesNotPutAReminderOffAndAnotherTurnOfItsOwnDoes() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true, offeredSince = 1))
        follow(link)

        wait(15)
        show(link, shown("7H", mine = true, offeredSince = 1))
        wait(5)
        assertEquals(2, cues.felt.size)

        wait(15)
        show(link, shown("7H 8H", mine = true, offeredSince = 2))
        wait(15)
        assertEquals(2, cues.felt.size)
        wait(5)
        assertEquals(3, cues.felt.size)
    }

    @Test
    fun aTowerIsHeardByWhatItDoesAndNotAsItComesAndGoes() = runTest {
        val link = WrittenLink(towered(Tower(), things = 0))
        follow(link)
        fun heard() = cues.heard.toList().also { cues.heard.clear() }

        show(link, towered(Tower(0, 3, isOut = true), things = 1))
        assertEquals("its motor, as it sets off", listOf<Heard>(Cue.MOTOR_TURNED), heard())
        advanceTimeBy(1_320)
        assertEquals("and from each stop to the next", listOf<Heard>(Cue.MOTOR_TURNED, Cue.MOTOR_STOPPED), heard())

        show(link, towered(Tower(3, picture = TowerPicture.BRASS_KEY, tune = TowerTune.BEEP, isOut = true), things = 2, keys = 2))
        assertEquals("and the key that is found", setOf(Tune(TowerTune.BEEP), Cue.CHECKER_MOVED), heard().toSet())

        show(link, towered(Tower(3), things = 2, keys = 2))
        assertEquals("as it goes back", emptyList<Heard>(), heard())

        show(link, towered(Tower(3, tune = TowerTune.TURN_OVER), things = 3, keys = 2))
        assertEquals("while it lies there", listOf<Heard>(Tune(TowerTune.TURN_OVER)), heard())

        show(link, towered(Tower(3, tune = TowerTune.DOOR_OPENS, isOut = true), things = 4, keys = 2))
        assertEquals("as it comes out", listOf<Heard>(Tune(TowerTune.DOOR_OPENS)), heard())

        show(link, towered(Tower(3, tune = TowerTune.FRONTIER), things = 5, keys = 2))
        assertEquals("and as it lies down", listOf<Heard>(Tune(TowerTune.FRONTIER)), heard())
    }

    @Test
    fun whatGlidesIsNotHeardWhereTheBoardIsHeldUpPastItsTimeAsOutOfSight() = runTest {
        val link = WrittenLink(alley(puck))
        follow(link, setsOff = { delay(1_000) })

        show(link, alley(puck.copy(y = 3_000), knocks = 1))
        advanceTimeBy(2_000)
        assertEquals(emptyList<Heard>(), cues.heard)
    }

    @Test
    fun whatTheTowerDidIsNotHeardOnceItDoesTheNextThing() = runTest {
        val link = WrittenLink(towered(Tower(), things = 0))
        follow(link, setsOff = { delay(30) })

        show(link, towered(Tower(0, tune = TowerTune.HORN, isOut = true), things = 1))
        show(link, towered(Tower(0, 6, isOut = true), things = 2))
        advanceTimeBy(500)
        show(link, towered(Tower(6, picture = TowerPicture.BRIGANDS, tune = TowerTune.BEEP, isOut = true), things = 3))
        advanceTimeBy(4_000)
        assertEquals(listOf(Cue.MOTOR_TURNED, Cue.MOTOR_TURNED, Tune(TowerTune.BEEP)), cues.heard)
    }

    @Test
    fun nobodyIsRemindedWhileTheyCanOnlyWatch() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true, offeredSince = 1))
        follow(link)

        show(link, shown(mine = true, offeredSince = 1).copy(moves = emptyList()))
        wait(60)
        assertEquals(1, cues.felt.size)

        show(link, shown(mine = true, offeredSince = 2))
        wait(20)
        assertEquals("once there is something to do", 2, cues.felt.size)
    }

    @Test
    fun aReminderWaitsForAPropToBeDone() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        fun beat(times: Int) = shown(mine = true, offeredSince = 1).copy(view = set(Tower(2), times).view)
        val link = WrittenLink(beat(1))
        follow(link)

        for (times in 2..5) {
            wait(15)
            show(link, beat(times))
        }
        assertEquals(1, cues.felt.size)
        wait(20)
        assertEquals(2, cues.felt.size)
    }

    @Test
    fun nobodyIsRemindedWhereEverySeatMayActAtOnceUntilOneIsWaitedOn() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true, bothMayAct = true))
        follow(link)

        wait(600)
        assertEquals(emptyList<Cue>(), cues.heard)

        show(link, shown(mine = true))
        wait(20)
        assertEquals(List(2) { Cue.YOUR_TURN }, cues.heard)
    }

    @Test
    fun aPlayerIsCalledForTheirTurnAndAtEachReminderUntilTheyMoveWhateverIsHeardOrFelt() = runTest {
        settings = CueSettings(sound = false, vibration = false, reminder = 20.seconds)
        val link = WrittenLink()
        follow(link)
        assertEquals(0, cues.calls)

        show(link, shown("7H", mine = true))
        assertEquals(1 to true, cues.calls to cues.isCalling)
        wait(20)
        assertEquals(2 to true, cues.calls to cues.isCalling)

        show(link, shown("7H 8H"))
        wait(60)
        assertEquals(2 to false, cues.calls to cues.isCalling)
    }

    @Test
    fun aCallIsLoudOnlyWhereItsPlayerWantsToHearOrFeelIt() = runTest {
        for ((sound, vibration) in listOf(true to false, false to true, false to false)) {
            settings = CueSettings(sound = sound, vibration = vibration)
            val link = WrittenLink()
            follow(link)

            show(link, shown("7H", mine = true))
            assertEquals("sound $sound, vibration $vibration", sound || vibration, cues.isCallLoud)
        }
    }

    @Test
    fun aCallIsTakenDownWithTheLineAndMadeAgainOnceItIsBackInTheSameTurn() = runTest {
        val link = WrittenLink(shown(mine = true))
        follow(link)

        val called = listOf(emptyList(), listOf(link), emptyList()).map {
            games.value = it
            runCurrent()
            cues.isCalling
        }

        assertEquals(listOf(false, true, false), called)
        assertEquals("told of once", listOf(Cue.YOUR_TURN), cues.felt)
    }

    @Test
    fun theDeviceStaysAwakeOnlyWhileAReminderIsToCome() = runTest {
        settings = CueSettings(reminder = null)
        val link = WrittenLink(shown(mine = true))
        follow(link)
        assertEquals("with the reminder off", false, cues.isAwake)

        settings = CueSettings(reminder = 20.seconds)
        show(link, shown(mine = true, offeredSince = 5))
        assertEquals("on its turn", true, cues.isAwake)

        show(link, shown("7H"))
        assertEquals("after its turn", false, cues.isAwake)
    }

    @Test
    fun soundsStandByThroughEachGame() = runTest {
        backgroundScope.launch { tableCues.standBy(games, cues) }

        val stoodBy = listOf(emptyList(), listOf(WrittenLink()), emptyList()).map {
            games.value = it
            runCurrent()
            cues.isStandingBy
        }

        assertEquals(listOf(false, true, false), stoodBy)
    }

    @Test
    fun withSoundOffNothingStandsBy() = runTest {
        settings = CueSettings(sound = false)
        games.value = listOf(WrittenLink())
        backgroundScope.launch { tableCues.standBy(games, cues) }
        runCurrent()

        assertEquals(false, cues.isStandingBy)
    }

    @Test
    fun nobodyIsRemindedWithTheReminderOff() = runTest {
        settings = CueSettings(reminder = null)
        follow(WrittenLink(shown(mine = true)))

        wait(600)

        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)
    }
}
