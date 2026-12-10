package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Pig as LittlePig
import com.sqftware.gamenight.table.PigPose
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import kotlin.random.Random

/** How many times in a thousand or so a pig comes to lie in each pose, as real ones have been counted to. */
private val ODDS = mapOf(PigPose.DOT to 349, PigPose.PLAIN to 302, PigPose.RAZORBACK to 224, PigPose.TROTTER to 88, PigPose.SNOUTER to 30, PigPose.JOWLER to 6)

/** One roll in so many has the pigs touch. */
private const val TOUCHING = 100

/** Pass the Pigs: [PushYourLuck] with two little pigs, which score for how they land. */
object PassThePigs : PushYourLuck("passThePigs", PieceKind.PIG, hold = "Pass the pigs", held = "passes the pigs") {
    val touchingOption = RuleOption.Switch("passThePigs.touching", "Lose your score if the pigs touch", default = true)

    override val name = "Pass the Pigs"
    override val options = listOf(targetOption, touchingOption)

    override fun howToPlay(rules: Rules): List<String> = listOfNotNull(
        "Be the first to ${rules[targetOption]} points.",
        "On your turn, roll the two pigs as many times as you like. Each roll adds points for how they land.",
        "A pig on its back is a Razorback, for 5. On its feet, it's a Trotter, for 5. On its snout and front feet, it's a Snouter, for 10. On its snout, an ear and a foot, it's a Leaning Jowler, for 15.",
        "A pig on its side adds nothing. Two pigs in the same pose score double: 20 for two Razorbacks or Trotters, 40 for two Snouters, and 60 for two Leaning Jowlers.",
        "Both pigs on the same side are a Sider, for 1. But if one shows its dot and the other doesn't, you pig out: you lose all your points for the turn, and pass the pigs.",
        "If the pigs touch, you're makin' bacon: you lose your whole score.".takeIf { rules[touchingOption] },
        "Pass the pigs before that happens, and your points for the turn are added to your score.",
    )

    override fun unrolled(rules: Rules): List<Piece> = pigs(listOf(PigPose.TROTTER, PigPose.TROTTER))

    override fun roll(rules: Rules, random: Random): List<Piece> {
        val poses = List(2) { pose(random) }

        return pigs(poses, isTouching = rules[touchingOption] && random.nextInt(TOUCHING) == 0)
    }

    override fun count(dice: List<Piece>): Roll {
        val pigs = dice.map { it as LittlePig }
        val (one, other) = pigs.map { it.pose }
        val posed = listOf(one, other).filter { it.points > 0 }
        val points = posed.sumOf { it.points } * if (one == other) 2 else 1

        return when {
            pigs.any { it.isTouching } -> Roll.LosesAll("is makin' bacon")
            posed.isEmpty() && one != other -> Roll.LosesTurn("pigs out")
            posed.isEmpty() -> Roll.Scores(1, "rolls a Sider, for 1")
            one == other -> Roll.Scores(points, "rolls a Double ${one.word}, for $points")
            else -> Roll.Scores(points, "rolls ${posed.joinToString(" and ") { "a ${it.word}" }}, for $points")
        }
    }

    internal fun pigs(poses: List<PigPose>, isTouching: Boolean = false) = poses.mapIndexed { index, pose -> LittlePig(pose, isTurned = index == 1, isTouching = isTouching) }

    private fun pose(random: Random): PigPose {
        var left = random.nextInt(ODDS.values.sum())

        return ODDS.entries.first { (_, odds) -> (left < odds).also { left -= odds } }.key
    }

    /** By itself. */
    private val PigPose.points get() = when (this) {
        PigPose.DOT, PigPose.PLAIN -> 0
        PigPose.RAZORBACK, PigPose.TROTTER -> 5
        PigPose.SNOUTER -> 10
        PigPose.JOWLER -> 15
    }
}
