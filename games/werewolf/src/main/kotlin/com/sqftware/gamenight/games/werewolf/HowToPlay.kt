package com.sqftware.gamenight.games.werewolf

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "By night, the werewolves among you kill. By day, the village votes out whoever it thinks is a werewolf. " +
            "The village wins once no werewolves are left, and the werewolves once they're half of those alive.",
    ),
    Lesson(
        "There's one werewolf among you, or two from 7 players, or three from 12, and one more for every 5 players after that. The rest are villagers, and two of those are the seer and the doctor. Peek at your card to see what you are. The werewolves see who the others are, too." +
            if (rules[Werewolf.hunter] || rules[Werewolf.witch]) " The hunter and the witch only play if there are enough of you for two plain villagers." else "",
        title = "Your card",
    ),
    Lesson(
        "At night, everyone picks a player, so that nobody can tell who does what. Tap one, and tap another to change it. The werewolves can peek again to see whom the others picked, and agree." +
            if (rules[Werewolf.witch]) {
                " With a witch, everyone then says whether to heal and picks again, but only the witch's answers count. The witch sees who was attacked, and can heal them. Whoever the witch picks is poisoned, unless it's the witch. Each works once a game."
            } else {
                ""
            },
        title = "The night",
        shows = roles(rules),
    ),
    Lesson(
        "In the morning, everyone peeks again, so that nobody can tell who has something to see. Then talk about who the werewolves are. You can say anything, and lie. " +
            "Tap a player to accuse them. Once two of you accuse the same one, everyone votes. They're out if more than half of you say yes, and night falls. If not, they're safe until tomorrow. You can vote to sleep, too.",
        title = "The day",
    ),
    Lesson("If you die, your card is turned up, and you can peek at everyone's. Don't tell!"),
)

/** At a table large enough for every role. */
private fun roles(rules: Rules) =
    Werewolf.roles(Werewolf.players.last, rules).distinct().map { Scene(laid(listOf(PrintedCard(it)), deck = Deck.VILLAGE), it.told) }.captioned()

private val Print.told: String get() = when (this) {
    Print.WEREWOLF -> "A werewolf picks whom to kill, together with any other werewolves."
    Print.SEER -> "The seer picks someone, and sees in the morning whether that player is a werewolf."
    Print.DOCTOR -> "The doctor picks someone to save."
    Print.HUNTER -> "The hunter picks anyone. A hunter who dies takes someone along."
    Print.WITCH -> "The witch can heal once and poison once."
    else -> "A villager picks anyone."
}
