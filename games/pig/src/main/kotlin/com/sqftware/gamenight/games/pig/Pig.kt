package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Traits
import kotlin.random.Random

/** Pig: [PushYourLuck] with a die, whose 1 is the bad roll. */
object Pig : PushYourLuck("pig", PieceKind.DIE, hold = "Hold", held = "holds") {
    val twoDiceOption = RuleOption.Switch("pig.twoDice", "Two dice", default = false)

    override val name = "Pig"
    override val overview = "Roll one die as often as you like and add it all up. But roll a 1, and you lose everything from that turn."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val options = listOf(targetOption, twoDiceOption)
    override val inPlay = MidGame(10, deal = 1)

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun unrolled(rules: Rules): List<Piece> = dice(rules) { Die.faces.last }

    override fun roll(rules: Rules, random: Random): List<Piece> = dice(rules) { Die.faces.random(random) }

    override fun count(dice: List<Piece>): Roll {
        val faces = dice.map { (it as Die).face }

        return when (faces.count { it == 1 }) {
            0 -> Roll.Scores(faces.sum(), "rolls ${if (faces.size == 1) "a " else ""}${faces.joinToString(" and ")}")
            1 -> Roll.LosesTurn("rolls a 1")
            else -> Roll.LosesAll("rolls two 1s")
        }
    }

    private fun dice(rules: Rules, face: () -> Int) = List(if (rules[twoDiceOption]) 2 else 1) { Die(face()) }
}
