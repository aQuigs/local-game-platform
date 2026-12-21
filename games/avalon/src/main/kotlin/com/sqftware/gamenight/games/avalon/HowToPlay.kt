package com.sqftware.gamenight.games.avalon

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

/** What there is to say of quests as [quests] go, with what is Avalon's own by [rules] around it. */
internal fun howToPlay(rules: Rules, quests: List<Lesson>): List<Lesson> {
    val cast = Avalon.cast(rules)

    return listOf(
        Lesson(
            "Most of you are good, and the rest are evil. Peek at your card to see who you are. There are five quests. Good wants three to succeed, and evil wants three to fail. " +
                "But if good gets there, evil has one last chance: its Assassin names Merlin.",
            shows = listOf(
                Scene(laid(Deck.REGALIA, Print.QUEST_FAILED, Print.QUEST_SUCCEEDED, Print.QUEST_FAILED, Print.QUEST_FAILED), "Three quests fail: evil wins."),
                Scene(laid(Deck.REGALIA, Print.QUEST_SUCCEEDED, Print.QUEST_FAILED, Print.QUEST_SUCCEEDED, Print.QUEST_SUCCEEDED), "Three quests succeed: good wins, unless the Assassin then finds Merlin."),
            ).captioned(),
        ),
        Lesson("A peek also marks the players that you know something about. Servants and minions have no powers. You can say who you are, or lie, but never show your card.", title = "Who sees whom", shows = whoSeesWhom(cast).captioned()),
        quests.first().copy(shows = listOf(Scene(laid(Deck.REGALIA, Print.QUEST_2), "This quest takes a team of two.", laid(Deck.REGALIA, Print.SHIELD, Print.SHIELD))).captioned()),
    ) + quests.drop(1) + listOfNotNull(
        Lesson(
            "Once three quests have succeeded, everyone sees who is evil. They talk it over out loud, and the Assassin taps a player and then Assassinate. " +
                "So Merlin has to help good without being found out" + if (Print.PERCIVAL in cast) ", and Percival can act like Merlin to protect him." else ".",
            title = "The last chance",
            shows = listOf(Print.MERLIN to "It is Merlin: evil wins.", Print.SERVANT_A to "It is anyone else: good wins.").map { (named, says) -> Scene(laid(Deck.CAMELOT, Print.MERLINS_ASSASSIN), says, laid(Deck.CAMELOT, named)) }.captioned("The Assassin names a player."),
        ),
        Lesson(
            "The player before the first leader starts with the Lady of the Lake. After the second, third and fourth quests, whoever has her taps a player, sees which side they are on, and passes her to them. " +
                "Nobody can be looked at who has had her. Say what you saw, or lie. She is best with seven players or more.",
            title = "The Lady of the Lake",
            shows = listOf(Scene(laid(Deck.REGALIA, Print.LADY_OF_THE_LAKE), "You see a card that says good or evil, but not who they are.", laid(Deck.REGALIA, Print.GOOD, Print.EVIL))).captioned(),
        ).takeIf { rules[Avalon.ladyOption] },
    )
}

/** Each kind of character of a game with this [cast], and all of those whom the rules show them. */
private fun whoSeesWhom(cast: List<Print>): List<Scene> {
    val all = listOf(Print.MERLIN, Print.SERVANT_A, Print.MERLINS_ASSASSIN) + cast + listOf(Print.MINION_A).filter { cast.count { it in Avalon.EVIL } < Avalon.spies(Avalon.players.last) - 1 }
    val (hasMordred, hasOberon) = listOf(Print.MORDRED, Print.OBERON).map { it in cast }

    fun sight(of: Print, says: String) = Scene(laid(Deck.CAMELOT, of), says, laid(Deck.CAMELOT, *all.filter { it != of && it in sees(of) }.toTypedArray()).takeIf { it.piles.single().pieces.isNotEmpty() })

    return listOfNotNull(
        sight(Print.MERLIN, if (hasMordred) "Merlin, who is good, sees who is evil, but for Mordred." else "Merlin, who is good, sees who is evil."),
        sight(Print.PERCIVAL, if (Print.MORGANA in cast) "Percival, who is good, sees Merlin and Morgana, but not which is which." else "Percival, who is good, sees Merlin.").takeIf { Print.PERCIVAL in cast },
        sight(Print.MERLINS_ASSASSIN, "The Assassin and the rest of evil see each other${if (hasOberon) ", but for Oberon" else ""}."),
        sight(Print.OBERON, "Oberon is evil too, but sees nobody, and only Merlin sees him.").takeIf { hasOberon },
        sight(Print.SERVANT_A, "The Loyal Servants of Arthur are good, and see nobody."),
    )
}

private fun laid(deck: Deck, vararg prints: Print): TableView = laid(prints.map(::PrintedCard), deck = deck)
