package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sideOf
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross

/** What the open ends have to be a multiple of to score. */
private const val FIVE = 5

/** All Fives, to many in the US the standard game of dominoes: the first double is a spinner, and a tile that leaves the open ends at a multiple of five scores that at once. */
object AllFives : DrawGame() {
    override val anywayOption = RuleOption.Switch("allfives.drawAnyway", "Draw even when you can play", default = false)
    override val targetOption = RuleOption.Pick("allfives.target", "Points that win the game", choices = listOf(100, 150, 200, 250), default = 150)

    override val name = "All Fives"
    override val overview = "Dominoes where you score as you play, whenever the open ends of the line add up to a multiple of five."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val options = listOf(anywayOption, targetOption, showMoves)
    override val inPlay = MidGame(12)

    override fun teams(players: Int, rules: Rules) = if (players == 4) teamsAcross(2, each = 2) else null

    override fun handOf(players: Int) = if (players == 4) 5 else 7

    override fun spins(rules: Rules) = true

    override fun leftLying(rules: Rules) = 0

    override val winnerLeads = true

    public override fun pointsFor(line: DominoLine) = line.open.takeIf { it % FIVE == 0 } ?: 0

    override fun pointsFor(others: Int, own: Int) = (others + FIVE / 2) / FIVE * FIVE

    override fun factsOf(line: DominoLine) = if (line.first == null) emptyList() else listOf(Fact("Open ends", "${line.open}"))

    override fun howToPlay(rules: Rules): List<Lesson> = allFives(rules)

    override val stats: Stats<DominoesState> = Stats(
        count("Hands won") { seat -> isHandOver && after.winner in after.scores.sideOf(seat) },
        most("Best tile") { seat -> pointsBy(seat).takeIf { it > 0 } },
        sum("Points for the ends") { seat -> pointsBy(seat) },
        drawsFrom(boneyard, "Tiles drawn"),
        count("Passes") { seat -> moveOf(seat) == pass },
        rounds = Rounds("hand", points = DominoesState::scores) { isHandOver },
    )

    private fun Change<DominoesState>.pointsBy(seat: Seat) = if (moveOf(seat) is Move.Play) pointsFor(after.line) else 0
}
