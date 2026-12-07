package com.sqftware.gamenight

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.war.WarState
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.ui.setup.SetupScreen
import com.sqftware.gamenight.ui.table.HandTable
import com.sqftware.gamenight.ui.table.Holding
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.table.WrittenLink
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Only what a setup screen reads matters here: a name, a range of players and rules to choose. It is never played. */
private object SixRules : Game<Unit, Unit, Unit> {
    override val name = "Six rules"
    override val players = 2..5
    override val options = listOf("Swap cards before play", "A 2 resets the pile", "A 10 burns the pile", "Four of a kind burns the pile", "After a 7, play 7 or lower", "Jokers")
        .mapIndexed { at, label -> RuleOption.Switch("six.$at", label, default = at < 4) }

    override fun howToPlay(rules: Rules) = emptyList<String>()

    override fun start(players: Int, rules: Rules, seed: Long) = Unit

    override fun legalMoves(state: Unit, seat: Seat) = emptyList<Unit>()

    override fun play(state: Unit, seat: Seat, move: Unit) = Unit

    override fun view(state: Unit, seat: Seat) = Unit

    override fun outcome(state: Unit): Outcome? = null
}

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
    fun onlyWhenAsked() = assumeTrue("pictures were not asked for", InstrumentationRegistry.getArguments().getString("shots") == "true")

    /** The table as the seat [table] is seen from finds it, with [moves] its own to make. */
    private fun show(table: HandTable, view: TableView, moves: List<CardMove> = emptyList(), toAct: Set<Seat> = setOf(table.me), outcome: Outcome? = null) {
        show(table, listOf(WrittenLink(table.me, view, moves, toAct, outcome)), if (table.me == Seat(0)) host else Role.Guest(table.players.first().name, onLeave = {}))
    }

    private fun show(table: HandTable, links: List<WrittenLink>, role: Role, players: List<Player> = table.players) {
        compose.runOnUiThread {
            compose.activity.setContent {
                GameNightTheme {
                    Surface(Modifier.fillMaxSize()) {
                        // Each table shown is a new one, with nothing kept from the one before it
                        key(links) { TableScreen(players, links, role, Shithead.name, Shithead.guide(Rules.DEFAULT)) }
                    }
                }
            }
        }

        // What a seat is offered can be touched, and a result shows, only once it has been on screen a moment
        compose.mainClock.advanceTimeBy(1_500)
    }

    private val host = Role.Host(onPlayAgain = {}, onLobby = {}, onLeave = {})

    private fun pick(pile: PileId, vararg positions: Int) = positions.forEach { compose.touchCard(pile, it) }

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

            pick(table.hand(), 4)
            compose.shoot("table-$players-pick-changed")

            val took = Notice("played an ace", table.seats.first { it != table.me })
            show(table, table.view(hand = HandTable.many(9), pile = "9C 5H 6C AS", deck = 0, notice = took), listOf(table.take))
            compose.shoot("table-$players-take")

            val last = table.seats.last { it != table.me }
            val places = (table.seats - last + last).map { setOf(it) }
            val left = table.view(hand = "", up = "", down = 0, others = { if (it == last) Holding(hand = 4, up = "", down = 0) else Holding(0, "", 0) }, deck = 0, pile = "", burned = 31, notice = Notice("is left holding cards", last))
            show(table, left, toAct = emptySet(), outcome = Outcome(places))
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
        val seen = mapOf<String, (WarState) -> Boolean>(
            "battle" to { state -> state.toFlip.size == 1 && state.fighting.size == state.players },
            "won" to { state -> state.winner != null },
            "war" to { state -> seats(state.players).any { state.table[War.faceDown(it)].isNotEmpty() } && state.winner == null && state.toFlip.size == 1 },
        )

        for (players in listOf(2, 4)) {
            val table = HandTable(players)

            for ((name, wanted) in seen) {
                val state = warAt(players, wanted)
                fun link(seat: Seat) = WrittenLink(seat, War.view(state, seat), War.legalMoves(state, seat), toAct = state.toFlip)

                show(table, listOf(link(table.me)), host)
                compose.shoot("war-$players-$name")

                show(table, table.seats.map(::link), Role.OnePhone(onPlayAgain = {}, onLeave = {}))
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
        val hand = long.piles.first { it.id == three.hand() }.cards

        show(three, long, hand.indices.filter { hand[it]!!.rank >= Rank.QUEEN }.map { three.play(it) })
        compose.shoot("table-3-far-cards")
    }

    @Test
    fun aSetupPageOfRulesThatAreOnOrOff() {
        compose.runOnUiThread {
            compose.activity.setContent {
                GameNightTheme {
                    Surface(Modifier.fillMaxSize()) {
                        SetupScreen(Screen.Setup(Shithead, players = 4, Rules.DEFAULT), onChange = {}, onInvite = {}, onDeal = {}, onBack = {})
                    }
                }
            }
        }

        compose.shoot("setup-six-rules")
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

        show(three, links, Role.OnePhone(onPlayAgain = {}, onLeave = {}))
        pick(three.hand(), 1)
        compose.shoot("table-3-one-phone")
    }
}
