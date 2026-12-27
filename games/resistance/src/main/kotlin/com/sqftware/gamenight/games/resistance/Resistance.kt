package com.sqftware.gamenight.games.resistance

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Mission
import com.sqftware.gamenight.table.MissionGame
import com.sqftware.gamenight.table.MissionStage
import com.sqftware.gamenight.table.MissionState
import com.sqftware.gamenight.table.MissionWords
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class ResistanceState(
    override val roles: List<Print>,
    override val leader: Seat,
    override val seed: Long,
    override val stage: MissionStage = MissionStage.Choosing,
    override val team: Set<Seat> = emptySet(),
    override val votes: Map<Seat, Boolean> = emptyMap(),
    override val cards: List<Print> = emptyList(),
    override val rejections: Int = 0,
    override val results: List<Mission> = emptyList(),
    override val notice: Notice? = null,
) : MissionState

/** The Resistance: most players are loyal and some are spies, who know each other and want three of five missions to fail. */
object Resistance : MissionGame<ResistanceState>(MissionWords("mission", "Spies", "the spies win", "The Resistance wins"), Deck.LOYALTY, Deck.MISSION, Deck.TABLEAU) {
    override val name = "The Resistance"
    override val overview = "A few of you are spies. Argue over who goes on each mission, see it succeed or fail, and work out who is lying."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = ResistanceState.serializer()
    override val options = emptyList<RuleOption<*>>()
    override val inPlay get() = recorded
    override val glimpse = MidGame(25, deal = 3)
    override val stats = missionStats()

    internal val SPIES = listOf(Print.SPY_A, Print.SPY_B, Print.SPY_C, Print.SPY_D)
    internal val LOYAL = Print.sheets.getValue(Deck.LOYALTY) - SPIES.toSet()

    override fun howToPlay(rules: Rules) = listOf(
        Lesson(
            "Most of you are in the Resistance, and the rest are spies. Peek at your card to see which you are. The spies see who the other spies are, too. " +
                "There are five missions. The Resistance wins if three succeed, and the spies win if three fail.",
        ),
    ) + missionLessons("The Resistance has to play Success. A spy can play Fail.")

    override fun start(players: Int, rules: Rules, seed: Long): ResistanceState {
        val random = Random(seed)
        val roles = SPIES.shuffled(random).take(spies(players)) + LOYAL.shuffled(random).take(players - spies(players))
        val leader = seats(players).random(random)

        return ResistanceState(roles.shuffled(random), leader, random.nextLong(), notice = Notice("leads first. Peek at your card!", leader))
    }

    override fun ResistanceState.having(leader: Seat, seed: Long, stage: MissionStage, team: Set<Seat>, votes: Map<Seat, Boolean>, cards: List<Print>, rejections: Int, results: List<Mission>, notice: Notice?) =
        copy(leader = leader, seed = seed, stage = stage, team = team, votes = votes, cards = cards, rejections = rejections, results = results, notice = notice)

    override fun isSpy(role: Print) = role in SPIES

    override fun ResistanceState.known(seat: Seat): List<Fact> {
        val (side, plays) = if (isSpy(seat)) "You're a spy" to "play Success or Fail" else "You're in the Resistance" to "play Success"

        return listOfNotNull(
            Fact(if (isPlaying(seat)) "$side: $plays" else side, isSecret = true),
            Fact("Spy", seats = everyone.filter { it != seat && isSpy(it) }.toSet(), isSecret = true).takeIf { isSpy(seat) },
        )
    }
}
