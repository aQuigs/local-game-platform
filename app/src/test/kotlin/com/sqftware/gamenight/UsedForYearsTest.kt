package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.golf.Golf
import com.sqftware.gamenight.games.golf.GolfState
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.GameHistory
import com.sqftware.gamenight.platform.Pace
import com.sqftware.gamenight.platform.PastGame
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.anyRules
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.written
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The app holds up on a phone with far more on it than any has today: years of games, a crowd of friends, a game of more house rules than any has. Whatever is new is
 * gone through too, as soon as a touch leads there. Something new that a phone can have much of is to be given to it here, as much as there could ever be.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class UsedForYearsTest : PhonesNearby() {
    /** Golf, with thirty house rules more, whose words are as long as any. */
    private val ruled = object : Game<GolfState> by Golf {
        override val options = Golf.options + List(30) { index ->
            if (index % 3 == 0) {
                RuleOption.Pick("golf.more$index", "How many cards are dealt by house rule $index", (1..12).toList(), default = 1)
            } else {
                RuleOption.Switch("golf.more$index", "Whoever goes out by house rule $index goes again", default = index % 2 == 0)
            }
        }
    }

    private val games = Catalog.map { if (it === Golf) ruled else it }
    private val friends = List(200) { "Friend $it of the family" }
    private val paused = TestJournals()
    private val history = GameHistory(TestJournals()["games"], games)
    private val stats = PlayerStats(TestStore())

    /** Which menus may have as many screens to go through as it takes, each for a reason. */
    private val long = setOf(
        // Every game that was played, a line each from A to Z
        "history.game",
    )

    /** A phone with all that was ever kept on it, of which nothing that is done on it changes what the next one has. */
    private fun used(name: String) = phone(
        name,
        // Any other to draw is picked by itself too
        favorites = SavedFavorites(TestStore()).apply { leftOut = games.map { it.name }.toSet() - ruled.name },
        journals = paused.copy(),
        games = games,
        stats = stats,
        history = history,
        pace = Pace.UNHURRIED,
    )

    private fun playForYears() {
        val random = Random(1)

        repeat(YEARS_OF_GAMES) { index ->
            val game = if (index % 2 == 0) ruled else games.random(random)
            val names = listOf("Ann") + friends.shuffled(random).take(random.nextInt(1, 6))
            val past = PastGame(
                "$index",
                game.name,
                Clock.System.now() - (YEARS_OF_GAMES - index).days,
                names,
                outcomeOf(names.indices.map { setOf(Seat(it)) }),
                names.map { "Score ${random.nextInt(90)}" },
                Seat(0),
                game.options.written(game.anyRules(random)),
            )

            history.keep(past)
            stats.count(past)
        }

        phone("Ann", journals = paused, games = games, pace = Pace.UNHURRIED).run {
            repeat(30) {
                setUp(War)
                deal(screen as Screen.Setup)
                home()
            }
        }
    }

    /** A phone whose player hosts the only table nearby, where friends have taken every other seat. */
    private fun hosted(host: String): GameNightModel = used(host).apply {
        does {
            setUp(ruled, players = MOST_SEATED, seatsMore = true)
            host(screen as Screen.Setup)
        }

        val table = theTable()
        val guests = friends.take(MOST_SEATED - 1).map(::used)
        guests.forEach { it.does { visit(table) } }
        await("a seat for everyone") { guests.all { it.visit().place != null } }
    }

    /** Whether it is at a game, where there is no end to what can be touched, and whose tests are its own. */
    private val GameNightModel.isPlaying: Boolean get() = when (val on = screen) {
        is Screen.Playing -> true
        is Screen.Hosting -> runBlocking { on.table.place.first() }.links.isNotEmpty()
        else -> false
    }

    private fun assertHoldsUp(faults: Map<String, Set<String>>) = assertEquals(
        "Have it hold up with as much as this phone has, as by saying less at once, by Show more, or by a pick for each part of a choice",
        emptyMap<String, Collection<String>>(),
        faults.mapValues { (place, wrong) -> if (place.split(' ')[1] in long) wrong.filterNot { it.endsWith("screens long") } else wrong }.filterValues { it.isNotEmpty() },
    )

    /** Everything that touches lead to from where [start] is holds up, but for what is past where it [is over][isOver]. Answers which places there are. */
    private fun assertHoldsUpFrom(isOver: (GameNightModel) -> Boolean = { false }, start: () -> GameNightModel): Set<String> {
        var phone: GameNightModel? = null
        val explorer = Explorer(compose, mostly = Golf.name) { phone?.screen?.let { it::class.simpleName }.orEmpty() }

        explorer.explore(
            start = {
                // Which closes any table that it hosts
                phone?.run { does { home() } }
                phone = start().also(::show)
            },
            isOver = { phone?.let { it.isPlaying || isOver(it) } == true },
        )
        assertHoldsUp(explorer.faults)
        assertEquals("Have the same touches from the same start lead to the same", emptyList<String>(), explorer.lost)

        return explorer.faults.keys
    }

    @Test
    fun everythingInTheAppHoldsUpAfterYearsOfPlay() {
        playForYears()
        hosted("Bea")
        repeat(30) { openTable("Host $it of the neighborhood") { awaitCancellation() } }
        await("every table") { tables().size == 31 }

        val places = assertHoldsUpFrom {
            used("Ann").apply {
                // Home offers them one at a time, before anything else
                does { tables().forEach(::putOff) }
            }
        }

        val screens = Screen::class.java.permittedSubclasses.map { it.simpleName }.toSet() - "Playing"
        assertEquals("Have a touch lead there from home, or go there from a test of its own", emptySet<String>(), screens - places.map { it.substringBefore(' ') }.toSet())
        assertTrue("It went by what there is to choose among a crowd, as in $places", places.any { it.startsWith("Stats golf.") })
    }

    @Test
    fun aHostsTableHoldsUpWithEverySeatTaken() {
        playForYears()

        // Any other game is picked as from home, where it is gone through
        assertHoldsUpFrom(isOver = { (it.screen as? Screen.Hosting)?.setup?.game !== ruled }) {
            await("the table before to close") { tables().isEmpty() }
            hosted("Ann")
        }
    }

    @Test
    fun theSetupAndGuideOfEveryGameHoldUp() {
        val phone = used("Ann")
        var shown: Game<*> = ruled
        val explorer = Explorer(compose) { shown.name }

        // Home offers her table, which nothing else here looks at
        hosted("Bea")
        show(phone)
        explorer.look()

        for (game in games) {
            shown = game
            phone.does { setUp(game) }
            explorer.look()
            compose.tap("How to play")
            explorer.look()
            compose.back()
        }

        assertHoldsUp(explorer.faults)
    }

    private companion object {
        /** One a night for eight years. With many more, a menu of them all would not fail but keep the test from ever ending. */
        const val YEARS_OF_GAMES = 3_000
    }
}
