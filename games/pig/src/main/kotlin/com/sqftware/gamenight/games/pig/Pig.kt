package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.paragraphs
import kotlin.random.Random

/** Pig: [PushYourLuck] with a die, whose 1 is the bad roll. */
object Pig : PushYourLuck("pig", PieceKind.DIE, hold = "Hold", held = "holds") {
    val twoDiceOption = RuleOption.Switch("pig.twoDice", "Two dice", default = false)

    override val name = "Pig"
    override val options = listOf(targetOption, twoDiceOption)
    override val inPlay = MidGame(10, deal = 1)

    override fun howToPlay(rules: Rules): List<Lesson> {
        val two = rules[twoDiceOption]

        return paragraphs(
            "Be the first to ${rules[targetOption]} points.",
            "On your turn, roll ${if (two) "both dice" else "the die"} as many times as you like. Each roll adds what you roll to your points for the turn.",
            "But if you roll a 1${if (two) " on either die" else ""}, you lose all your points for the turn, and it's the next player's turn." +
                if (two) " Roll two 1s, and you lose your whole score too." else "",
            "Hold before that happens, and your points for the turn are added to your score.",
        )
    }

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
