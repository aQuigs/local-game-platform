package com.sqftware.gamenight.tools.saves

import com.sqftware.gamenight.games.catalog.Catalog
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
    fun nothingIsGoneThatASaveMayHaveInIt() =
        assertEquals("what saves have that cannot be read any more, as the KDoc of Stand says how to mend", emptyList<String>(), shapesNow().problemsWith(writtenShapes()))

    @Test
    fun aHouseRuleNewToAGameSaysWhatItsGamesUntilThenCountAs() =
        assertEquals("house rules without a Before, which players have games from before of", emptyList<String>(), Catalog.flatMap(writtenShapes()::undecidedIn))

    @Test
    fun whateverAStateCanHaveInItCanBeWritten() = assertEquals("what is not @Serializable", emptyList<String>(), shapesNow().leftOut())

    @Test
    fun whatAStateIsMadeOfIsWrittenDown() =
        assertEquals("new in a state or in the house rules, so run ./gradlew -q :tools:saves:run", emptySet<String>(), shapesNow().newSince(writtenShapes()))
}
