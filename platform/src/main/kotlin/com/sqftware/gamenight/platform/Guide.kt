package com.sqftware.gamenight.platform

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Several times what any game has to say, and little enough to scroll through
private const val MOST_ENTRIES = 20
private const val LONGEST_PARAGRAPH = 1_000
private const val LONGEST_LABEL = 80

/** How a game is played at one table, for its players to read: [howToPlay] a paragraph at a time, and its house rules in the game's order. */
@Serializable
data class Guide(val howToPlay: List<String> = emptyList(), val rules: List<HouseRule> = emptyList()) {
    /** As it is at the table of a host whose app does not say. */
    val isEmpty get() = howToPlay.isEmpty() && rules.isEmpty()
}

/** A house rule as a table plays it, in words. */
@Serializable
sealed interface HouseRule {
    val label: String

    /** A rule that is on or off, which a screen says in its player's language. */
    @Serializable
    @SerialName("switch")
    data class Switch(override val label: String, val on: Boolean) : HouseRule

    @Serializable
    @SerialName("pick")
    data class Pick(override val label: String, val choice: String) : HouseRule
}

/** How this game is played at a table with these [rules]. */
fun Game<*, *, *>.guide(rules: Rules) = Guide(
    howToPlay(rules),
    options.map { option ->
        when (val choice = rules[option]) {
            is Boolean -> HouseRule.Switch(option.label, choice)
            else -> HouseRule.Pick(option.label, choice.toString())
        }
    },
)

/** A guide sent by another device, made fit for a screen. */
internal fun Guide.shown() = Guide(
    howToPlay.take(MOST_ENTRIES).map { it.shown(LONGEST_PARAGRAPH) },
    rules.take(MOST_ENTRIES).map { rule ->
        when (rule) {
            is HouseRule.Switch -> rule.copy(label = rule.label.shown(LONGEST_LABEL))
            is HouseRule.Pick -> HouseRule.Pick(rule.label.shown(LONGEST_LABEL), rule.choice.shown())
        }
    },
)
