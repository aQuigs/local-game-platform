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

    private fun shown(filter: HistoryFilter, games: List<Game<*>> = listOf(golf)) = history.read().narrowed(filter, games).shown.map { it.match }

    /** How a game of golf with these [options] was played, going by the [rules] that were kept of it. */
    private fun way(vararg options: RuleOption<*>, rules: Map<String, String>?) = ended("k", rules = rules).way(Golf(options.toList()))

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

    private val games = listOf(Golf(listOf(holes, jokers)))

    private fun played(match: String, holes: Int, jokers: Boolean, best: String? = null, players: List<String> = listOf("Ann", "Bea")) =
        ended(match, best, players = players, rules = mapOf("holes" to "$holes", "jokers" to "$jokers"))

    private fun narrowed(filter: HistoryFilter) = history.read().narrowed(filter, games)

    @Test
    fun onlyScoresOfGamesPlayedAlikeAreComparedThoseOfTheWayPlayedLastUnlessAnotherIsPicked() {
        ended("unknown", "Score 1")
        played("short", holes = 3, jokers = false, "Score 7")
        played("9 usual", holes = 9, jokers = false, "Score 9")
        played("41 usual", holes = 9, jokers = false, "Score 41")
        val best = HistoryFilter(game = "Golf", bestFirst = true)

        assertEquals(listOf("9 usual", "41 usual"), shown(best, games))
        assertEquals(mapOf("holes" to "9", "jokers" to "false"), narrowed(best).rules)
        assertEquals(listOf("short"), shown(best.playedBy("holes", "3"), games))
        assertEquals("however they were played", listOf("41 usual", "9 usual", "short", "unknown"), shown(best.copy(bestFirst = false), games))
    }

    @Test
    fun aRuleCanBePickedOnlyWhereGamesDifferInIt() {
        played("with Cal", holes = 3, jokers = false, players = listOf("Ann", "Cal"))
        played("with Bea", holes = 9, jokers = false)
        ended("unknown")

        assertEquals(mapOf("holes" to listOf("3", "9")), narrowed(HistoryFilter("Golf")).choices)
        assertEquals("not in those that were with Bea", emptyMap<String, List<String>>(), narrowed(HistoryFilter("Golf", setOf("Bea"))).choices)
        assertEquals(listOf("with Cal"), shown(HistoryFilter("Golf").playedBy("holes", "3"), games))
        assertEquals("any again", 3, shown(HistoryFilter("Golf").playedBy("holes", "3").playedBy("holes", null), games).size)
    }

    @Test
    fun whatWasPickedLastCountsWhereNoGameWasPlayedByAllOfIt() {
        played("short", holes = 3, jokers = false)
        played("wild", holes = 9, jokers = true)
        val picked = HistoryFilter("Golf").playedBy("holes", "3").playedBy("jokers", "true")

        assertEquals(listOf("wild"), shown(picked, games))
        assertEquals(mapOf("jokers" to "true"), narrowed(picked).rules)
        assertEquals("the other is given up, and does not come back", HistoryFilter("Golf").playedBy("jokers", "true"), narrowed(picked).filter)
        assertEquals(listOf("short"), shown(picked.playedBy("holes", "3"), games))
    }

    @Test
    fun aGameWhoseRulesWereNotKeptDoesNotHideTheBestOfThoseWhoseWere() {
        val best = HistoryFilter("Golf", bestFirst = true)
        ended("before", "Score 3")
        assertEquals(listOf("before"), shown(best, games))

        played("kept", holes = 9, jokers = false, "Score 41")
        ended("at an older app's table", "Score 2")
        assertEquals(listOf("kept"), shown(best, games))
    }

    @Test
    fun theBestScoresKeepToHowItWasPlayedLastInWhatIsNotPicked() {
        val third = RuleOption.Switch("third", "Third", default = false)
        val games = listOf(Golf(listOf(holes, jokers, third)))
        fun played(match: String, holes: Int, jokers: Boolean, third: Boolean) = ended(match, "Score 9", rules = mapOf("holes" to "$holes", "jokers" to "$jokers", "third" to "$third"))
        played("near", holes = 3, jokers = true, third = true)
        played("far", holes = 3, jokers = false, third = false)
        played("last", holes = 9, jokers = true, third = true)

        assertEquals(listOf("near"), shown(HistoryFilter("Golf", bestFirst = true).playedBy("holes", "3"), games))
    }

    @Test
    fun aGameFromBeforeAHouseRuleCountsAsTheRuleSays() {
        val before = mapOf("holes" to "9")
        fun counted(jokers: RuleOption<*>) = way(holes, jokers, rules = before)

        assertEquals("as a choice", before + ("jokers" to "true"), counted(jokers.copy(before = Before.As(true))))
        assertEquals("as none", before + ("jokers" to NO_CHOICE), counted(jokers.copy(before = Before.Omitted)))
        assertEquals("where it does not say", before + ("jokers" to NO_CHOICE), counted(jokers))
    }

    @Test
    fun aHouseRuleThatMadeNoDifferenceDoesNotSetGamesApart() {
        val wild = RuleOption.Switch("wild", "Wild", default = false, onlyWith = { it[jokers] }, before = Before.Omitted)
        val without = mapOf("jokers" to "false")

        assertEquals(without, way(jokers, wild, rules = without + ("wild" to "true")))
        assertEquals("nor one from before it", without, way(jokers, wild, rules = without))
    }

    @Test
    fun aRuleOrAChoiceThatThisVersionDoesNotHaveSetsGamesApart() {
        val pack = RuleOption.Pick("pack", "Pack", listOf(1, 2), default = 1)
        val wild = RuleOption.Switch("wild", "Wild", default = false, onlyWith = { it[pack] == 2 })
        val gone = mapOf("pack" to "3", "wild" to "true", "putts" to "2")

        assertEquals("even in a rule that rests on one", gone, way(pack, wild, rules = gone))
        assertEquals(emptyMap<String, String>(), way(pack, wild, rules = null))
    }

    @Test
    fun aHouseRuleIsToldInWordsEvenOnceItIsTakenOut() {
        val golf = Golf(listOf(RuleOption.Pick("holes", "Holes", listOf(3, 9), default = 9, words = mapOf(3 to "Three")), jokers))

        assertEquals(HouseRule.Pick("Holes", "Three"), golf.houseRule("holes", "3"))
        assertEquals(HouseRule.Pick("Holes", "18"), golf.houseRule("holes", "18"))
        assertEquals(HouseRule.Switch("Jokers", on = true), golf.houseRule("jokers", "true"))
        assertEquals(HouseRule.Pick("putts", "2"), golf.houseRule("golf.putts", "2"))
    }

    @Test
    fun onlyOthersWhoGaveANameAreSomeoneToHavePlayedWith() {
        ended("table")
        ended("one phone", players = listOf("", "Bea"), own = null)
        ended("alone", players = listOf("Ann"), own = null)

        assertEquals(listOf(emptyList(), listOf("Bea"), listOf("Bea")), history.read().map { it.others })
    }
}
