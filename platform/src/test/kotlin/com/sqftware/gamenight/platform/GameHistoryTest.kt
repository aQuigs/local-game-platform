package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.amountIn
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.theLessTheBetter
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.io.files.Path
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameHistoryTest {
    private class Golf(override val options: List<RuleOption<*>> = emptyList()) : Game<Countdown.State> by Countdown {
        override val name = "Golf"
        override val formerName = "Strokes"

        override fun meritOf(score: String) = theLessTheBetter(score)
    }

    private val golf = Golf()
    private val holes = RuleOption.Pick("holes", "Holes", listOf(3, 9), default = 9)
    private val jokers = RuleOption.Switch("jokers", "Jokers", default = false)
    private val journal = TestJournals()["games"]
    @get:Rule
    val folder = TemporaryFolder()

    private val now = Instant.parse("2026-12-29T20:00:00Z")
    private val history = GameHistory(journal, listOf(golf))

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val beaWon = outcomeOf(listOf(setOf(bea), setOf(ann)))

    private fun ended(match: String, best: String? = null, game: String = "Golf", players: List<String> = listOf("Ann", "Bea"), own: Seat? = ann, at: Instant = now, rules: Map<String, String>? = null) =
        PastGame(match, game, at, players, beaWon, listOf(best, null), own, rules).also(history::keep)

    private fun shown(filter: HistoryFilter, games: List<Game<*>> = listOf(golf)) = history.read().shownBy(filter, games).map { it.match }

    /** How a game of golf with these [options] was played, going by the [rules] that were kept of it. */
    private fun way(vararg options: RuleOption<*>, rules: Map<String, String>?) = ended("k", rules = rules).way(listOf(Golf(options.toList())))

    @Test
    fun theLastGameComesFirstAndOneWhoseEndIsShownAgainIsThereOnce() {
        val first = ended("k 1", "Score 41")
        val second = ended("k 2", at = now + 1.days)
        ended("k 1", "Score 41", at = now + 2.days)

        assertEquals(listOf(second, first), GameHistory(journal).read())
    }

    @Test
    fun aLineThatWasCutOffDoesNotTakeTheNextGameWithIt() {
        val file = folder.root.resolve("games").apply { writeText("{\"match\":\"k 1\",\"ga") }
        val kept = ended("k 2")
        GameHistory(JournalFolder(Path(folder.root.path))["games"]).keep(kept)

        assertEquals(listOf(kept), GameHistory(JournalFolder(Path(folder.root.path))["games"]).read())
        assertEquals(1, file.readLines().size)
    }

    @Test
    fun aGameThatWasRenamedSinceGoesByItsNewName() {
        ended("k 1", game = "Strokes")

        assertEquals(listOf("Golf"), history.read().map { it.game })
    }

    @Test
    fun gamesAreReadBackAsPhonesHaveAlwaysKeptThem() {
        journal.add("""{"match":"k 1","game":"Hearts","at":"2026-12-29T20:00:00Z","players":["Ann","Bea"],"outcome":{"places":[[1],[0]]},"scores":["Score 26",null],"own":0,"later":true}""")
        journal.add("not a game")

        assertEquals(listOf(PastGame("k 1", "Hearts", now, listOf("Ann", "Bea"), beaWon, listOf("Score 26", null), ann)), history.read())
    }

    @Test
    fun gamesAreNarrowedToOneAndToThoseThatAWholeGroupWasIn() {
        ended("all", players = listOf("Ann", "Bea", "Cal"))
        ended("two")
        ended("other", game = "War")

        assertEquals(listOf("two", "all"), shown(HistoryFilter(game = "Golf")))
        assertEquals(listOf("all"), shown(HistoryFilter(players = setOf("Bea", "Cal"))))
        assertEquals(listOf("other", "two", "all"), shown(HistoryFilter()))
    }

    @Test
    fun theBestScoreIsTheLowestWhereLessIsBetterAndAGameWithoutOneComesLast() {
        ended("41", "Score 41")
        ended("none")
        ended("9", "Score 9")
        val best = HistoryFilter(game = "Golf", bestFirst = true)

        assertEquals(listOf("9", "41", "none"), shown(best))
        assertEquals("where more is better", listOf("41", "9", "none"), shown(best, listOf(object : Game<Countdown.State> by golf {
            override fun meritOf(score: String) = amountIn(score)
        })))
    }

    @Test
    fun onlyScoresOfGamesPlayedAlikeAreComparedThoseOfTheWayPlayedLastUnlessAnotherIsPicked() {
        val games = listOf(Golf(listOf(holes, jokers)))
        val usual = mapOf("holes" to "9", "jokers" to "false")
        ended("unknown", "Score 1")
        ended("short", "Score 7", rules = usual + ("holes" to "3"))
        ended("9 usual", "Score 9", rules = usual)
        ended("41 usual", "Score 41", rules = usual)

        val ways = history.read().ways(HistoryFilter(game = "Golf"), games)
        val best = HistoryFilter(game = "Golf", bestFirst = true)

        assertEquals(listOf(WayPlayed(), WayPlayed(listOf(HouseRule.Pick("Holes", "3"))), WayPlayed(isKnown = false)), ways)
        assertEquals(listOf("9 usual", "41 usual"), shown(best, games))
        assertEquals(listOf("short"), shown(best.playedIn(ways[1]), games))
        assertEquals("however they were played", HistoryFilter(game = "Golf"), best.playedIn(null))
    }

    @Test
    fun onlyTheWaysThatThePlayersPickedHavePlayedAreThereToPickAndTheOnePicked() {
        val games = listOf(Golf(listOf(holes)))
        ended("with Cal", players = listOf("Ann", "Cal"), rules = mapOf("holes" to "3"))
        ended("with Bea", rules = mapOf("holes" to "9"))
        val short = WayPlayed(listOf(HouseRule.Pick("Holes", "3")))
        fun ways(vararg players: String, way: WayPlayed? = null) = history.read().ways(HistoryFilter("Golf", players.toSet(), way = way), games)

        assertEquals(listOf(short), ways("Cal"))
        assertEquals(listOf(short, WayPlayed()), ways("Cal", way = WayPlayed()))
        assertEquals(emptyList<WayPlayed>(), ways("Dan"))
    }

    @Test
    fun aGameFromBeforeAHouseRuleCountsAsTheRuleSays() {
        val before = mapOf("holes" to "9")
        fun counted(jokers: RuleOption<*>) = way(holes, jokers, rules = before)

        assertEquals("as the usual choice", WayPlayed(), counted(jokers.copy(before = Before.As(false))))
        assertEquals("as another", way(holes, jokers, rules = before + ("jokers" to "true")), counted(jokers.copy(before = Before.As(true))))
        assertEquals("as none", WayPlayed(without = listOf("Jokers")), counted(jokers.copy(before = Before.Omitted)))
        assertEquals("where it does not say", WayPlayed(without = listOf("Jokers")), counted(jokers))
    }

    @Test
    fun aHouseRuleThatMadeNoDifferenceDoesNotSetGamesApart() {
        val wild = RuleOption.Switch("wild", "Wild", default = false, onlyWith = { it[jokers] }, before = Before.Omitted)

        assertEquals(WayPlayed(), way(jokers, wild, rules = mapOf("jokers" to "false", "wild" to "true")))
        assertEquals("nor one from before it", WayPlayed(), way(jokers, wild, rules = mapOf("jokers" to "false")))
    }

    @Test
    fun aRuleOrAChoiceThatThisVersionDoesNotHaveSetsGamesApart() {
        val unknown = mapOf("holes" to "18", "putts" to "2")

        assertEquals(WayPlayed(another = unknown), way(holes, rules = unknown))
    }

    @Test
    fun aRuleThatRestedOnOneThatIsNotKnownSetsGamesApart() {
        val pack = RuleOption.Pick("pack", "Pack", listOf(1, 2), default = 1)
        val wild = RuleOption.Switch("wild", "Wild", default = false, onlyWith = { it[pack] == 2 })
        val gone = mapOf("pack" to "3")

        assertEquals(WayPlayed(listOf(HouseRule.Switch("Wild", on = true)), another = gone), way(pack, wild, rules = gone + ("wild" to "true")))
        assertEquals(WayPlayed(another = gone), way(pack, wild, rules = gone + ("wild" to "false")))
    }

    @Test
    fun onlyOthersWhoGaveANameAreSomeoneToHavePlayedWith() {
        ended("table")
        ended("one phone", players = listOf("", "Bea"), own = null)
        ended("alone", players = listOf("Ann"), own = null)

        assertEquals(listOf(emptyList(), listOf("Bea"), listOf("Bea")), history.read().map { it.others })
    }
}
