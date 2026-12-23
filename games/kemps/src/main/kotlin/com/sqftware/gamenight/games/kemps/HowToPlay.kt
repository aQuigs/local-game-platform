package com.sqftware.gamenight.games.kemps

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.kemps.Kemps.wordOption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Get four of a kind, and tell your partner in secret, before the others notice."),
    Lesson(
        "Before each hand, only you and your partner can read what you write to each other. Agree on a signal that means “I have four of a kind”. " +
            "Everyone sees the backs of your cards move as you lift them, move them about or close the fan, so any of that can be a signal. If you're in the same room, so can a wink.",
        title = "The signal",
        shows = signals(),
    ),
    Lesson(
        "There are no turns. Take any card from the middle, then put one of yours in its place. You can also take several and then put as many back. When you want none of the four, press Pass. Once everyone has passed, four new cards take their place.",
        title = "Trading cards",
    ),
    Lesson(
        "When you see your partner's signal, press Kemps! If they have four of a kind, every other team gets a letter. If they don't, your team does. You can't call your own.",
        title = "Kemps!",
        shows = calls(),
    ),
    Lesson(
        "If you think an opponent has four of a kind, press Stop Kemps! All your opponents show their cards. Any team with four of a kind gets a letter. If nobody has it, your team does.",
        title = "Stop Kemps!",
    ),
    Lesson("If every card has been in the middle and nobody has called, no team gets a letter. The first team to spell ${"KEMPS".take(rules[wordOption])} loses, and the team with the fewest letters wins.", title = "Letters"),
)

private fun signals(): Illustration = listOf(PileLayout.SPREAD to "Fan open", PileLayout.FAN to "Fan closed").map { (layout, caption) ->
    Scene(laid(List(Kemps.HAND) { null }, layout), caption)
}.captioned("What the others see of your hand:")

private fun calls(): Illustration = listOf("9S 9C 9D 9H", "9S 9C 9D KH").map { hand ->
    val held = cards(hand)
    val isRight = Kemps.fourIn(held) != null

    Scene(laid(held), if (isRight) "Four of a kind" else "Only three of a kind", isAllowed = isRight)
}.captioned("What your partner has when you call:")
