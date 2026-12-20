package com.sqftware.gamenight.games.codenames

import com.sqftware.gamenight.games.codenames.Codenames.SPYMASTER
import com.sqftware.gamenight.table.Agent
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.captioned

internal val howToPlay = listOf(
    Lesson("There are two teams, each with a spymaster $SPYMASTER who gives clues. Be the first team to find all of its words on the table."),
    Lesson("Until one of the two spymasters starts, anyone else can be spymaster for their team instead."),
    Lesson(
        "Some of the words on the table are red, and some are blue. Only the spymasters can peek at which. If you're the spymaster, think of a one-word clue that fits as many of your words as you can, like “river” for Bank and Boat. " +
            "Choose how many it fits, then type it, or say it aloud if you're all in one room. Don't use any word on the table, or part of one. Say nothing else, and keep a straight face!",
        title = "Giving a clue",
        shows = clue,
    ),
    Lesson("Tap Zero if your clue fits none of your words, to warn your team off some. Tap Unlimited to send your team back for words they missed too.", title = "Zero and Unlimited"),
    Lesson(
        "The rest of the team talks it over. Tap a word, and guess it. As long as you find your own words, you may guess again, up to one more time than the number of the clue, or as often as you like after Zero or Unlimited. You can stop after the first guess.",
        title = "Guessing",
        shows = guesses,
    ),
)

private const val ACROSS = 3

private val spymaster get() = Seat(0)
private val guesser get() = Seat(2)

/** Nine words, of which red has yet to find any. */
private val state get() = CodenamesState(
    listOf("Bank", "Crown", "Boat", "Ghost", "Piano", "Fork", "Lion", "Moon", "Clock"),
    listOf(Agent.RED, Agent.BLUE, Agent.RED, Agent.ASSASSIN, Agent.RED, Agent.BYSTANDER, Agent.BLUE, Agent.BYSTANDER, Agent.BLUE),
    Team.RED,
    mapOf(Team.RED to listOf(spymaster, guesser), Team.BLUE to listOf(Seat(1), Seat(3))),
    Stage.Guessing(2),
)

private val clue: Illustration get() {
    fun CodenamesState.shown(seat: Seat, caption: String) = Scene(TableView(words.indices.map { at -> card(seat, at, bare(at % ACROSS * 2, at / ACROSS * 2, 2, 2)) }), caption)

    return Illustration(
        listOf(state.shown(spymaster, "Spymaster sees"), state.guessed("Bank").guessed("Boat").shown(guesser, "Clue: river, 2")),
        "The red spymaster sees that Bank, Boat and Piano are red. Crown, Lion and Clock are blue, Fork and Moon are bystanders, and Ghost is the assassin. The clue is “river, 2,” and red's team finds Bank and Boat.",
        inOrder = true,
    )
}

private val guesses: Illustration get() {
    val scenes = Agent.entries.map { agent ->
        val word = state.words[state.key.indexOf(agent)]
        val after = state.guessed(word)
        val whose = when (agent) {
            state.turn.agent -> "Your own word"
            Agent.BYSTANDER -> "A bystander"
            Agent.ASSASSIN -> "The assassin"
            else -> "The other team's word"
        }
        val then = if (after.stage is Stage.Won) "your team loses!" else if (after.turn == state.turn) "guess again." else "your turn is over."

        fun CodenamesState.shown() = TableView(listOf(card(guesser, words.indexOf(word), bare(0, 0, 2, 2))))

        Scene(state.shown(), "$whose: $then", next = after.shown())
    }

    return scenes.captioned("A word you guess turns out to be one of these.")
}

private fun CodenamesState.guessed(word: String): CodenamesState = checkNotNull(Codenames.onward(copy(stage = Stage.Touched(words.indexOf(word), stage as Stage.Guessing))))

/** The word [at] a place as [seat] sees it, by its color for one who can peek. */
private fun CodenamesState.card(seat: Seat, at: Int, place: PilePlace) = checkNotNull(Codenames.view(this, seat).peeked.pile(Codenames.word(at))).copy(place = place, secret = emptyList())
