package com.sqftware.gamenight

import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.Tune
import com.sqftware.gamenight.platform.asSent
import com.sqftware.gamenight.platform.sounds
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.Clacked
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Big
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.Reel
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.fewestAndMost
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.transport.lan.answers
import com.sqftware.gamenight.ui.table.wins
import java.util.Locale
import kotlin.random.Random
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 2L
private const val STEPS = 60

/** What the page works out with the roll it shows. */
private val UNHEARD = setOf(Cue.DIE_ROLLED, Cue.DICE_ROLLED, Cue.PIGS_ROLLED, Cue.TRAY_SHAKEN, Cue.WHEEL_SPUN)

/** One that is dropped is heard only as it lands. */
private val LATE = WAITS.keys - Cue.PIECE_DROPPED

/**
 * What is heard of the pieces is worked out by `moves` for the app and by `heard.js` for the page, which must come to the same, and to nothing late. So is
 * what a prop keeps going, by `keptOf`, who has won, by `wins`, how a timer ticks, by `ticking`, how fast what rolls or slides on a board goes, by `rolling`, whose turn it is, by `isTurnOf`, and when they are told so, by `isCalled`.
 */
class HeardAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val questions by lazy { folder.newFile() }
    private val asking by lazy { questions.bufferedWriter() }
    private val late = mutableListOf<String>()

    @Test
    fun inEveryGame() {
        ofEveryGame { game ->
            // Each asks a page of its own, as one would take minutes over them all
            HeardAlikeTest().run {
                folder.create()
                try {
                    for (players in game.fewestAndMost) for (seed in 1..GAMES) play(game, players, seed)
                    assertAlike()
                } finally {
                    folder.delete()
                }
            }
        }
    }

    @Test
    fun ofEverySlotMachine() {
        val machine = Slots.options.first() as RuleOption.Pick
        for (choice in machine.choices) for (seed in 1..GAMES) play(Slots, players = 2, seed, movesShown.with(machine, choice))

        assertAlike()
    }

    /** Which random play hardly gets to, as big bubbles are rare. */
    @Test
    fun ofEveryHornOfASlotMachine() {
        val still = SlotScreen(List(5) { Reel("TJGSYHFRHSYC", at = 0, from = "RRRSRR") }, bet = 100, cabinet = PrintedBoard.OCEAN_MAGIC_GRAND, isStill = true)

        for (small in listOf(0, 1, 3, 5)) for (big in listOf(emptyList(), listOf(16))) {
            val spun = still.copy(bubbles = Bubbles(blown = List(small) { it + 5 }, big = Big(blown = big)), isStill = false)

            for (shown in listOf(spun, spun.copy(isHurried = true))) ask("$shown", null, Seat(0), view(still), view(shown))
        }

        assertAlike()
    }

    /** Which random play never gets to, as every seat may always tilt and so the timer that rolls the balls never runs out. */
    @Test
    fun ofAMazeAsItsBallRollsAndIsSetAtTheStartForTheNextRound() {
        fun view(maze: Maze) = TableView(listOf(PileView(PileId("board", Seat(0)), "", PileLayout.STACK, listOf(maze), kind = PieceKind.MAZE)))
        val rolling = Maze(1500, 2180, knocks = 1)
        val next = Maze(400, 300, round = 1)

        for ((was, shown) in listOf(rolling.copy(x = 1550), rolling.copy(knocks = 2), rolling.copy(hole = 3), next).map { rolling to it } + (rolling.copy(hole = 3) to next)) {
            ask("$was, then $shown", null, Seat(0), view(was), view(shown))
        }

        assertAlike()
    }

    /** Which random play never gets to, as the barrel is hardly poured out in so few steps. Whoever holds them hears none of it from the views. */
    @Test
    fun ofMonkeysAsAHookCatchesAndAsOneLandsOrIsPouredOutButNotOfThoseItsSeatHolds() {
        val pile = PileId("toy")
        fun view(toy: Monkeys) = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(toy), kind = PieceKind.MONKEYS)))
        val toy = Monkeys(listOf(Monkeys.Monkey(1000, 300)))

        for (shown in listOf(toy.copy(catches = 1), toy.copy(landings = 1), toy.copy(landings = 1, tip = 80_000), toy.copy(tip = Monkeys.TIPPED))) {
            for (offered in listOf(emptyList(), listOf(Move.Hold(pile)), listOf(Move.Hold(PileId("other"))))) ask("$toy, then $shown, offered $offered", null, Seat(0), view(toy), view(shown), offered)
        }

        assertAlike()
    }

    @Test
    fun ofATowerOfBlocksAsItsBlocksStickAndKnockButNotOfTheOneItsSeatHolds() {
        val pile = PileId("toy")
        fun view(tower: BlockTower) = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(tower), kind = PieceKind.BLOCK_TOWER)))
        val tower = BlockTower(stuck = 30, turn = 1)

        for (shown in listOf(tower, tower.copy(rubs = 50), tower.copy(stuck = 40, knocked = 250), tower.copy(stage = BlockTower.Stage.FELL, knocked = 20), BlockTower(knocked = 10, turn = 2))) {
            for (offered in listOf(emptyList(), listOf(Move.Hold(pile)))) ask("$tower, then $shown, offered $offered", null, Seat(0), view(tower), view(shown), offered)
        }

        assertAlike()
    }

    /** Which random play never gets to, as a trap is hardly built in so few steps. */
    @Test
    fun ofATrapAsItIsSetCrankedAndGoesOff() {
        val pile = PileId("trap")
        fun view(trap: Contraption, vararg beside: Piece) = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(trap) + beside, kind = PieceKind.CONTRAPTION)))
        val held = Contraption(3, lies = mapOf(LoosePiece.BOOT to Placement(0)), held = LoosePiece.BOOT, turned = 90)
        val goes = ChainReaction(emptyMap(), Clack.entries.mapIndexed { at, clack -> Clacked(clack, at * 100, 100 - at) })

        fun building(at: String, part: Int = 3) = view(held).run { copy(piles = piles + listOf("box", "place").map { PileView(PileId(it), "", PileLayout.STACK, listOfNotNull(Token(TokenSheet.MOUSETRAPPARTS.picture(part), "Part").takeIf { _ -> it == at }), kind = PieceKind.PART) }) }

        for ((was, shown) in listOf(building("box"), building("place"), building("box", part = 4), building("place", part = 4), view(held)).zipWithNext()) ask("$was, then $shown", null, Seat(0), was, shown)
        for (shown in listOf(view(held.copy(held = null)), view(Contraption(3, falls = 1)), view(Contraption(3, falls = 1, slip = goes)), view(held.copy(turned = 117)), view(held.copy(turned = 0), goes))) {
            for (offered in listOf(emptyList(), listOf(Move.Hold(pile)))) ask("$held, then $shown, offered $offered", null, Seat(0), view(held), shown, offered)
        }

        assertAlike()
    }

    /** Whoever holds the tweezers hears nothing of them from the views, but all of the tissue under them, a marble set down on it only as it knocks others. */
    @Test
    fun ofATissueAsItTearsAndMarblesKnockAndLandButNotOfTheTweezersItsSeatHolds() {
        val pile = PileId("board")
        fun view(tweezers: Tweezers, hoop: TissueHoop) = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(tweezers, hoop), kind = PieceKind.TISSUE_HOOP)))
        val hoop = TissueHoop("", "", tick = 4)
        val tweezers = Tweezers(Seat(0), 300, 200, 1800, marble = 3, grips = 1)
        val ways = listOf(
            tweezers to hoop.copy(tick = 5, knocks = listOf(TissueHoop.Hit(16, 100), TissueHoop.Hit(33, 3)), rips = listOf(66), clatter = listOf(TissueHoop.Hit(20, 92), TissueHoop.Hit(41, 100))),
            tweezers to hoop.copy(knocks = listOf(TissueHoop.Hit(16, 50))),
            tweezers.copy(drop = 0) to hoop.copy(knocks = listOf(TissueHoop.Hit(0, 17)), marbles = listOf(TissueHoop.Marble(3, 300, 200, 1600))),
            tweezers.copy(drop = 0) to hoop.copy(marbles = listOf(TissueHoop.Marble(3, 300, 200, 1600))),
            tweezers.copy(x = 1500, drop = 0) to hoop,
            tweezers.copy(marble = 4, grips = 2) to hoop.copy(tick = 5),
        )

        for ((held, shown) in ways) for (offered in listOf(emptyList(), listOf(Move.Hold(pile)))) ask("$held, $shown, offered $offered", null, Seat(0), view(tweezers, hoop), view(held, shown), offered)

        assertAlike()
    }

    /** Each of which random play may miss, for the few steps that it takes of a game. */
    @Test
    fun ofWhateverAToyCounts() {
        val ring = Ring(listOf(Ring.Marble(0, 0)), strikes = 1, knocks = 1)
        val alley = Alley(emptyList(), clacks = 1, knocks = 1, drops = 1)
        val pond = Pond(emptyList(), List(4) { Pond.Head() }, strikes = 1, eaten = 1)
        val hoops = Hoops(emptyList(), hits = Hoops.Hits(1, 1, 1, 1))

        val ways = listOf(ring.copy(strikes = 2), ring.copy(knocks = 2), ring.copy(strikes = 0, knocks = 0)).map { ring to it } +
            listOf(alley.copy(clacks = 2), alley.copy(knocks = 2), alley.copy(drops = 2), alley.copy(bumps = 2), alley.copy(clacks = 0)).map { alley to it } +
            Lane.Bed.entries.map { Lane(it, emptyList(), strikes = 1, falls = 1) }.flatMap { lane -> listOf(lane.copy(strikes = 2), lane.copy(falls = 2), lane.copy(strikes = 0)).map { lane to it } } +
            listOf(pond.copy(eaten = 2), pond.copy(strikes = 2), pond.copy(heads = List(4) { Pond.Head(isUp = it == 2) }), pond.copy(eaten = 0)).map { pond to it } +
            listOf(Hoops.Hits(3, 1, 1, 1), Hoops.Hits(1, 2, 1, 1), Hoops.Hits(1, 1, 2, 1), Hoops.Hits(1, 1, 1, 2), Hoops.Hits()).map { hoops to hoops.copy(hits = it) }

        for ((was, shown) in ways) ask("$was, then $shown", null, Seat(0), view(was), view(shown))

        assertAlike()
    }

    /** As loud as each thing was hit, but never as the balls roll. */
    @Test
    fun ofAPoolTableAsItsBallsHitThings() {
        val ball = PoolTable.Ball(3, 0, 0)
        val table = PoolTable(listOf(PoolTable.Ball(0, 900, 900), ball), tick = 4)
        val hits = PoolTable.On.entries.mapIndexed { at, on -> PoolTable.Hit(on, at * 13, 100 - at * 20) }

        for (shown in listOf(table.copy(tick = 5, hits = hits), table.copy(hits = hits), table.copy(listOf(ball.copy(x = 700, y = -300)), tick = 5))) {
            ask("$table, then $shown", null, Seat(0), view(table), view(shown))
        }

        assertAlike()
    }

    @Test
    fun ofABoardWithPocketsAsItsRingsHitThings() {
        val board = PocketBoard(listOf(PocketBoard.Ring(3, 0, 0, 0)), sides = emptyList(), teams = emptyList(), tick = 4)
        val hits = PocketBoard.On.entries.mapIndexed { at, on -> PocketBoard.Hit(on, at * 13, 100 - at * 20) }

        for (shown in listOf(board.copy(tick = 5, hits = hits), board.copy(hits = hits))) ask("$board, then $shown", null, Seat(0), view(board), view(shown))

        assertAlike()
    }

    @Test
    fun ofWhatRollsOrSlidesOnABoardAsFastAsItGoesButNotAsItIsSetDown() {
        val rolling = Ring.Marble(100, -15_000, Seat(1), isRolling = true)
        val still = Ring.Marble(0, 0, number = 1)
        val court = Ring(listOf(rolling, still))
        val desk = Desk(Seat(0), Desk.Football(100, 700, 33))
        val hoop = TissueHoop("", "", marbles = listOf(TissueHoop.Marble(0, 0, 0, 190), TissueHoop.Marble(1, 300, 0, 1700)))
        val slid = PocketBoard.Ring(0, null, 100, -900)
        val board = PocketBoard(listOf(slid, PocketBoard.Ring(1, 0, 4_000, 4_000)), sides = emptyList(), teams = emptyList(), tick = 4)

        val ways = listOf(
            court to court.copy(marbles = listOf(rolling.copy(x = 350, y = -14_200), still)),
            court to court.copy(marbles = listOf(still.copy(x = 900), rolling.copy(y = -14_990))),
            court to court.copy(marbles = listOf(still.copy(x = 900))),
            desk to desk.copy(ball = Desk.Football(180, 1_600, 33, turned = 20)),
            desk to desk.copy(ball = Desk.Football(180, 1_600, 60)),
            desk to desk.copy(ball = Desk.Football(180, 1_600, 400)),
            desk to desk.copy(ball = Desk.Football(180, 1_600, -200)),
            desk to Desk(Seat(1), Desk.Football(0, 900, 33)),
            hoop to hoop.copy(marbles = listOf(TissueHoop.Marble(0, 0, 80, 190), TissueHoop.Marble(1, 300, 0, 1700))),
            hoop to hoop.copy(marbles = listOf(TissueHoop.Marble(0, 0, 0, 190), TissueHoop.Marble(1, 300, 600, 190))),
            board to board.copy(listOf(slid.copy(y = 700), PocketBoard.Ring(1, 0, 4_000, 4_300)), tick = 5),
            board to board.copy(listOf(slid.copy(y = 700), PocketBoard.Ring(1, 0, 4_000, 4_300))),
            board to board.copy(listOf(slid, PocketBoard.Ring(1, 0, 6_000, 4_000, z = -200)), tick = 5),
        )

        for ((was, shown) in ways) ask("$was, then $shown", null, Seat(0), view(was), view(shown))

        assertAlike()
    }

    @Test
    fun ofAnotherSeatsBoardFromAcrossTheTable() {
        fun boards(x: Int = 0, knocks: Int = 0, hole: Int? = null) =
            TableView((0..1).map { seat -> PileView(PileId("board", Seat(seat)), "", PileLayout.STACK, listOf(if (seat == 1) Maze(x, 0, hole, knocks) else Maze(0, 0)), kind = PieceKind.MAZE) })

        for (seat in 0..1) {
            for (shown in listOf(boards(500, knocks = 1), boards(500, hole = 3), boards(40))) ask("$shown, at seat $seat", null, Seat(seat), boards(), shown)
        }

        assertAlike()
    }

    private fun view(piece: Piece): TableView {
        val kind = when (piece) {
            is Ring -> PieceKind.RING
            is Alley -> PieceKind.ALLEY
            is Lane -> PieceKind.LANE
            is Pond -> PieceKind.POND
            is Hoops -> PieceKind.HOOPS
            is Desk -> PieceKind.DESK
            is TissueHoop -> PieceKind.TISSUE_HOOP
            is PoolTable -> PieceKind.POOL_TABLE
            is PocketBoard -> PieceKind.POCKET_BOARD
            else -> PieceKind.PROP
        }

        return TableView(listOf(PileView(PileId("toy"), "", PileLayout.STACK, listOf(piece), kind = kind)))
    }

    private fun assertAlike() {
        asking.close()
        val answers = folder.answers(questions, mapOf("heard.mjs" to "/browser/heard.js", "swing.js" to "/browser/swing.js", "live.js" to "/browser/live.js", "heard-alike.mjs" to "/heard-alike.mjs"), "heard-alike.mjs")

        assertEquals(emptyList<String>(), late + answers.readLines().filter { it.isNotEmpty() })
    }

    private fun <S> play(game: Game<S>, players: Int, seed: Long, rules: Rules = movesShown) {
        val random = Random(seed)
        val start: Pair<Match<S>, Move?> = Match.start(game, players, rules.fitted(game.options, players), seed) to null

        val steps = generateSequence(start) { (match) ->
            match.onward?.let { it to null } ?: match.able.randomOrNull(random)?.let { seat ->
                val move = checkNotNull(match.snapshot(seat).sensibleMove(random))

                checkNotNull(match.play(seat, move, match.version)) to move
            } ?: match.takeIf { it.timer != null }?.let { it.timeUp() to null }
        }

        for ((before, after) in steps.take(STEPS).zipWithNext()) {
            val (now, made) = after

            for (seat in setOf(Seat(0), now.seats.last())) {
                val was = before.first.snapshot(seat)

                ask("${game.name}, $players players, seed $seed, version ${now.version}, $seat, $made", made, seat, was, now.snapshot(seat), was.moves)
            }
        }
    }

    private fun ask(asked: String, made: Move?, seat: Seat, was: TableView, shown: TableView, offered: List<Move> = emptyList()) =
        ask(asked, made, seat, still(was), still(shown), offered)

    private fun still(view: TableView) = Snapshot(version = 0, view, moves = emptyList(), offeredSince = 0, toAct = emptySet(), outcome = null)

    private fun ask(asked: String, made: Move?, seat: Seat, before: Snapshot, now: Snapshot, offered: List<Move>) {
        val (was, shown) = before.view to now.view
        val heard = moves(was, shown, seat).toSet()
        if (made?.goesElsewhere == true && heard.isNotEmpty() && LATE.containsAll(heard)) late += "$asked: is only heard late, as $heard"

        val props = shown.piles.flatMap { it.pieces }.filterIsInstance<Prop>()
        val timed = props.flatMap { it.beats } + later(was, shown, offered, seat)
        val going = props.flatMap { it.keeps }
        val rolled = rolling(was, shown, seat, offered)
        val all = heard + timed.map { it.first } + going.map { it.heard } + rolled.keys + listOfNotNull(shown.ticking?.first)
        val unready = all.map { if (it is Softly) it.what else it }.toSet() - (was.sounds + shown.sounds).toSet()
        if (unready.isNotEmpty()) late += "$asked: is heard with $unready, which its table does not have ready"

        val beats = timed.map { (heard, after) -> if (heard is Softly) "${heard.what} $after ${heard.percent}" else "${(heard as? Tune)?.tune ?: heard} $after" }
        val kept = going.map { (heard, from, until) -> "$heard kept $from $until" }
        val won = wins(was, shown, own = seat).map { win -> "${win.seat.index} wins ${win.sum} by ${win.bets.map { (bet, paid) -> "${bet.name}${bet.seat?.index ?: ""} $paid" }}" }
        val ticking = listOfNotNull(shown.ticking?.let { (cue, every) -> "$cue every $every" })
        val rolls = rolled.map { (cue, sound) -> "$cue at %.3f, %.3f".format(Locale.ROOT, sound.first, sound.second) }
        val turn = listOfNotNull("turn".takeIf { now.isTurnOf(seat) }, "called".takeIf { Cue.YOUR_TURN in cues(before, now, seat) }, "called at first".takeIf { Cue.YOUR_TURN in cues(null, now, seat) })
        val app = ((heard - UNHEARD).map { it.name }.sorted() + beats + kept + won + ticking + rolls + turn + "wants ${shown.sounds.map { (it as? Tune)?.tune ?: it }}").joinToString(",")
        asking.appendLine(listOf(JsonPrimitive(asked), seat.index, JsonPrimitive(app), before.asSent(), now.asSent(), Json.encodeToString(ListSerializer(Move.serializer()), offered)).joinToString(",", "[", "]"))
    }

    /** By the rules alone, whatever the screen makes of it. */
    private val Move.goesElsewhere get() = when (this) {
        is Move.Swap -> true
        is Move.Play -> from != to
        is Move.Take -> from != to
        is Move.Flip -> from != to
        else -> false
    }
}
