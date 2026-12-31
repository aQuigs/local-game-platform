package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.LONGEST_NOTE
import com.sqftware.gamenight.table.LONGEST_PARAGRAPH
import com.sqftware.gamenight.table.MOST_NOTES
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.offered
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Several times what any game has to say, and little enough to scroll through
internal const val MOST_ENTRIES = 60
internal const val LONGEST_LABEL = 80
private const val MOST_PIECES = 6

/**
 * How a game is played at one table, for its players to read, all of it in words. Its host can be asked for an [Example] of its table, with pictures, where it [hasExample].
 * Its [notes] are on the backs of its cards, each by the name of its [Print], as an app that does not know one is to read the rest.
 */
@Serializable
data class Guide(val howToPlay: List<String> = emptyList(), val rules: List<HouseRule> = emptyList(), val worths: List<Worth> = emptyList(), val hasExample: Boolean = false, val notes: Map<String, List<String>> = emptyMap()) {
    /** As it is at the table of a host whose app does not say. */
    val isEmpty get() = howToPlay.isEmpty() && rules.isEmpty()

    /** What the game is all for, which its first paragraph says. */
    val goal get() = howToPlay.firstOrNull()
}

@Serializable
sealed interface HouseRule {
    val label: String

    @Serializable
    @SerialName("switch")
    data class Switch(override val label: String, val on: Boolean) : HouseRule

    @Serializable
    @SerialName("pick")
    data class Pick(override val label: String, val choice: String) : HouseRule
}

fun Game<*>.guide(rules: Rules) = Guide(
    // The first is also shown by itself, where nothing shows it
    howToPlay(rules).mapIndexed { index, lesson -> if (index == 0) lesson.says else lesson.told },
    offered(rules).map { it.chosenIn(rules) },
    worths(rules),
    hasExample = true,
    notes(rules).mapKeys { (print, _) -> print.name },
)

internal fun RuleOption<*>.chosenIn(rules: Rules): HouseRule = when (this) {
    is RuleOption.Switch -> HouseRule.Switch(label, rules[this])
    is RuleOption.Pick -> HouseRule.Pick(label, said(rules[this]))
}

/** A guide sent by another device, made fit for a screen. */
internal fun Guide.shown() = Guide(
    howToPlay.take(MOST_ENTRIES).map { it.shown(LONGEST_PARAGRAPH) },
    rules.shown(),
    worths.take(MOST_ENTRIES).map { it.copy(name = it.name.shown(LONGEST_LABEL), worth = it.worth.shown(LONGEST_LABEL), pieces = it.pieces.take(MOST_PIECES)) },
    hasExample,
    notes.entries.take(MOST_ENTRIES).associate { (print, said) -> print to said.take(MOST_NOTES).map { it.shown(LONGEST_NOTE) } },
)

/** House rules sent by another device, made fit for a screen. */
internal fun List<HouseRule>.shown() = take(MOST_ENTRIES).map { rule ->
    when (rule) {
        is HouseRule.Switch -> rule.copy(label = rule.label.shown(LONGEST_LABEL))
        is HouseRule.Pick -> HouseRule.Pick(rule.label.shown(LONGEST_LABEL), rule.choice.shown())
    }
}
