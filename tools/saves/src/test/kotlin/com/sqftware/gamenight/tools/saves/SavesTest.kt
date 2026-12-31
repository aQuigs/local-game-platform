package com.sqftware.gamenight.tools.saves

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Games that players have paused go on after every update, but for those named in ended.txt, one a line as "chess/1.txt" and then why its players lose it. */
class SavesTest {
    private val saves = File("src/main/resources/saves")
    private val ended = File("src/main/resources/ended.txt").takeIf { it.exists() }?.readLines().orEmpty().map { it.substringBefore(' ') }

    @Test
    fun everySaveSinceTheFirstCanBeGoneOnWith() {
        val lost = saves.walk().filter { it.isFile }.associateBy { it.relativeTo(saves).path }.minus(ended).toSortedMap().mapNotNull { (name, save) ->
            runCatching { playOn(save.readLines(), Catalog, steps = 30) }.exceptionOrNull()?.let { "$name: $it" }
        }

        assertEquals("saves that this version ends", emptyList<String>(), lost)
    }

    @Test
    fun everyHouseRuleSaysWhatTheGamesFromBeforeItCountAs() = assertEquals(
        "to have a before = Before.As(choice), or Before.Omitted where no choice is how it was. For a game that is not on main yet, delete its saves and run :tools:saves:run",
        emptySet<String>(),
        undecided(Catalog, saves.walk().filter { it.isFile }.map { it.readLines() }.toList()),
    )

    @Test
    fun aHouseRuleIsUndecidedForAsLongAsASaveIsFromBeforeIt() {
        fun undecided(before: Before<Boolean>?, vararg saves: String) = undecided(listOf(object : Game<Countdown.State> by Countdown {
            override val formerName = "Count"
            override val options = listOf(RuleOption.Switch("jokers", "Jokers", default = false, before = before))
        }), saves.map(::listOf))
        val old = """{"game":"Countdown","rules":{}}"""
        val new = """{"game":"Countdown","rules":{"jokers":"false"}}"""

        assertEquals(setOf("Countdown: jokers"), undecided(before = null, old, new))
        assertEquals("by its former name", setOf("Countdown: jokers"), undecided(before = null, """{"game":"Count","rules":{}}"""))
        assertEquals(emptySet<String>(), undecided(before = null, new))
        assertEquals(emptySet<String>(), undecided(Before.Omitted, old, new))
    }

    @Test
    fun nothingIsGoneThatASaveMayHaveInIt() =
        assertEquals("what saves have that cannot be read any more, as the KDoc of Stand says how to mend", emptyList<String>(), shapesNow().problemsWith(writtenShapes()))

    @Test
    fun whateverAStateCanHaveInItCanBeWritten() = assertEquals("what is not @Serializable", emptyList<String>(), shapesNow().leftOut())

    @Test
    fun whatAStateIsMadeOfIsWrittenDown() =
        assertEquals("new in a state or in the house rules, so run ./gradlew -q :tools:saves:run", emptySet<String>(), shapesNow().newSince(writtenShapes()))
}
