package com.sqftware.gamenight.tools.saves

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonNames
import org.junit.Assert.assertEquals
import org.junit.Test

/** What would end a game that lies paused is noticed before any player has the update. */
class ShapesTest {
    @Serializable
    @SerialName("Hand")
    private data class Hand(val cards: List<Int>, val suit: Suit?, val drawn: Int = 0)

    @Serializable
    @SerialName("Suit")
    private enum class Suit { HEARTS, SPADES }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    @SerialName("Renamed")
    private data class Renamed(@JsonNames("before") val now: Int)

    @Serializable
    @SerialName("Pile")
    private data class Pile<T>(val top: T?, val under: Pile<T>? = null)

    private val now = Shapes.of(Hand.serializer().descriptor)

    private fun problemsWith(vararg older: String) = now.problemsWith(Shapes.read(older.toList()))

    @Test
    fun aShapeReadsAsItWasWritten() {
        assertEquals(listOf("Hand cards:list<kotlin.Int> suit:Suit? drawn:kotlin.Int=", "Suit HEARTS SPADES"), now.lines)
        assertEquals(emptyList<String>(), problemsWith(*now.lines.toTypedArray()))
        assertEquals(emptySet<String>(), now.newSince(Shapes.read(now.lines)))
    }

    @Test
    fun whatIsNewIsReadFromAnOlderSaveOnlyWithADefault() {
        assertEquals(emptyList<String>(), problemsWith("Hand cards:list<kotlin.Int> suit:Suit?", "Suit HEARTS"))
        assertEquals(listOf("Hand needs suit:Suit?, which no older save has"), problemsWith("Hand cards:list<kotlin.Int>"))
        assertEquals(setOf("Hand"), now.newSince(Shapes.read(listOf("Hand cards:list<kotlin.Int> suit:Suit?", "Suit HEARTS SPADES"))))
    }

    @Test
    fun whatIsGoneOrOfAnotherTypeIsNot() {
        assertEquals(listOf("Hand has lost held"), problemsWith("Hand cards:list<kotlin.Int> suit:Suit? held:kotlin.Int"))
        assertEquals(listOf("Suit has lost CLUBS", "Foot is gone"), problemsWith("Suit HEARTS SPADES CLUBS", "Foot"))
        assertEquals(listOf("Hand had cards:kotlin.Int, not cards:list<kotlin.Int>"), problemsWith("Hand cards:kotlin.Int suit:Suit?"))
        assertEquals("one that may be null by now", emptyList<String>(), problemsWith("Hand cards:list<kotlin.Int> suit:Suit"))
    }

    @Test
    fun aPileOfOneThingIsNoneOfAnother() {
        val piles = Shapes.of(Pile.serializer(Suit.serializer()).descriptor)

        assertEquals(listOf("Pile<Suit> top:Suit? under:Pile<Suit>?=", "Suit HEARTS SPADES"), piles.lines)
        assertEquals(listOf("Pile<Suit> is gone", "Suit is gone"), Shapes.of(Pile.serializer(Int.serializer()).descriptor).problemsWith(piles))
    }

    @Test
    fun aHouseRuleNewToAGameThatPlayersHaveSaysWhatItsGamesUntilThenCountAs() {
        val jokers = RuleOption.Switch("jokers", "Jokers", default = false)
        fun undecided(option: RuleOption<*>, vararg written: String) = Shapes.read(written.toList()).undecidedIn(object : Game<Countdown.State> by Countdown {
            override val options = listOf(option)
        })

        assertEquals(listOf("Countdown: jokers"), undecided(jokers, "rules.countdown countdown.start=5"))
        assertEquals("the first of its rules", listOf("Countdown: jokers"), undecided(jokers, "rules.countdown"))
        assertEquals("one that says", emptyList<String>(), undecided(jokers.copy(before = Before.Omitted), "rules.countdown"))
        assertEquals("no new one", emptyList<String>(), undecided(jokers, "rules.countdown jokers=false jokers=true"))
        assertEquals("a new game", emptyList<String>(), undecided(jokers, "rules.war"))
    }

    @Test
    fun whatIsRenamedIsReadForAsLongAsItKeepsItsOldName() {
        val renamed = Shapes.of(Renamed.serializer().descriptor)
        assertEquals(listOf("Renamed now|before:kotlin.Int"), renamed.lines)
        assertEquals(emptyList<String>(), renamed.problemsWith(Shapes.read(listOf("Renamed before:kotlin.Int"))))

        assertEquals(listOf("Renamed has lost before"), Shapes.read(listOf("Renamed now:kotlin.Int")).problemsWith(renamed))
    }
}
