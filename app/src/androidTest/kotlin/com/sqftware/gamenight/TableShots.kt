package com.sqftware.gamenight

import android.app.UiAutomation
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.baccarat.Baccarat
import com.sqftware.gamenight.games.bananagrams.Bananagrams
import com.sqftware.gamenight.games.bananagrams.BananagramsState
import com.sqftware.gamenight.games.bananagrams.Grid
import com.sqftware.gamenight.games.bananagrams.Hand as Tiles
import com.sqftware.gamenight.games.blackjack.Blackjack
import com.sqftware.gamenight.games.blackjack.Spanish21
import com.sqftware.gamenight.games.candyland.CandyLand
import com.sqftware.gamenight.games.casinowar.CasinoWar
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.catchphrase.CatchPhrase
import com.sqftware.gamenight.games.checkers.Checkers
import com.sqftware.gamenight.games.chess.Chess
import com.sqftware.gamenight.games.chutesandladders.ChutesAndLadders
import com.sqftware.gamenight.games.clue.Clue
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu
import com.sqftware.gamenight.games.dominoes.Dominoes
import com.sqftware.gamenight.games.dontwakedaddy.DontWakeDaddy
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.dotsandboxes.DotsAndBoxes
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.farkle.Farkle
import com.sqftware.gamenight.games.fourinarow.FourInARow
import com.sqftware.gamenight.games.fs.Fs
import com.sqftware.gamenight.games.ginrummy.GinRummy
import com.sqftware.gamenight.games.guesswho.GuessWho
import com.sqftware.gamenight.games.hangman.Hangman
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.horseracing.HorseRacing
import com.sqftware.gamenight.games.hothoops.HoopsState
import com.sqftware.gamenight.games.hothoops.HotHoops
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.liarsdice.LiarsDice
import com.sqftware.gamenight.games.life.Life
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain
import com.sqftware.gamenight.games.millionaire.Millionaire
import com.sqftware.gamenight.games.nocca.NoccaNocca
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.perfection.Perfection
import com.sqftware.gamenight.games.phase10.Phase10
import com.sqftware.gamenight.games.pickup.Pickup
import com.sqftware.gamenight.games.pig.PassThePigs
import com.sqftware.gamenight.games.pig.Pig
import com.sqftware.gamenight.games.rebound.Rebound
import com.sqftware.gamenight.games.reversi.Reversi
import com.sqftware.gamenight.games.rummy.Rummy
import com.sqftware.gamenight.games.sequence.Sequence as SequenceGame
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.shuffleboard.DeckShuffleboard
import com.sqftware.gamenight.games.shuffleboard.Shuffleboard
import com.sqftware.gamenight.games.shuffleboard.TableShuffleboard
import com.sqftware.gamenight.games.shuffleboard.freeForAll
import com.sqftware.gamenight.games.shutthebox.ShutTheBox
import com.sqftware.gamenight.games.skipbo.SkipBo
import com.sqftware.gamenight.games.solitaire.Column
import com.sqftware.gamenight.games.solitaire.Hand
import com.sqftware.gamenight.games.solitaire.Layout
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.solitaire.SolitaireState
import com.sqftware.gamenight.games.sorry.Sorry
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker
import com.sqftware.gamenight.games.ultimate.UltimateTicTacToe
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.war.WarState
import com.sqftware.gamenight.games.whosit.Whosit
import com.sqftware.gamenight.games.woolywilly.WoolyWilly
import com.sqftware.gamenight.games.yahtzee.Yahtzee
import com.sqftware.gamenight.platform.Deal
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.platform.hosted
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Flap
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Initial
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Line
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sleeper
import com.sqftware.gamenight.table.Sleeper.Rest
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.letterGrid
import com.sqftware.gamenight.table.letterTilesOf
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.wonByGoingOut
import com.sqftware.gamenight.ui.home.HomeScreen
import com.sqftware.gamenight.ui.setup.SetupScreen
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.table.HandTable
import com.sqftware.gamenight.ui.table.Holding
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.table.WrittenLink
import com.sqftware.gamenight.ui.table.bidTag
import com.sqftware.gamenight.ui.table.keyTag
import com.sqftware.gamenight.ui.table.lineTag
import com.sqftware.gamenight.ui.table.pileTag
import com.sqftware.gamenight.ui.table.pulledFor
import com.sqftware.gamenight.ui.theme.DiceSet
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.Look
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertSame
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not a test: pictures of what a game with hands asks of the screens, for a person to look at. The tables are written out
 * by hand, so they show what the table makes of piles and moves alone, in states that play reaches rarely: a hand of
 * twenty cards, a table of five.
 *
 * It runs only when asked, as [ScreenshotWalk] does, and saves its pictures where that does.
 */
@RunWith(AndroidJUnit4::class)
class TableShots {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun onlyWhenAsked() = assumeTrue("pictures were not asked for", shotsAskedFor)

    /** The table as the seat [table] is seen from finds it, with [moves] its own to make. */
    private fun show(table: HandTable, view: TableView, moves: List<Move> = emptyList(), toAct: Set<Seat> = setOf(table.me), outcome: Outcome? = null) {
        show(table, listOf(WrittenLink(table.me, view, moves, toAct, outcome)), if (table.me == Seat(0)) host else Role.Guest(table.players.first().name, onLeave = {}))
    }

    private fun show(table: HandTable, links: List<SeatLink>, role: Role, players: List<Player> = table.players, game: Game<*> = Shithead) {
        compose.runOnUiThread {
            compose.activity.setContent {
                GameNightTheme(look) {
                    DeviceConfigurationOverride(window?.let { DeviceConfigurationOverride.ForcedSize(it) } ?: DeviceConfigurationOverride { it() }) {
                        // Each table shown is a new one, with nothing kept from the one before it
                        key(links) { TableScreen(players, links, role, game.name, game.guide(Rules.DEFAULT), HandOrders(TestStore())) }
                    }
                }
            }
        }

        // What a seat is offered can be touched, and a result shows, only once it has been on screen a moment
        compose.mainClock.advanceTimeBy(1_500)
    }

    private var window by mutableStateOf<DpSize?>(null)
    private var look by mutableStateOf(Look())

    /** Pictures of what is on screen now on a phone turned on its side, with what is picked still picked, and on a tablet. */
    private fun shootTurned(name: String) {
        val device = InstrumentationRegistry.getInstrumentation().uiAutomation
        val upright = compose.activity
        // Of the app alone: turning a busy emulator can bring up a dialog of the system's own
        val app = { compose.onRoot().captureToImage().asAndroidBitmap() }

        device.setRotation(UiAutomation.ROTATION_FREEZE_90)
        try {
            compose.shoot("$name-side", moment = 2_000, app)
            window = DpSize(1280.dp, 752.dp)
            compose.mainClock.advanceTimeBy(1_500)
            compose.shoot("$name-tablet", taken = app)
        } finally {
            window = null
            device.setRotation(UiAutomation.ROTATION_FREEZE_0)
            Thread.sleep(2_000)
        }

        assertSame("the screen is not rebuilt", upright, compose.activity)
    }

    private val host = Role.Host(onInvite = {}, onPlayAgain = {}, onPause = {}, onEnd = {}, onVote = {}, onGoOn = {})

    private fun pick(pile: PileId, vararg positions: Int) = positions.forEach { compose.touchPiece(pile, it) }

    /** A table of [players], seen from a seat in the middle of the order, so that seats come both before and after it. */
    private fun table(players: Int) = HandTable(players, me = Seat(players / 2))

    @Test
    fun aPickATakeAndTheEndAtEachSizeOfTable() {
        for (players in listOf(2, 3, 5)) {
            val table = table(players)
            val singles = listOf(table.play(1), table.play(2), table.play(1, 2), table.play(3), table.play(4))

            show(table, table.view(hand = "3C 7H 7S 9D KC"), singles)
            pick(table.hand(), 1, 2)
            compose.shoot("table-$players-pick")
            shootTurned("table-$players-pick")

            pick(table.hand(), 4)
            compose.shoot("table-$players-pick-changed")

            val took = Notice("played an ace", table.seats.first { it != table.me })
            show(table, table.view(hand = HandTable.many(9), pile = "9C 5H 6C AS", deck = 0, notice = took), listOf(table.take))
            compose.shoot("table-$players-take")

            val last = table.seats.last { it != table.me }
            val left = table.view(hand = "", up = "", down = 0, others = { if (it == last) Holding(hand = 4, up = "", down = 0) else Holding(0, "", 0) }, deck = 0, pile = "", burned = 31, notice = Notice("is left holding cards", last))
            show(table, left, toAct = emptySet(), outcome = wonByGoingOut(players, (table.seats - last).map(::setOf)))
            compose.shoot("table-$players-end")
        }
    }

    @Test
    fun theStatesThatAskMostOfTheScreen() {
        val five = table(5)

        val laid = setOf(Seat(0), Seat(3))
        val before = five.view(hand = "3C 7H 7S 9D KC 2H", up = "", others = { if (it in laid) Holding(3, "KD 3S 8H") else Holding(hand = 6) }, deck = 22, pile = "", notice = Notice("Pick 3 cards to lay face up"))
        show(five, before, five.laying(count = 3, of = 6), toAct = five.seats.toSet() - laid)
        pick(five.hand(), 0, 4)
        compose.shoot("table-5-lay")

        val long = five.view(hand = HandTable.many(22), others = { Holding(hand = if (it == Seat(4)) 14 else 3, up = "KD 3S 8H") }, deck = 0)
        show(five, long, (0 until 22).map { five.play(it) })
        pick(five.hand(), 2)
        compose.shoot("table-5-long-hand")

        show(five, five.view(hand = "3C 7H 7S", deck = 9), toAct = setOf(Seat(4)))
        compose.shoot("table-5-waiting")

        val two = table(2)
        val blind = two.view(hand = "", up = "", others = { Holding(hand = 1, up = "", down = 2) }, deck = 0, burned = 12)
        show(two, blind, (0..2).map { two.play(it, from = two.down()) })
        pick(two.down(), 1)
        compose.shoot("table-2-blind")
    }

    @Test
    fun aGameOfHandsAtEachSizeOfTable() {
        for (players in listOf(2, 3, 5)) {
            val table = table(players)

            show(table, table.view(hand = "3C 7H 9D", deck = 52 - 9 * players - 1, pile = "5H"), listOf(table.play(1), table.play(2)))
            compose.shoot("hands-$players-start")

            val late = table.view(hand = "3C 7H", up = "JC", others = { Holding(hand = it.index + 1, up = if (it.index % 2 == 0) "KD 3S" else "") }, deck = 0, burned = 11, notice = Notice("burns the pile", Seat(0)))
            show(table, late, listOf(table.play(1)))
            compose.shoot("hands-$players-late")

            show(table, table.view(hand = "", up = "4D JC", deck = 0), listOf(table.play(1, from = table.up())))
            pick(table.up(), 1)
            compose.shoot("hands-$players-face-up")

            show(table, table.view(hand = HandTable.many(22), deck = 0), (0 until 22).map { table.play(it) })
            compose.shoot("hands-$players-long")

            val gone = table.seats.last { it != table.me }
            show(table, listOf(WrittenLink(table.me, table.view(hand = "3C 7H 7S"), toAct = setOf(gone))), host, table.players.map { it.copy(away = it.seat == gone) })
            compose.shoot("hands-$players-away")
        }
    }

    @Test
    fun battlesAndWars() {
        fun laid(state: WarState) = state.contenders.seats.maxOf { state.table[War.played(it)].size }
        val oneWar = 1 + War.stakeOption.default + 1
        val twoWars = oneWar * 2 - 1

        val seen = mapOf<String, (WarState) -> Boolean>(
            "battle" to { state -> state.toFlip.size == 1 && state.fighting.size == state.contenders.players },
            "won" to { state -> state.winner != null },
            "stake" to { state -> state.winner == null && state.table.covered(War.played(Seat(0))).size == 2 },
            "war" to { state -> laid(state) == oneWar && state.toFlip.size == 1 },
            "war-over" to { state -> laid(state) == oneWar && state.ended != null },
            "two-wars" to { state -> laid(state) == twoWars && state.toFlip.size == 1 },
            "two-wars-over" to { state -> laid(state) == twoWars && state.ended != null },
        )

        for (players in listOf(2, 4)) {
            val table = HandTable(players)

            for ((name, wanted) in seen) {
                val state = warAt(players, wanted)
                fun link(seat: Seat) = WrittenLink(seat, War.view(state, seat), War.legalMoves(state, seat), toAct = table.seats.filterTo(mutableSetOf()) { War.legalMoves(state, it).isNotEmpty() })

                show(table, listOf(link(table.me)), host)
                compose.shoot("war-$players-$name")

                show(table, table.seats.map(::link), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))
                compose.shoot("war-$players-$name-one-phone")
            }
        }
    }

    /** A game of War some rounds in, where it is as [wanted]. */
    private fun warAt(players: Int, wanted: (WarState) -> Boolean): WarState = (1L..1_000L).firstNotNullOf { seed ->
        generateSequence(War.start(players, Rules.DEFAULT, seed)) { state ->
            seats(players).firstNotNullOfOrNull { seat -> War.legalMoves(state, seat).firstOrNull()?.let { War.play(state, seat, it) } }
        }.take(60).drop(8).firstOrNull(wanted)
    }

    private fun pile(name: String, seat: Seat? = null, cards: List<Card?> = emptyList(), layout: PileLayout = PileLayout.STACK, place: PilePlace = PilePlace.AtSeat, label: String = name) =
        PileView(PileId(name.lowercase(), seat), label, layout, cards, place)

    /** A hand at every seat, of which only [table]'s own is seen. */
    private fun hands(table: HandTable, mine: String, others: Int = cards(mine).size) =
        table.seats.map { pile("Hand", it, if (it == table.me) cards(mine) else List(others) { null }, PileLayout.SPREAD) }

    private fun touch(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).performTouchInput { click(topCenter + Offset(0f, 20f)) }

    @Test
    fun wordsAndFacts() {
        val four = HandTable(4)
        val scores = listOf(Fact("Score", "245", setOf(Seat(0), Seat(2))), Fact("Score", "-30", setOf(Seat(1), Seat(3))), Fact("Hand", "4"))
        val won = four.seats.map { pile("Won", it) }
        val bids = listOf(Seat(1) to "4", Seat(2) to "nil").map { (seat, bid) -> Fact("Bid", bid, setOf(seat)) }

        show(four, TableView(hands(four, HandTable.many(13)) + won, Notice("What do you bid?"), scores + bids), (0..13).map { Move.Say("$it") })
        compose.shoot("words-bids")
        shootTurned("words-bids")
        compose.onNodeWithContentDescription("Sort by suit").performClick()
        compose.shoot("words-bids-by-suit")

        val five = HandTable(5)
        val trick = five.seats.map { pile("Trick", it, if (it.index > 2) cards("KH") else emptyList(), place = PilePlace.InMiddle, label = "") }
        val taken = five.seats.map { seat -> pile("Won", seat, List(seat.index * 5) { null }) }
        val facts = five.seats.flatMap { listOf(Fact("Score", "${it.index * 12}", setOf(it)), Fact("Bid", "3", setOf(it)), Fact("Won", "${it.index}", setOf(it))) } + Fact("Trump", "spades")
        show(five, TableView(hands(five, "3C 7H 7S 9D KC 2H 10H") + trick + taken, Notice("leads hearts", Seat(3)), facts), listOf(1, 5, 6).map { five.play(it, to = PileId("trick", five.me)) })
        pick(five.hand(), 1)
        compose.shoot("trick-5-pick")
        shootTurned("trick-5-pick")

        val rows = five.seats.map { pile("Hand", it, cards("KH 7C"), PileLayout.ROW) } + pile("Deck", cards = List(30) { null }) + pile("Dealer", cards = cards("9H"), layout = PileLayout.ROW)
        val chips = five.seats.flatMap { listOf(Fact("Chips", "90", setOf(it)), Fact("Bet", "10", setOf(it)), Fact("Total", "17", setOf(it))) } + Fact("Dealer", "9")
        val choices = listOf("Hit", "Stand", "Double").map { Move.Say(it) }
        show(five, TableView(rows, facts = chips), choices)
        compose.shoot("words-few")
        show(five, five.seats.map { seat -> WrittenLink(seat, TableView(rows, facts = chips), choices.takeIf { seat == Seat(1) }.orEmpty(), setOf(Seat(1))) }, Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))
        compose.shoot("words-few-one-phone")
        shootTurned("words-few-one-phone")
    }

    @Test
    fun eightPilesAroundTheDeck() {
        val two = HandTable(2)
        val deck = pile("Deck", cards = List(12) { null })
        val runs = listOf("5C", "KC QD JC", "9S 8D", "", "10H 9C 8H", "KS", "", "KD QS JH 10C 9D").zip(Direction.entries) { run, direction ->
            pile("$direction", cards = cards(run), layout = PileLayout.ROW, place = PilePlace.Around(deck.id, direction), label = "")
        }
        val view = TableView(hands(two, "3C 7H 7S 8C QH") + deck + runs)
        val run = runs.map { it.id }
        val moves = listOf(3, 6).flatMap { to -> listOf(0, 1, 2, 3, 4).map { two.play(it, to = run[to]) } } + two.play(3, to = run[7]) + listOf(3, 6, 4).map { Move.Take(run[2], run[it]) } + Move.Say("Done")

        show(two, view, moves)
        compose.shoot("around")
        pick(two.hand(), 3)
        compose.shoot("around-pick")
        shootTurned("around-pick")
        touch(run[2])
        compose.shoot("around-lifted")
    }

    @Test
    fun cardsOnTheirWay() {
        val three = HandTable(3)
        val link = WrittenLink(three.me, three.view(hand = "3C 7H KS"))
        show(three, listOf(link), host)

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { link.snapshots.value = link.snapshots.value.copy(version = 1, view = three.view(hand = "3C KS 10D", pile = "9C 5H 6C 7H", deck = 19)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.shoot("flight-play-and-draw")

        compose.mainClock.advanceTimeBy(500)
        compose.runOnUiThread { link.snapshots.value = link.snapshots.value.copy(version = 2, view = three.view(hand = "3C KS 10D 9C 5H 6C 7H", pile = "", deck = 19)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.shoot("flight-take")
    }

    @Test
    fun columnsOfTwoPiles() {
        val five = HandTable(5)
        fun column(seat: Seat, at: Int, up: Boolean) = PileId("top$at", seat).let { top ->
            listOf(pile("Top$at", seat, if (up) cards("8H") else listOf(null), label = ""), pile("Bottom$at", seat, if (at == 1) cards("QC") else listOf(null), place = PilePlace.Over(top), label = ""))
        }
        val columns = five.seats.flatMap { seat -> (1..3).flatMap { column(seat, it, up = it == 2) } + pile("Drawn", seat, if (seat == five.me) cards("2H") else emptyList(), label = "") }
        val view = TableView(columns + pile("Deck", cards = List(20) { null }) + pile("Discard", cards = cards("5H 9C")), facts = five.seats.map { Fact("Score", "12", setOf(it)) })
        val mine = columns.map { it.id }.filter { it.seat == five.me && it.name != "drawn" }

        show(five, view, mine.filter { it.name != "top2" && it.name != "bottom1" }.map { Move.Flip(it, it) })
        compose.shoot("columns-turn")
        show(five, view, (mine + PileId("discard")).map { five.play(0, from = PileId("drawn", five.me), to = it) })
        pick(PileId("drawn", five.me), 0)
        compose.shoot("columns-pick")
    }

    @Test
    fun aCardAskedOfAnyoneElse() {
        val four = HandTable(4)
        val books = four.seats.map { pile("Books", it, if (it.index == 1) cards("KH KD KC KS") else emptyList()) }

        show(four, TableView(hands(four, "3C 7H 7S 9D KC", others = 6) + books + pile("Deck", cards = List(20) { null })), four.seats.drop(1).flatMap { seat -> (0..4).map { four.play(it, to = four.hand(seat)) } })
        pick(four.hand(), 1)
        compose.shoot("ask-pick")
    }

    private fun showHome(paused: List<KeptGame> = emptyList()) = compose.runOnUiThread {
        compose.activity.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(window?.let { DeviceConfigurationOverride.ForcedSize(it) then DeviceConfigurationOverride.FontScale(1.3f) } ?: DeviceConfigurationOverride { it() }) {
                    HomeScreen(Catalog, favorites = setOf("Hearts", "War"), GameCategory.CARDS, GameFilter(sharing = false), asksName = false, offersUpdate = false, onRename = {}, onCategory = {}, onFilter = {}, onPick = {}, onFavorite = { _, _ -> }, leftOut = emptySet(), onLeaveOut = { _, _ -> }, rejoinable = null, isLive = false, paused, onResume = {}, onDelete = {}, onJoin = {}, onHost = {}, considered = null, onAccept = {}, onConsidered = {}, opened = null, onPutOff = {}, onCloseOffer = {}, onStats = {}, onLook = {}, onSound = {}, onUpdate = {}, onPutOffUpdate = {}, onTell = {})
                }
            }
        }
    }

    @Test
    fun theListOfGames() {
        showHome()

        compose.shoot("home-games")
        shootTurned("home-games")
    }

    @Test
    fun theGamesThatArePaused() {
        val saved = SavedGames(TestJournals(), Catalog)
        val names = listOf("Ann", "Bartholomew", "Cy", "Dee").withIndex().associate { (seat, name) -> Seat(seat) to name }
        for ((game, players) in listOf("Solitaire" to 1, "Who Wants to Be a Millionaire" to 4, "Monopoly" to 4, "War" to 2, "Chutes and Ladders" to 3, "Chess" to 2, "Monopoly" to 2)) {
            val found = Catalog.first { it.name == game }

            saved.keep(Deal(found, players, Rules.DEFAULT.fitted(found.options, players), seed = 1), if (players == 3) emptyMap() else names.filterKeys { it.index < players })
        }

        window = DpSize(360.dp, 640.dp)
        showHome(saved.unfinished())
        compose.shoot("paused-home-small-large-text")
        window = null

        for (shown in listOf(1, 7)) {
            showHome(saved.unfinished().take(shown))
            compose.shoot("paused-home-$shown")
        }
        compose.onNodeWithText("All 7").performClick()
        compose.shoot("paused-all")
    }

    @Test
    fun everyGameUnderWayAtAFullTable() {
        for (game in Catalog) {
            val table = HandTable(game.players.last)
            val now = game.playedAt(table).drop(14).first { it.moves.isNotEmpty() }

            show(table, listOf(WrittenLink(table.me, now.view, now.moves, now.toAct)), host, game = game)
            compose.shoot("game-${game.name.lowercase().replace(' ', '-')}")
        }
    }

    @Test
    fun aTurnOfSkipBo() {
        val two = HandTable(2)
        SkipBo.shoot(two, "skip-bo") { now ->
            now.view.piles.count { it.id.name.startsWith("discard") && it.pieces.isNotEmpty() } > 5 && now.moves.count { it is Move.Play && it.to in SkipBo.builds } > 1
        }

        pick(SkipBo.hand(two.me), 0)
        compose.shoot("skip-bo-pick")
    }

    @Test
    fun aTurnOfSequence() {
        for (players in listOf(2, 6, 12)) {
            val table = HandTable(players)
            val now = SequenceGame.shoot(table, "sequence-$players") { now -> now.view.piles.any { it.glow[0] == Glow.WON } && now.moves.any { it is Move.Play && it.to.name != "discard" } }
            val move = now.moves.filterIsInstance<Move.Play>().first { it.to.name != "discard" }

            pick(move.from, move.positions.single())
            compose.shoot("sequence-$players-pick")
        }
    }

    @Test
    fun aTurnOfCatchPhrase() {
        for (players in listOf(4, 9, 16)) {
            for ((name, board, isTicking) in listOf(Triple("press", PrintedBoard.DISC, false), Triple("word", PrintedBoard.DISC, true), Triple("ticking", PrintedBoard.HORSESHOE, true))) {
                CatchPhrase.shoot(HandTable(players), "catchphrase-$players-$name") { now -> now.view.board == board && (now.view.ticks != null) == isTicking }
            }
        }

        // No timer runs out on those who play at random
        val (table, me) = HandTable(4).let { it to it.me }
        val ready = (1L..500).firstNotNullOf { seed -> CatchPhrase.onward(CatchPhrase.start(4, Rules.DEFAULT, seed))?.takeIf { it.holder == me } }
        val buzzed = generateSequence(CatchPhrase.play(ready, me, CatchPhrase.legalMoves(ready, me).single())) { CatchPhrase.timeUp(it) }.elementAt(3)

        show(table, listOf(WrittenLink(me, CatchPhrase.view(buzzed, me), CatchPhrase.legalMoves(buzzed, me))), host, game = CatchPhrase)
        compose.shoot("catchphrase-steal")
    }

    @Test
    fun aRaceThroughCandyLand() {
        for (table in (2..4).map(::HandTable)) {
            val name = "candy-${table.players.size}"

            CandyLand.shoot(table, "$name-drawn") { it.view.notice?.text.orEmpty().startsWith("draws double") }
            CandyLand.shoot(table, "$name-stuck") { "is stuck" in it.view.notice?.text.orEmpty() }
            shootTurned("$name-stuck")
        }

        window = DpSize(360.dp, 640.dp)
        CandyLand.shoot(HandTable(4), "candy-4-small") { "goes straight" in it.view.notice?.text.orEmpty() }
        window = null
    }

    @Test
    fun aRaceOfChutesAndLadders() {
        for (table in (2..4).map(::HandTable)) {
            val name = "chutes-${table.players.size}"
            val climbing = ChutesAndLadders.playedAt(table).first { "climbs" in it.view.notice?.text.orEmpty() }

            ChutesAndLadders.shoot(table, "$name-together") { now -> now.view.piles.groupBy { it.label }.any { (label, pawns) -> label.startsWith("square") && pawns.size == minOf(table.players.size, 3) } }
            show(table, listOf(WrittenLink(table.me, climbing.view, climbing.moves, climbing.toAct)), host, game = ChutesAndLadders)
            compose.shoot("$name-climb")
            shootTurned("$name-climb")
        }

        window = DpSize(360.dp, 640.dp)
        ChutesAndLadders.shoot(HandTable(4), "chutes-4-small") { "slides" in it.view.notice?.text.orEmpty() }
        window = null
    }

    @Test
    fun aTurnOfDontWakeDaddy() {
        fun Snapshot.rest() = view.piles.firstNotNullOf { it.pieces.singleOrNull() as? Sleeper }.rest

        for (table in (2..4).map(::HandTable)) {
            val name = "daddy-${table.players.size}"
            val awake = DontWakeDaddy.playedAt(table).first { it.rest() == Rest.AWAKE }

            DontWakeDaddy.shoot(table, "$name-spin") { (it.moves.single() as Move.Say).word == "Spin" && it.view.notice != null }
            DontWakeDaddy.shoot(table, "$name-press") { it.rest() == Rest.STIRRED && (it.moves.single() as Move.Say).word == "Press" }
            show(table, listOf(WrittenLink(table.me, awake.view, awake.moves, awake.toAct)), host, game = DontWakeDaddy)
            compose.shoot("$name-awake")
            shootTurned("$name-awake")
        }

        // With eight cards and with nine, as once a player has woken him, where there is the least room
        window = DpSize(360.dp, 640.dp)
        for (cards in 8..9) {
            DontWakeDaddy.shoot(HandTable(2), "daddy-2-small-$cards") { now -> now.view.piles.single { it.id == PileId("faceUp", Seat(0)) }.pieces.size == cards }
        }
        window = null

        val four = HandTable(4)
        val press = Move.Say("Press", at = listOf(PileId("bed")))
        val onePhone = generateSequence(Match.start(DontWakeDaddy, 4, Rules.DEFAULT, seed = 1)) { match ->
            match.onward ?: match.able.single().let { match.play(it, match.snapshot(it).moves.single(), match.version) }
        }.first { press in it.snapshot(Seat(2)).moves }
        show(four, four.seats.map { seat -> onePhone.snapshot(seat).run { WrittenLink(seat, view, moves, toAct) } }, host, game = DontWakeDaddy)
        compose.shoot("daddy-4-one-phone")
    }

    @Test
    fun aTurnOfSorry() {
        fun Snapshot.drew(card: String) = view.notice?.text == "draws $card"
        fun Snapshot.pawns() = moves.filterIsInstance<Move.Play>().distinctBy { it.from }

        for (table in (2..4).map(::HandTable)) {
            val name = "sorry-${table.players.size}"
            val split = Sorry.shoot(table, "$name-split") { it.drew("a 7") && it.pawns().size > 1 }

            pick(split.pawns().first().from, 0)
            compose.shoot("$name-split-picked")
            shootTurned("$name-split")
        }

        window = DpSize(360.dp, 640.dp)
        val sorry = Sorry.shoot(HandTable(4), "sorry-4-small") { now -> now.drew("a Sorry! card") && now.moves.size > 2 }
        pick(sorry.pawns().single().from, 0)
        compose.shoot("sorry-4-small-picked")
        Sorry.shoot(HandTable(3), "sorry-3-small-pass") { Move.Say("Pass") in it.moves }
        window = null

        Sorry.shootWon("sorry")
    }

    @Test
    fun aRoundOfRebound() {
        fun Snapshot.alley() = view.piles.firstNotNullOf { it.pieces.singleOrNull() as? Alley }

        for (table in listOf(HandTable(2), HandTable(4))) {
            val name = "rebound-${table.players.size}"
            val board = Rebound.shoot(table, "$name-aim") { it.alley().pucks.size >= 4 }.view.piles.single().id

            compose.onNodeWithTag(pileTag(board)).performTouchInput {
                down(Offset(width * 0.71f, height * 0.88f))
                moveBy(Offset(0f, -height * 0.06f))
            }
            compose.shoot("$name-held")
            compose.onNodeWithTag(pileTag(board)).performTouchInput { cancel() }
            shootTurned("$name-aim")

            val scored = Rebound.playedAt(table).first { it.view.notice?.text.orEmpty().startsWith("This round") }
            show(table, listOf(WrittenLink(table.me, scored.view, scored.moves, scored.toAct)), host, game = Rebound)
            compose.shoot("$name-scored")
        }

        window = DpSize(360.dp, 640.dp)
        Rebound.shoot(HandTable(4), "rebound-4-small") { it.alley().pucks.size >= 5 }
        window = null

        Rebound.shootWon("rebound")
    }

    @Test
    fun aRoundOfTableShuffleboard() = aRoundOf(TableShuffleboard, "tableshuffleboard")

    @Test
    fun aRoundOfDeckShuffleboard() = aRoundOf(DeckShuffleboard, "deckshuffleboard")

    private fun aRoundOf(game: Shuffleboard, name: String) {
        // Past where a disk is let go, since a court's disks wait on it
        fun Snapshot.lying() = view.piles.firstNotNullOf { it.pieces.singleOrNull() as? Lane }.let { lane -> lane.disks.count { it.z == 0 && it.y > lane.bed.limit * Lane.FINE } }

        for ((kind, players, rules) in listOf(Triple("2", 2, Rules.DEFAULT), Triple("4", 4, Rules.DEFAULT), Triple("4-alone", 4, Rules.DEFAULT.with(freeForAll, true)))) {
            val table = HandTable(players)
            val shot = "$name-$kind"
            val board = game.shoot(table, "$shot-aim", rules) { it.lying() >= 4 }.view.piles.single().id

            compose.onNodeWithTag(pileTag(board)).performTouchInput {
                down(Offset(width * 0.5f, height * 0.85f))
                moveBy(Offset(0f, -height * 0.08f))
            }
            compose.shoot("$shot-held")
            compose.onNodeWithTag(pileTag(board)).performTouchInput { cancel() }

            // A round is scored between turns, when nobody has a move
            val scored = game.playedAt(table, rules = rules).first { "scores" in it.view.notice?.text.orEmpty() }
            show(table, listOf(WrittenLink(table.me, scored.view)), host, game = game)
            compose.shoot("$shot-scored")
        }

        window = DpSize(360.dp, 640.dp)
        game.shoot(HandTable(2), "$name-2-small") { it.lying() >= 4 }
        game.shoot(HandTable(4), "$name-4-alone-small", Rules.DEFAULT.with(freeForAll, true)) { it.lying() >= 4 }
        window = null

        game.shootWon(name)
    }

    @Test
    fun aGameOfHotHoops() {
        val go = generateSequence(HotHoops.start(2, Rules.DEFAULT, seed = 1), HotHoops::onward).last()

        fun HoopsState.balls(seat: Seat) = (HotHoops.view(this, seat).piles.single().pieces.single() as Hoops).balls

        fun shoot(name: String, state: HoopsState, table: HandTable = HandTable(2)) {
            show(table, listOf(WrittenLink(table.me, HotHoops.view(state, table.me), HotHoops.legalMoves(state, table.me))), host, game = HotHoops)
            compose.shoot(name)
        }

        /** The first moment, of shots pulled ever harder, that a ball the first seat shot is where [shown] says. */
        fun shot(shown: (Hoops.Ball) -> Boolean) = (550..1000 step 5).firstNotNullOf { far ->
            val pull = (HotHoops.legalMoves(go, Seat(0)).single() as Move.Pull).copy(far = far)
            generateSequence(HotHoops.play(go, Seat(0), pull)) { it.takeIf { HotHoops.timer(it) != null }?.let(HotHoops::timeUp) }.take(150).firstOrNull { it.balls(Seat(0)).any(shown) }
        }

        shoot("hothoops-go", go)
        val board = HotHoops.view(go, Seat(0)).piles.single().id
        compose.onNodeWithTag(pileTag(board)).performTouchInput {
            val (from, to) = pulledFor(Move.Pull(board, turn = -100, far = 700), width.toFloat())
            down(from)
            moveTo(to)
        }
        compose.shoot("hothoops-held")
        compose.onNodeWithTag(pileTag(board)).performTouchInput { cancel() }

        val aloft = shot { it.state == Hoops.BallState.FREE && it.y in -240..-150 && it.z > 180 }
        shoot("hothoops-flying", aloft)
        shoot("hothoops-in-the-cage", shot { it.state == Hoops.BallState.FREE && it.y in -Hoops.CAGE_FROM..-40 && it.z in 150..260 })
        shoot("hothoops-through-the-rim", shot { it.state == Hoops.BallState.FREE && hypot(it.x.toFloat(), it.y + Hoops.RIM_Y.toFloat()) < 24 && it.z in Hoops.RIM_Z..Hoops.RIM_Z + 30 })
        shoot("hothoops-far-end", aloft, HandTable(2, me = Seat(1)))
        shoot("hothoops-alone", generateSequence(HotHoops.start(1, Rules.DEFAULT, seed = 1), HotHoops::onward).last(), HandTable(1))

        window = DpSize(360.dp, 640.dp)
        shoot("hothoops-small", aloft)
        window = null
    }

    @Test
    fun aRaceOfPerfection() {
        fun shoot(players: Int, name: String, fitted: Int, left: Duration? = null) {
            val table = HandTable(players)
            val now = Perfection.playedAt(table).first { now -> now.view.facts.any { table.me in it.seats && it.value == "$fitted" } }
            val link = WrittenLink(table.me, now.view.copy(hidesMoves = true), now.moves, now.toAct)

            link.snapshots.value = link.snapshots.value.copy(timer = left?.let { Timer(60.seconds, TimeSource.Monotonic.markNow() + it) })
            show(table, listOf(link), host, game = Perfection)
            compose.shoot("perfection-$name")
        }

        shoot(players = 2, "racing", fitted = 9, left = 35.seconds)
        pick(PileId("s4"), 0)
        compose.shoot("perfection-picked")
        shoot(players = 6, "6", fitted = 9, left = 35.seconds)
        shootTurned("perfection-6")
        Perfection.shootWon("perfection")

        window = DpSize(360.dp, 640.dp)
        shoot(players = 6, "6-small-ready", fitted = 0)
        window = null
    }

    @Test
    fun aTableOfMelds() {
        val laid = listOf("AH 2H 3H 4H 5H 6H 7H 8H", "KC KD KH KS", "9S *S JS", "5C 6C *H", "3D 4D 5D 6D", "10C 10D 10S", "2C 2S 2D", "7D 8D 9D 10D JD QD", "JC JH JS", "8C 8S 8D")
        val melds = laid.mapIndexed { at, meld -> pile("Meld$at", cards = cards(meld), layout = PileLayout.ROW) }
        val stacks = listOf(pile("Deck", cards = List(9) { null }), pile("Discard", cards = cards("4S QC")))
        val (deck, discard) = stacks.map { it.id }

        for (players in listOf(5, 2)) {
            val table = HandTable(players)
            val scores = table.seats.map { Fact("Score", "${it.index * 23}", setOf(it)) }
            val view = TableView(hands(table, "AC 3S 4C 7C 9H 10H JD QH QS KD") + stacks + melds.take(players * 2), Notice("adds the 8♥ to a meld", Seat(1)), scores)

            show(table, view, listOf(deck, discard).map { Move.Flip(it, table.hand()) })
            compose.shoot("melds-$players-draw")

            show(table, view, (0..9).map { table.play(it, to = discard) } + listOf(0, 2).map { table.play(4, to = melds[it].id) })
            pick(table.hand(), 4)
            compose.shoot("melds-$players-pick")
            shootTurned("melds-$players-pick")
        }

        val two = HandTable(2)
        val now = (1L..100L).firstNotNullOf { seed ->
            Rummy.playedAt(two, seed).firstOrNull { now -> now.moves.any { it is Move.Play } && now.view.piles.count { it.layout == PileLayout.ROW } > 5 }
        }
        show(two, listOf(WrittenLink(two.me, now.view, now.moves, now.toAct)), host, game = Rummy)
        compose.shoot("melds-2-played")
    }

    /** A whole game, as the seat [table] is seen from finds it after each move. */
    private fun <S> Game<S>.playedAt(table: HandTable, seed: Long = 1, rules: Rules = Rules.DEFAULT): Sequence<Snapshot> = matchesAt(table, seed, rules).map { it.snapshot(table.me) }

    private fun <S> Game<S>.matchesAt(table: HandTable, seed: Long = 1, rules: Rules = Rules.DEFAULT): Sequence<Match<S>> {
        val random = Random(seed)

        // Moves are shown, for whoever plays at random to have some sense
        return generateSequence(Match.start(this, table.players.size, rules.with(showMoves, true), seed)) { match ->
            match.onward ?: match.able.randomOrNull(random)?.let { match.play(it, checkNotNull(match.snapshot(it).sensibleMove(random)), match.version) }
        }
    }

    @Test
    fun theNumbersOfGamesThatAreOver() {
        fun <S> Game<S>.shootStats(players: Int) {
            val table = HandTable(players)
            val over = matchesAt(table).last()
            val random = Random(1)
            val now = over.snapshot(table.me)

            show(table, listOf(WrittenLink(table.me, now.view, outcome = now.outcome, results = over.results(List(over.version) { random.nextInt(1, 20).seconds }))), host, game = this)
            // A game may have a last thing to show before its result
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Stats").fetchSemanticsNodes().isNotEmpty() }
            compose.shoot("stats-${name.lowercase()}-over")
            compose.onNodeWithText("Stats").performClick()
            compose.shoot("stats-${name.lowercase()}")
        }

        Hearts.shootStats(4)
        Shithead.shootStats(3)
        War.shootStats(2)
        Clue.shootStats(5)
        Phase10.shootStats(6)
        Millionaire.shootStats(8)
    }

    /** The first time in any of many games that this seat has a move and it is as [shown]. */
    private fun <S> Game<S>.shoot(table: HandTable, name: String, rules: Rules = Rules.DEFAULT, shown: (Snapshot) -> Boolean): Snapshot {
        val now = (1L..500).firstNotNullOf { seed -> playedAt(table, seed, rules).firstOrNull { it.moves.isNotEmpty() && shown(it) } }

        show(table, listOf(WrittenLink(table.me, now.view, now.moves, now.toAct)), host, game = this)
        compose.shoot(name)

        return now
    }

    @Test
    fun aThrownPack() {
        fun Snapshot.lying() = view.piles.count { it.place is PilePlace.Cell && it.pieces.isNotEmpty() }

        for (players in listOf(Pickup.players.first, Pickup.players.last)) {
            Pickup.shoot(HandTable(players), "pickup-$players-held") { it.lying() == 1 }
            Pickup.shoot(HandTable(players), "pickup-$players-thrown") { it.lying() == 52 }
            shootTurned("pickup-$players-thrown")
            Pickup.shoot(HandTable(players), "pickup-$players-late") { it.lying() == 20 }
        }
    }

    @Test
    fun aBoardOfSquares() {
        val mid = mapOf<Game<*>, (Snapshot) -> Boolean>(
            Checkers to { now -> now.view.piles.filter { it.id.name == "taken" }.all { it.pieces.size > 2 } },
            FourInARow to { now -> now.view.pieces > 15 },
            Reversi to { now -> now.view.pieces > 20 && now.moves.any { it is Move.Flip } },
            UltimateTicTacToe to { now -> now.view.pieces > 30 },
            Chess to { now -> now.view.piles.filter { it.id.name == "taken" }.all { it.pieces.size > 2 } },
            NoccaNocca to { now -> now.view.piles.any { it.pieces.size == 3 } && now.view.piles.count { it.pieces.size == 2 } > 1 },
        )

        for ((game, shown) in mid) {
            val name = game.name.filter { it.isLetter() }.lowercase()

            game.shoot(HandTable(2), name, shown = shown)
            shootTurned(name)
            game.shootWon(name)
        }
    }

    @Test
    fun houseRulesOfNoccaNocca() {
        val table = HandTable(2)
        val rules = with(NoccaNocca) { Rules.DEFAULT.with(tallOption, 1).with(higherOption, 2).with(lowerOption, 1).with(wallsOption, 4) }
        fun Snapshot.towers() = view.piles.filter { it.place is PilePlace.Cell }.map { pile -> pile.pieces.map { it as Block } }

        NoccaNocca.shoot(table, "nocca-place", rules.with(NoccaNocca.setupOption, NoccaNocca.OWN)) { now -> now.towers().flatten().count { it.color != PieceColor.GRAY } == 4 && now.view.ask.isNotEmpty() }
        shootTurned("nocca-place")
        NoccaNocca.shoot(table, "nocca-random", rules.with(NoccaNocca.setupOption, NoccaNocca.RANDOM)) { true }
        NoccaNocca.shoot(table, "nocca-high", rules) { now ->
            now.towers().count { tower -> tower.dropLast(1).any { it.number != null } } > 1 && now.towers().any { it.size > 2 && it.first().color == PieceColor.GRAY && it.last().color != PieceColor.GRAY }
        }
        shootTurned("nocca-high")
    }

    @Test
    fun aTurnOfGuessWho() {
        val two = HandTable(2)
        fun Snapshot.down(kind: PieceKind) = view.piles.filter { it.kind == kind }.flatMap { it.pieces }.count { (it as? Portrait)?.isUp == false }

        for (down in listOf(0, 6)) {
            GuessWho.shoot(two, "guesswho-$down") { now -> Move.Say("End turn") in now.moves && now.down(PieceKind.PORTRAIT) == down && now.down(PieceKind.TRAY) >= down / 2 }
        }
        shootTurned("guesswho-6")

        val guess = GuessWho.shoot(two, "guesswho-guess") { now -> now.moves.any { it is Move.Play } }.moves.filterIsInstance<Move.Play>().last()
        pick(guess.from, *guess.positions.toIntArray())
        compose.shoot("guesswho-picked")
        GuessWho.shootWon("guesswho")
    }

    @Test
    fun aDrawingOfDoodleBluff() {
        fun line(vararg points: Pair<Float, Float>) = points.map { (across, down) -> Drawing.point(across, down) } + Drawing.LIFT
        val ladder = line(0.4f to 0.98f, 0.4f to 0.1f) + line(0.6f to 0.98f, 0.6f to 0.1f) + (2..9).flatMap { line(0.4f to it / 10f, 0.6f to it / 10f) }
        val climber = line(0.5f to 0.02f, 0.56f to 0.08f, 0.5f to 0.14f, 0.44f to 0.08f, 0.5f to 0.02f) + line(0.5f to 0.14f, 0.5f to 0.34f, 0.42f to 0.48f) + line(0.5f to 0.34f, 0.58f to 0.46f) + line(0.4f to 0.26f, 0.5f to 0.18f, 0.6f to 0.26f)
        val bluffs = listOf("THE WINDOW WASHER FORGOT HIS BUCKET", "TALL CHAIR", "MY ROOMMATE AFTER I TOLD HIM THERE WAS ONE SPIDER ON THE FLOOR", "HIGH SCHOOL", "CHIMNEY INSPECTOR", "UP", "GIRAFFE DENTIST ON HIS FIRST DAY")

        fun SeatLink.now() = runBlocking { snapshots.first() }
        fun SeatLink.make(move: Move) = play(move, now().version)
        fun SeatLink.titles() = now().view.piles.single { it.id == DoodleBluff.titles }.pieces.map { (it as Phrase).words }

        for (players in listOf(5, 8)) {
            val seed = generateSequence(1L) { it + 1 }.first { "climbing" in DoodleBluff.start(players, Rules.DEFAULT, it).prompts.first().run { others + title } }
            val links = Match.start(DoodleBluff, players, Rules.DEFAULT, seed).hosted()
            val (artist, bea) = links
            fun shoot(link: SeatLink, stage: String) {
                show(HandTable(players, checkNotNull(link.seat)), listOf(link), host, game = DoodleBluff)
                compose.shoot("doodlebluff-$players-$stage")
            }

            if (players == 8) window = DpSize(360.dp, 640.dp)
            shoot(artist, "title")
            links.forEach { it.make(DoodleBluff.start) }
            artist.draw(sketch = 0, ladder + Drawing.pen(DoodleBluff.pens.indexOf(Dye.RED)) + climber)
            shoot(artist, "draw")
            artist.make(imDone)
            shoot(artist, "done")
            (links - artist).forEach { it.make(imDone) }
            compose.waitUntil(60_000) { bea.now().view.hasKeyboard }

            shoot(bea, "write")
            bluffs[2].forEach { compose.onNodeWithTag(keyTag(it)).performClick() }
            compose.shoot("doodlebluff-$players-typed")
            links.drop(1).zip(bluffs) { link, words -> link.make(DoodleBluff.write.copy(text = words)) }

            shoot(bea, "pick")
            val titles = artist.titles()
            pick(DoodleBluff.titles, titles.indexOf("tall chair"))
            compose.shoot("doodlebluff-$players-picked")
            if (players == 5) shootTurned("doodlebluff-picked")
            links.drop(1).zip(listOf("tall chair", "climbing", "tall chair", titles.first { it.uppercase() !in bluffs })) { link, words -> link.make(DoodleBluff.pick(titles.indexOf(words).coerceAtLeast(0), checkNotNull(artist.seat))) }
            links.drop(5).forEach { link -> link.make(link.now().moves.last()) }

            compose.waitUntil(60_000) { bea.now().moves == listOf(DoodleBluff.next) }
            shoot(bea, "scored")
            window = null
        }
        showSetup(DoodleBluff)
        compose.shoot("doodlebluff-setup")
    }

    @Test
    fun aSheetOfDotsAndBoxes() {
        fun Snapshot.lines() = view.piles.count { it.pieces.singleOrNull() is Line }
        fun Snapshot.taken() = view.piles.count { it.pieces.singleOrNull() is Initial }

        for ((players, boxes) in listOf(2 to 3, 4 to 6)) {
            val rules = Rules.DEFAULT.with(DotsAndBoxes.boxesOption, boxes)

            DotsAndBoxes.shoot(HandTable(players), "dots-$players-first", rules) { it.lines() == 0 }
            DotsAndBoxes.shoot(HandTable(players), "dots-$players-late", rules) { it.taken() >= boxes }
        }
        DotsAndBoxes.shoot(HandTable(3), "dots-3-late") { it.taken() > 6 }
        shootTurned("dots-3-late")
        window = DpSize(360.dp, 640.dp)
        DotsAndBoxes.shoot(HandTable(4), "dots-4-small") { it.taken() > 6 }
        window = null
        DotsAndBoxes.shootWon("dots")

        showSetup(DotsAndBoxes)
        compose.shoot("dots-setup")
    }

    @Test
    fun aWordOfHangmanWithNumbersAndTheBatmanSymbol() {
        val rules = Rules.DEFAULT.with(Hangman.numbersOption, true).with(Hangman.batOption, true)
        val (setter, bea, cat) = seats(3)
        var match = Match.start(Hangman, players = 3, rules, seed = 0)

        fun play(seat: Seat, move: Move) {
            match = checkNotNull(match.play(seat, move, match.version))
        }
        fun shoot(seat: Seat, name: String, typed: String = ""): WrittenLink {
            val link = match.snapshot(seat).run { WrittenLink(seat, view, moves, toAct) }

            show(HandTable(3, seat), listOf(link), host, game = Hangman)
            typed.forEach { compose.onNodeWithTag(keyTag(it)).performClick() }
            compose.shoot("hangman-$name")

            return link
        }

        shoot(setter, "think", typed = "BATMAN 1989 ^")
        play(setter, match.snapshot(setter).moves.filterIsInstance<Move.Write>().single().copy(text = "BATMAN 1989 ^"))

        for ((seat, letter) in listOf(bea to '9', cat to 'A', bea to '7', cat to '0')) {
            play(seat, Hangman.call(letter))
            while (match.snapshot(setter).moves.isNotEmpty()) play(setter, match.snapshot(setter).moves.single())
        }

        // Drawn while it is watched, and not there from the start, for all of it to be seen to have been
        play(bea, Hangman.call('^'))
        val watched = shoot(setter, "write")
        play(setter, match.snapshot(setter).moves.single())
        compose.runOnUiThread { watched.snapshots.value = match.snapshot(setter) }
        compose.mainClock.advanceTimeBy(1_500)
        compose.shoot("hangman-written")

        shoot(cat, "call")
        window = DpSize(360.dp, 640.dp)
        shoot(cat, "call-small")
        window = null

        showSetup(Hangman, rules)
        compose.shoot("hangman-setup")
    }

    @Test
    fun aCrosswordOfBananagrams() {
        fun grid(vararg rows: String) = Grid().with(letterGrid(*rows, at = Square(3, -2)))

        fun shoot(name: String, hands: List<Tiles>, caller: Seat? = null, picked: Int? = null) {
            val state = BananagramsState(Rules.DEFAULT, hands, letterTilesOf("EEIOTRS"), isSplit = true, caller = caller).let { Bananagrams.onward(it) ?: it }
            val ann = Seat(0)

            show(HandTable(hands.size, ann), listOf(WrittenLink(ann, Bananagrams.view(state, ann), Bananagrams.legalMoves(state, ann), toAct = emptySet())), host, game = Bananagrams)
            picked?.let { pick(Bananagrams.hand(ann), it) }
            compose.shoot("bananagrams-$name")
        }

        val done = Tiles(emptyList(), grid("..PLAY", "F.E...", "A.E...", "SPLIT.", "T...H.", "...WIN", "....N.", "....K."))
        val begun = Tiles(letterTilesOf("QUIETLYGROWNBEAD"), grid("CAT", "O..", "W.."))
        val behind = Tiles(letterTilesOf("QUIETLYGROWNBEADSOFJAMANDHONEYTOASTS"))

        shoot("begun", listOf(begun, behind), picked = 3)
        shoot("done", listOf(done, behind))
        shoot("rotten", listOf(begun, Tiles(emptyList(), grid("CTA", "O..", "W.."))) + List(6) { Tiles(emptyList(), out = "Rotten banana") }, caller = Seat(1))

        window = DpSize(360.dp, 640.dp)
        shoot("behind-small", listOf(behind, done))
        shoot("wide-small", listOf(Tiles(letterTilesOf("QUIET"), grid("COUNTERCLOCKWISELY")), done), picked = 2)
        window = null
    }

    @Test
    fun aFaceForWoolyWilly() {
        val recording = WoolyWilly.inPlay as Recording
        val links = Match.start(WoolyWilly, recording.seats, Rules.DEFAULT, recording.seed).hosted()
        fun shoot(stage: String) {
            show(HandTable(recording.seats), listOf(links.first()), host, game = WoolyWilly)
            compose.shoot("woolywilly-$stage")
        }

        shoot("start")
        // All of it, whose last magnet is still down
        val (card, all) = recording.moves.last { it.drawings.isNotEmpty() }.drawings.entries.single()
        fun draw(entries: List<Int>) = entries.forEach { links[Drawing.handOf(it)].draw(card, listOf(Drawing.doneBy(it))) }
        draw(all.done.dropLast(8))
        shoot("drawing")
        draw(all.done.takeLast(8))
        shoot("drawn")
        shootTurned("woolywilly-drawn")
        window = DpSize(360.dp, 640.dp)
        shoot("small")
        window = null

        links.forEach { it.play(imDone, runBlocking { it.snapshots.first() }.version) }
        shoot("hello")
    }

    @Test
    fun aTurnOfWhosit() {
        for (players in listOf(3, 6)) {
            Whosit.shoot(HandTable(players), "whosit-$players-ask") { now -> now.moves.any { it is Move.Play && it.from.name == "hand" } && now.view.facts.size > players * 3 }
        }
        val three = HandTable(3)
        Whosit.shoot(three, "whosit-answer") { Move.Say("No") in it.moves }
        Whosit.shoot(three, "whosit-choose") { now -> now.moves.any { it is Move.Take } }
        Whosit.shoot(three, "whosit-wrong") { it.view.notice?.text == "is wrong" }
    }

    @Test
    fun aTurnOfClue() {
        for (players in listOf(3, 6)) {
            Clue.shoot(HandTable(players), "clue-$players-move") { now -> now.moves.any { it is Move.Play && it.from.name != "hand" } }
        }
        val three = HandTable(3)
        Clue.shoot(three, "clue-suggest") { now -> now.view.board == null && Move.Say("Don't accuse") !in now.moves }
        Clue.shoot(three, "clue-accuse") { Move.Say("Don't accuse") in it.moves }
        Clue.shoot(three, "clue-show") { now -> now.moves.any { it is Move.Play && it.from.name == "hand" } }
        Clue.shoot(three, "clue-wrong") { Move.Say("Put them back") in it.moves }
    }

    @Test
    fun aTurnOfLife() {
        fun Snapshot.says(word: String) = moves.any { it is Move.Say && it.word == word }

        for (players in listOf(2, 6)) {
            Life.shoot(HandTable(players), "life-$players-spin") { now -> now.says("Buy") && now.says("Pay off a loan") && now.view.facts.any { it.label == "Insured" } }
        }
        val three = HandTable(3)
        Life.shoot(three, "life-start") { it.says("College") }
        Life.shoot(three, "life-read") { it.says("Skip") && it.view.ask == "Go to night school?" }
        Life.shoot(three, "life-career") { it.view.ask == "Pick a career" }
        Life.shoot(three, "life-buy") { now -> now.says("Done") && now.moves.size > 6 }
        Life.shoot(three, "life-retire") { it.says("Millionaire Estates") }
        Life.shootWon("life")
    }

    private val TableView.pieces get() = piles.filter { it.place is PilePlace.Cell }.sumOf { it.pieces.size }

    private fun Game<*>.shootWon(name: String) {
        val two = HandTable(2)
        val over = (1L..500).firstNotNullOf { seed -> playedAt(two, seed).last().takeIf { it.outcome?.places?.first()?.size == 1 } }

        show(two, listOf(WrittenLink(two.me, over.view, over.moves, over.toAct, over.outcome)), host, game = this)
        compose.shoot("$name-won")
    }

    @Test
    fun aHandOfCasinoWar() {
        for (players in listOf(2, 4, 6)) {
            val table = HandTable(players)

            CasinoWar.shoot(table, "casinowar-$players-tie") { Move.Say("Go to war") in it.moves }
            CasinoWar.shoot(table, "casinowar-$players-war") { now -> now.view.ask.isNotEmpty() && now.view.piles.any { it.id.name == "dealer" && it.pieces.size > 1 } }
        }
    }

    @Test
    fun aHandOfThreeCardPoker() {
        for (players in listOf(1, 4, 6)) {
            val table = HandTable(players)

            ThreeCardPoker.shoot(table, "threecardpoker-$players-asked") { now -> now.moves.any { it == Move.Say("Fold") } }
            ThreeCardPoker.shoot(table, "threecardpoker-$players-won") { now -> now.view.piles.any { it.id.seat == table.me && it.paid > 0 } }
        }
    }

    @Test
    fun aHorseRace() {
        for (players in listOf(1, 4, 8)) {
            val table = HandTable(players)

            HorseRacing.shoot(table, "horseracing-$players-bets") { now -> now.view.piles.any { it.isToBetOn && it.chips.isNotEmpty() } }
            HorseRacing.shoot(table, "horseracing-$players-won") { now -> now.view.piles.any { it.paid > 0 } }
        }
    }

    @Test
    fun aHandOfBaccarat() {
        fun Snapshot.hasWon() = "wins" in view.notice?.text.orEmpty() && view.piles.any { it.paid > 0 }

        for (players in listOf(1, 4, 8)) Baccarat.shoot(HandTable(players), "baccarat-$players") { it.hasWon() }
        Baccarat.shoot(HandTable(2), "baccarat-no-pairs", Rules.DEFAULT.with(Baccarat.pairsOption, false)) { it.hasWon() }
    }

    @Test
    fun blackjackWithEveryMoveThereIs() {
        val rules = Rules.DEFAULT.with(Blackjack.surrenderOption, true)
        val five = HandTable(5)

        Blackjack.shoot(five, "blackjack-bets", rules) { now -> now.view.piles.count { it.chips.isNotEmpty() } == 3 && Blackjack.bet(10) in now.moves }
        Blackjack.shoot(five, "blackjack-won", rules) { now -> nextHand in now.moves && now.view.piles.any { it.chips.isEmpty() && it.id.seat != null } && now.view.piles.count { it.chips.isNotEmpty() } > 2 }
        Blackjack.shoot(five, "blackjack-choices", rules) { Blackjack.split in it.moves && Blackjack.surrender in it.moves }
        Blackjack.shoot(five, "blackjack-insurance", rules) { Blackjack.insure in it.moves }
        Blackjack.shoot(five, "blackjack-split", rules) { now -> Blackjack.hit in now.moves && now.view.piles.any { it.id == Blackjack.hand(five.me, 2) } }
        Blackjack.shoot(five, "blackjack-two-splits", rules) { now -> now.view.piles.count { it.id.name == Blackjack.hand(five.me, 2).name } > 1 }
        Blackjack.shoot(five, "blackjack-discards", rules) { now -> Blackjack.hit in now.moves && now.view.piles.any { it.id == Blackjack.discard && it.pieces.size > 20 } }
    }

    @Test
    fun spanish21WithEveryMoveThereIs() {
        val five = HandTable(5)

        Spanish21.shoot(five, "spanish21-match") { Spanish21.noMatch in it.moves }
        Spanish21.shoot(five, "spanish21-choices") { Spanish21.split in it.moves && Spanish21.surrender in it.moves }
        Spanish21.shoot(five, "spanish21-rescue") { Spanish21.rescue in it.moves }
        Spanish21.shoot(five, "spanish21-three-hands") { now -> Spanish21.hit in now.moves && now.view.piles.any { it.id == Spanish21.hand(five.me, 3) } }
        Spanish21.shoot(five, "spanish21-won") { now -> nextHand in now.moves && now.view.piles.any { it.id.seat == five.me && it.paid > 0 } }
    }

    @Test
    fun eachStepOfATurnOfFs() {
        val four = HandTable(4)
        val call = Move.Say("FS on the draw")
        val lay = { now: Snapshot -> now.moves.firstNotNullOfOrNull { move -> (move as? Move.Play)?.takeIf { it.to == Fs.sets(four.me) } } }

        Fs.shoot(four, "fs-ask") { now -> Move.Say("aces") in now.moves && call in now.moves }
        Fs.shoot(four, "fs-whom") { now -> now.moves.any { it is Move.Take } }
        Fs.shoot(four, "fs-answer") { now -> now.moves.any { it is Move.Play && it.to != Fs.sets(four.me) } }
        Fs.shoot(four, "fs-given") { now -> Move.Say("Keep") in now.moves }
        Fs.shoot(four, "fs-fish") { now -> now.moves.any { it is Move.Flip } }
        Fs.shoot(four, "fs-tell") { now -> Move.Say("I didn't") in now.moves }
        for ((name, telling) in listOf("fs-lay" to false, "fs-tell-lay" to true)) {
            val now = Fs.shoot(four, name) { now -> lay(now) != null && telling == Move.Say("I didn't") in now.moves }
            checkNotNull(lay(now)).run { pick(from, *positions.toIntArray()) }
            compose.shoot("$name-picked")
        }
        Fs.shoot(four, "fs-close") { now -> now.moves.singleOrNull()?.let { it == lay(now) } == true }
        Fs.shoot(four, "fs-call") { now -> now.moves == listOf(call) }
        for (table in listOf(HandTable(2), four, HandTable(5))) {
            Fs.shoot(table, "fs-bonus-${table.seats.size}") { now ->
                Move.Say("kings") in now.moves && now.view.facts.count { '½' in it.value } > 1 && now.view.piles.any { it.id == Fs.sets(table.me) && it.pieces.isNotEmpty() }
            }
        }
        showSetup(Fs)
        compose.shoot("fs-setup")
    }

    @Test
    fun partnersAndScoresInEuchre() {
        val four = HandTable(4)

        Euchre.shoot(four, "euchre-bid") { now -> Move.Say("Order up") in now.moves && now.view.scores.all { it.points in 2..9 } }
        Euchre.shoot(four, "euchre-sure-winners") { now -> now.moves.any { it is Move.Play && it.positions.size > 1 } }
        Euchre.shoot(four, "euchre-led-at-once") { now -> now.moves.any { it is Move.Play } && now.view.piles.any { it.id.name == "ahead" && it.pieces.isNotEmpty() } }
        Euchre.shoot(four, "euchre-quick-end") { now -> Move.Say("Quick end") in now.moves && now.toAct == setOf(four.me) }
    }

    @Test
    fun aHandOfThirteen() {
        val four = HandTable(4)
        val now = Hearts.playedAt(four).first { it.moves.isNotEmpty() }

        show(four, listOf(WrittenLink(four.me, now.view, now.moves, now.toAct)), host, game = Hearts)
        compose.shoot("hand-of-thirteen")
    }

    @Test
    fun aRoundOfLiarsDiceAndItsEnd() {
        val rules = Rules.DEFAULT.with(LiarsDice.spotOnOption, true)
        val liar = Move.Say("Liar!")

        for (table in listOf(HandTable(2), HandTable(6))) {
            val players = table.seats.size

            show(table, listOf(WrittenLink(table.me, LiarsDice.playedAt(table).first().view)), host, game = LiarsDice)
            compose.shoot("dice-$players-unrolled")
            LiarsDice.shoot(table, "dice-$players-first", rules) { now -> now.moves.all { it is Move.Say && it.bid != null } }
            LiarsDice.shoot(table, "dice-$players-turn", rules) { liar in it.moves }
            compose.onNodeWithContentDescription("More").performClick()
            compose.onNodeWithTag(bidTag(Bid(1, 6))).performClick()
            compose.shoot("dice-$players-chosen")
            shootTurned("dice-$players-chosen")
            LiarsDice.shoot(table, "dice-$players-called", rules) { Move.Say("Roll the dice") in it.moves }
        }

        for (dice in DiceSet.entries) {
            look = Look(dice = dice)
            LiarsDice.shoot(HandTable(3), "dice-of-${dice.name.lowercase()}", rules) { liar in it.moves }
            LiarsDice.shoot(HandTable(3), "dice-of-${dice.name.lowercase()}-called", rules) { Move.Say("Roll the dice") in it.moves }
        }
        look = Look()

        val two = HandTable(2)
        val over = LiarsDice.playedAt(two).first { it.outcome != null }
        show(two, listOf(WrittenLink(two.me, over.view, outcome = over.outcome)), host, game = LiarsDice)
        compose.shoot("dice-over")
        showSetup(LiarsDice)
        compose.shoot("dice-setup")
    }

    @Test
    fun aTurnOfYahtzeeAndItsEnd() {
        for (table in listOf(HandTable(2), HandTable(6))) {
            val players = table.seats.size

            Yahtzee.shoot(table, "yahtzee-$players-first") { now -> now.moves.single() is Move.Roll }
            val turn = Yahtzee.shoot(table, "yahtzee-$players-turn") { now -> now.moves.size in 5..8 && now.moves.first() is Move.Roll && now.moves.any { it is Move.Score && it.points >= 25 } }
            compose.settle()
            listOf(1, 3).forEach { compose.touchPiece(Yahtzee.dice, it) }
            compose.shoot("yahtzee-$players-kept")
            compose.onNodeWithTag(lineTag(turn.moves.filterIsInstance<Move.Score>().maxBy { it.points }.line)).performClick()
            compose.shoot("yahtzee-$players-chosen")
            shootTurned("yahtzee-$players-chosen")
        }

        val two = HandTable(2)
        val over = Yahtzee.playedAt(two).first { it.outcome != null }
        show(two, listOf(WrittenLink(two.me, over.view, outcome = over.outcome)), host, game = Yahtzee)
        compose.shoot("yahtzee-over")
    }

    /** The first tile, then one that could go to several places and is picked, once [many] are laid, and the end of the hand. */
    private fun <S> Game<S>.shootTiles(name: String, vararg tables: Int, many: Int) {
        fun Snapshot.laid() = view.piles.filter { it.layout == PileLayout.CHAIN }.sumOf { it.pieces.size }

        fun Snapshot.choice() = moves.filterIsInstance<Move.Play>().groupBy { it.positions.single() }.entries.firstOrNull { it.value.size > 1 }?.key

        for (players in tables) {
            val table = HandTable(players)

            shoot(table, "$name-$players-first") { it.laid() == 0 && nextHand !in it.moves }
            val turn = shoot(table, "$name-$players-turn") { it.laid() > many && it.choice() != null }
            compose.settle()
            compose.touchPiece(PileId("hand", table.me), checkNotNull(turn.choice()))
            compose.shoot("$name-$players-picked")
            shootTurned("$name-$players-picked")
            shoot(table, "$name-$players-end") { it.laid() > 14 && nextHand in it.moves }
        }

        showSetup(this)
        compose.shoot("$name-setup")
    }

    @Test
    fun aHandOfDominoesAndItsEnd() {
        Dominoes.shootTiles("dominoes", 2, 4, many = 9)

        val two = HandTable(2)
        Dominoes.shoot(two, "dominoes-long-hand") { now -> now.view.piles.any { it.id == Dominoes.hand(two.me) && it.pieces.size > 9 } }
    }

    @Test
    fun aRoundOfMexicanTrainAndItsEnd() = MexicanTrain.shootTiles("train", 2, 4, 8, many = 20)

    @Test
    fun aTurnOfPig() {
        for (table in listOf(HandTable(2), HandTable(8))) {
            Pig.shoot(table, "pig-${table.seats.size}") { it.view.piles.single().tally.length > 2 }
        }
        shootTurned("pig-8")

        Pig.shoot(HandTable(3), "pig-two-dice", Rules.DEFAULT.with(Pig.twoDiceOption, true)) { it.view.piles.single().tally.length > 2 }
        Pig.shoot(HandTable(2), "pig-bust") { "loses" in it.view.notice?.text.orEmpty() }
    }

    @Test
    fun aTurnOfFarkle() {
        fun shoot(players: Int, name: String, shown: (Snapshot) -> Boolean) = Farkle.shoot(HandTable(players), "farkle-$name", shown = shown)
        fun Snapshot.picked() = checkNotNull(view.pile(Farkle.dice)).picked
        fun Snapshot.kept() = view.piles.single { it.id == Farkle.kept }.pieces.size
        fun Snapshot.says(words: String) = words in view.notice?.text.orEmpty()

        shoot(3, "rolled") { it.kept() == 0 && it.says("worth") }
        pick(Farkle.dice, shoot(3, "kept") { it.kept() == 3 && it.picked().size > 1 && it.moves.any { move -> move is Move.Say } }.picked().first())
        compose.shoot("farkle-put-back")
        shoot(3, "hot") { it.says("hot dice") }
        shoot(3, "farkled") { it.says("farkles") }

        shoot(8, "8") { now -> now.kept() == 4 && now.says("worth") && now.view.facts.any { "Last round" in it.label } }
        shootTurned("farkle-8")
        Farkle.shootWon("farkle")
    }

    @Test
    fun aTurnOfPassThePigs() {
        val words = listOf("Razorback", "Trotter", "Snouter", "Leaning Jowler", "Double", "Sider", "pigs out", "bacon")

        for (word in words) {
            PassThePigs.shoot(HandTable(2), "pigs-${word.replace(" ", "-").lowercase()}") { word in it.view.notice?.text.orEmpty() }
        }
        PassThePigs.shoot(HandTable(8), "pigs-8") { it.view.piles.single().tally.length > 2 }
        shootTurned("pigs-8")
    }

    @Test
    fun aBoutOfDiceJiuJitsu() {
        val table = HandTable(2)
        fun Snapshot.dice(name: String) = view.piles.filter { it.id.name == name }.flatMap { it.pieces }

        DiceJiuJitsu.shoot(table, "jiujitsu-start") { true }
        DiceJiuJitsu.shoot(table, "jiujitsu-won") { it.moves.singleOrNull() is Move.Say }
        shootTurned("jiujitsu-won")
        DiceJiuJitsu.shoot(table, "jiujitsu-war") { it.dice("dice").size > 4 }
        DiceJiuJitsu.shoot(table, "jiujitsu-jack") { now -> now.dice("drawn").isNotEmpty() && now.view.piles.any { it.id == DiceJiuJitsu.graveyard(Seat(1)) && it.pieces.size > 14 } }
        shootTurned("jiujitsu-jack")
        DiceJiuJitsu.shoot(table, "jiujitsu-queen") { it.dice("dice").any { die -> die is OddDie && die.face == "Q" } }
        DiceJiuJitsu.shoot(table, "jiujitsu-queen-war") { "war! Still from" in it.view.notice?.text.orEmpty() }
    }

    @Test
    fun aTurnOfShutTheBox() {
        fun Snapshot.shut() = view.piles.flatMap { it.pieces }.count { it is Flap && !it.isUp }

        for ((players, tiles) in listOf(2 to 9, 6 to 12)) {
            ShutTheBox.shoot(HandTable(players), "box-$tiles", Rules.DEFAULT.with(ShutTheBox.tilesOption, tiles)) { it.shut() == 4 && it.moves.all { move -> move is Move.Flip } }
            shootTurned("box-$tiles")
        }

        ShutTheBox.shoot(HandTable(2), "box-start") { it.shut() == 0 }
        ShutTheBox.shoot(HandTable(2), "box-one-or-two") { it.moves.any { move -> move is Move.Say } }
    }

    @Test
    fun aHandOfGinRummy() {
        val two = HandTable(2)
        fun Snapshot.plays() = moves.filterIsInstance<Move.Play>()

        GinRummy.shoot(two, "gin-upcard") { it.moves.any { move -> move is Move.Say } }
        shootTurned("gin-upcard")

        val knocking = GinRummy.shoot(two, "gin-knock") { now -> now.plays().any { it.to == GinRummy.knock } }
        val discard = knocking.plays().first { it.to == GinRummy.knock }
        pick(discard.from, *discard.positions.toIntArray())
        compose.shoot("gin-knock-picked")

        GinRummy.shoot(two, "gin-laying") { now -> now.plays().any { it.to in GinRummy.melds(two.me).drop(1) } }
        GinRummy.shoot(two, "gin-laying-off") { now -> now.plays().any { it.word == "Lay off" } }
        shootTurned("gin-laying-off")
        GinRummy.shoot(two, "gin-scored") { nextHand in it.moves && "and scores" in it.view.notice?.text.orEmpty() }
    }

    @Test
    fun aTrickThatHasBeenWon() {
        Euchre.shoot(HandTable(4), "trick-won") { it.view.notice?.text == "wins the trick" }
    }

    @Test
    fun theLeastRoomThereIsBesideAName() {
        val five = HandTable(5)
        val named = five.players.map { if (it.seat == five.me) it.copy(name = "Bartholomew Fitzgerald") else it }
        val choices = listOf(five.play(1), five.play(2), five.play(1, 2), five.take)

        show(five, listOf(WrittenLink(five.me, five.view(hand = "3C 7H 7S"), choices)), host, named)
        pick(five.hand(), 1)
        compose.shoot("table-5-long-name")

        val away = named.map { it.copy(away = it.seat in setOf(Seat(1), Seat(3))) }
        show(five, listOf(WrittenLink(five.me, five.view(hand = "3C 7H 7S"), toAct = setOf(Seat(1), Seat(2), Seat(3)))), host, away)
        compose.shoot("table-5-away")
    }

    @Test
    fun aTurnWhosePlayableCardsAreAtTheFarEndOfALongHand() {
        val three = table(3)
        val long = three.view(hand = HandTable.many(22), deck = 0, pile = "9C 5H QD")
        val hand = long.piles.first { it.id == three.hand() }.pieces

        show(three, long, hand.indices.filter { (hand[it] as Card).rank >= Rank.QUEEN }.map { three.play(it) })
        compose.shoot("table-3-far-cards")
    }

    /** As dealt, with a piece picked, and after it was tried where it cannot go. */
    private fun <S> Game<S>.shootHidden(name: String, pile: PileId, position: Int, to: PileId) {
        val two = HandTable(2)
        val links = Match.start(this, two.players.size, Rules.DEFAULT, seed = 1).hosted()

        compose.runOnUiThread { compose.activity.setContent { GameNightTheme { TableScreen(two.players, links.take(1), host, this.name) } } }
        compose.settle()
        compose.shoot("hidden-$name")
        pick(pile, position)
        compose.shoot("hidden-$name-picked")
        touch(to)
        compose.shoot("hidden-$name-refused")
    }

    @Test
    fun movesThatTheirPlayerHasToFind() {
        showSetup(Kings)
        compose.shoot("hidden-setup")
        Kings.shootHidden("kings", Kings.hand(Seat(0)), position = 0, Kings.sides[0])
    }

    @Test
    fun solitaire() {
        val me = Seat(0)
        fun columns(vararg columns: String) = List(7) { index -> columns.getOrElse(index) { "|" }.split("|").map(::cards).let { (down, up) -> Column(down, up) } }
        fun homes(vararg homes: String) = homes.map(::cards)
        fun SolitaireState.shoot(name: String) {
            val table = HandTable(hands.size)
            val moves = Solitaire.tries(this, me).map { it.move } + Solitaire.legalMoves(this, me).filter { it !is Move.Play && it !is Move.Flip }

            show(table, listOf(WrittenLink(me, Solitaire.view(this, me).copy(hidesMoves = true), moves, emptySet(), Solitaire.outcome(this))), if (hands.size == 1) Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}) else host, game = Solitaire)
            compose.shoot("solitaire-$name")
        }

        val middle = Layout(
            stock = cards("6C JC 4D"),
            columns = columns("|KS QH JS 10H 9S 8D 7S", "5C|KH QC JH 10C", "KD 8C|9H 8S 7H 6S 5D 4C", "7C 2H|QS JD 10S 9D", "6H 3D QD|9C 8H", "|", "KC 4H 5S 10D|6D"),
            drawn = cards("7D 3H 5H"),
            homes = homes("AC 2C 3C", "AD 2D", "AH", "AS 2S 3S 4S"),
        )
        val nearly = Layout(
            stock = emptyList(),
            columns = columns("|KS QH JC 10H 9C", "|KH QC JH 10C 9H", "|KD QS JD 10S 9D", "|KC QD JS 10D"),
            homes = homes("AC 2C 3C 4C 5C 6C 7C 8C", "AD 2D 3D 4D 5D 6D 7D 8D", "AH 2H 3H 4H 5H 6H 7H 8H", "AS 2S 3S 4S 5S 6S 7S 8S 9S"),
        )

        showSetup(Solitaire, players = 1)
        compose.shoot("solitaire-setup")
        Solitaire.start(players = 1, Rules.DEFAULT, seed = 1).shoot("dealt")

        fun alone(layout: Layout, ended: Int? = null) = SolitaireState(listOf(Hand(layout, moves = 118, ended)), Rules.DEFAULT, seconds = 400)
        alone(middle).shoot("middle")
        pick(Solitaire.column(me, 2), 3)
        compose.shoot("solitaire-picked")
        shootTurned("solitaire-picked")
        alone(nearly).shoot("can-finish")
        alone(nearly.finished(), ended = 400).shoot("won")

        val three = SolitaireState(listOf(Hand(middle, moves = 74), Hand(nearly, moves = 131), Hand(nearly.finished(), moves = 128, ended = 371)), Rules.DEFAULT.with(Solitaire.drawOption, 3), seconds = 400)
        three.shoot("three-players")
        three.copy(hands = three.hands.take(1).map { it.copy(watched = Seat(1)) } + three.hands.drop(1)).shoot("another-board")
        three.copy(hands = listOf(Hand(middle, moves = 74, ended = 410), Hand(nearly.finished(), moves = 128, ended = 420)) + three.hands.drop(2)).shoot("three-over")
    }

    private fun showSetup(game: Game<*>, rules: Rules = Rules.DEFAULT, players: Int = 4) = compose.runOnUiThread {
        compose.activity.setContent {
            GameNightTheme {
                SetupScreen(Screen.Setup(game, players, rules), onChange = {}, onInvite = {}, onDeal = {}, onBack = {}, onTell = {})
            }
        }
    }

    @Test
    fun aSetupPageOfRulesThatAreOnOrOff() {
        showSetup(Shithead)
        compose.shoot("setup-six-rules")
        showSetup(Blackjack)
        compose.shoot("setup-twelve-rules")
        for (option in listOf(Blackjack.splitOption, Blackjack.tiesOption)) {
            compose.onNodeWithTag(option.key).performScrollTo()
            compose.shoot("setup-twelve-rules-to-${option.key}")
        }
    }

    @Test
    fun jokersAndDecks() {
        val full = Rules.DEFAULT.with(OpenPlay.decks, 2).with(OpenPlay.jokers, true)

        showSetup(OpenPlay, full)
        compose.shoot("jokers-setup-open-table")
        showSetup(Blackjack, Rules.DEFAULT.with(Blackjack.decksOption, 6))
        compose.shoot("jokers-setup-blackjack")

        val four = HandTable(4)
        val played = four.view(hand = "3C 7D KH 10S *S", deck = 0, pile = "9C QS KC *H", notice = Notice("plays a joker on a king", Seat(3)))
        show(four, played, (2..4).map { four.play(it) })
        compose.shoot("jokers-shithead-played")

        show(four, four.view(hand = "JC QD KH *H *S", deck = 0, pile = "9C QS KC"), (2..4).map { four.play(it) } + four.play(3, 4))
        pick(four.hand(), 3, 4)
        compose.shoot("jokers-shithead-held")

        val five = HandTable(5)
        val words = listOf("Deal 7 each") + List(30) { "Turn a card" }
        val now = words.fold(Match.start(OpenPlay, five.players.size, full, seed = 1)) { match, word -> checkNotNull(match.play(five.me, Move.Say(word), match.version)) }.snapshot(five.me)
        show(five, listOf(WrittenLink(five.me, now.view, now.moves, now.toAct)), host, game = OpenPlay)
        compose.shoot("jokers-open-table")
    }

    @Test
    fun aFullTableOfWarWhoseNearestPlayerHasALongName() {
        val four = HandTable(4)
        val link = WrittenLink(four.me, War.view(War.start(four.players.size, Rules.DEFAULT, seed = 1), four.me), toAct = setOf(Seat(1)))

        show(four, listOf(link), host, four.players.map { if (it.seat == four.me) it.copy(name = "Bartholomew the Elder") else it })
        compose.shoot("table-4-war")
    }

    @Test
    fun everySeatOnOnePhone() {
        val three = HandTable(3)
        val view = three.view(hand = "3C 7H 7S 9D KC")
        val links = three.seats.map { seat -> WrittenLink(seat, view, if (seat == three.me) listOf(three.play(1), three.play(2), three.play(1, 2)) else emptyList(), toAct = setOf(three.me)) }

        show(three, links, Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))
        pick(three.hand(), 1)
        compose.shoot("table-3-one-phone")
    }
}
