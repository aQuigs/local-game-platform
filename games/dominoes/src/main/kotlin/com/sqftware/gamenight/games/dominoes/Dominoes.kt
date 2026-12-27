package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dots
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.handsWon
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum

/** The Draw game, or without drawing Block, where only the end of a hand scores. */
object Dominoes : DrawGame() {
    val drawOption = RuleOption.Switch("dominoes.draw", "Draw when you can't play", default = true)
    override val anywayOption = RuleOption.Switch("dominoes.drawAnyway", "Draw even when you can play", default = false, onlyWith = { it[drawOption] })
    val spinnerOption = RuleOption.Switch("dominoes.spinner", "Spinner", default = false)
    override val targetOption = RuleOption.Pick("dominoes.target", "Points that win the game", choices = listOf(50, 100, 200), default = 100)

    override val name = "Dominoes"
    override val overview = "Match the dots end to end and be the first to run out of tiles. If you can't go, you draw until you can."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val options = listOf(drawOption, anywayOption, spinnerOption, targetOption, showMoves)
    override val inPlay get() = recordedDominoes
    override val glimpse = MidGame(12)

    override fun handOf(players: Int) = if (players == 4) 6 else 7

    override fun spins(rules: Rules) = rules[spinnerOption]

    // Two, so that nobody can work out what the others hold
    override fun leftLying(rules: Rules) = 2.takeIf { rules[drawOption] }

    override fun pointsFor(others: Int, own: Int) = others - own

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override val stats: Stats<DominoesState> = Stats(
        handsWon(DominoesState::scores),
        mostScored("Best hand", scores = DominoesState::scores),
        drawsFrom(boneyard, "Tiles drawn"),
        count("Passes") { seat -> moveOf(seat) == pass },
        sum("Dots left over") { seat -> if (isHandOver) after.hands.getValue(seat).dots else 0 },
        rounds = Rounds("hand", points = DominoesState::scores) { isHandOver },
    )
}
