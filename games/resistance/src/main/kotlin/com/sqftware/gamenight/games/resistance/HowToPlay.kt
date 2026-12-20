package com.sqftware.gamenight.games.resistance

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.seats

internal val howToPlay = listOf(
    Lesson(
        "Most of you are in the Resistance, and the rest are spies. Peek at your card to see which you are. The spies see who the other spies are, too. " +
            "There are five missions. The Resistance wins if three succeed, and the spies win if three fail.",
    ),
    Lesson(
        "The leader picks a team for the mission: the number on it says how many. Tap players to add them or take them off, yourself included. Talk about it first. You can say anything, and lie.",
        title = "The team",
    ),
    Lesson(
        "Then everyone votes on the team. If more than half approve, it goes. If not, the next player leads, and picks another. If five teams in a row are turned down, the spies win.",
        title = "The vote",
        shows = votes,
    ),
    Lesson(
        "Everyone on the team peeks and plays a card in secret. The Resistance has to play Success. A spy can play Fail. " +
            "The cards are shuffled and turned up. One Fail, and the mission fails. With seven players or more, it takes two on the fourth mission. " +
            "The table keeps count: at the top, how many Fails each mission had, and under each name, which missions they were on.",
        title = "The mission",
        shows = missions,
    ),
)

private val dealt get() = Resistance.start(5, Rules.DEFAULT, seed = 1)

private val votes: Illustration get() = Illustration(
    listOf(3, 2).map { ayes ->
        val voted = seats(5).associateWith { it.index < ayes }
        val next = Resistance.onward(dealt.copy(stage = Stage.Voting, votes = voted))

        Scene(laid(voted.values.map { PrintedCard(if (it) Print.APPROVE else Print.REJECT) }, deck = Deck.TABLEAU), "${if (ayes == 3) "Three" else "Two"} of five approve: the team ${if (next?.stage is Stage.OnMission) "goes" else "is turned down"}.")
    },
    "Of five players, three approve and two reject: the team goes. Two approve and three reject: the team is turned down.",
)

private val missions: Illustration get() = Illustration(
    listOf(listOf(Print.SUCCESS, Print.SUCCESS), listOf(Print.SUCCESS, Print.FAIL)).map { cards ->
        val next = checkNotNull(Resistance.onward(dealt.copy(stage = Stage.Turning(cards.size), cards = cards)))

        Scene(laid(cards.map(::PrintedCard), deck = Deck.MISSION), "The mission ${if (next.results.single().isSuccess) "succeeds" else "fails"}.")
    },
    "Two cards that both say Success: the mission succeeds. One that says Success and one that says Fail: the mission fails.",
)
