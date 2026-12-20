package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Pig as LittlePig
import com.sqftware.gamenight.table.PigPose
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.paragraphs
import kotlin.random.Random

/** Each pose as many times as a real pig has been counted to land in it, in a thousand rolls or so. */
private val LANDINGS = mapOf(PigPose.DOT to 349, PigPose.PLAIN to 302, PigPose.RAZORBACK to 224, PigPose.TROTTER to 88, PigPose.SNOUTER to 30, PigPose.JOWLER to 6)
    .flatMap { (pose, times) -> List(times) { pose } }

/** One roll in so many has the pigs touch. */
private const val TOUCHING = 100

/** Pass the Pigs: [PushYourLuck] with two little pigs, which score for how they land. */
object PassThePigs : PushYourLuck("passThePigs", PieceKind.PIG, hold = "Pass", held = "passes the pigs") {
    val touchingOption = RuleOption.Switch("passThePigs.touching", "Lose your score if the pigs touch", default = true)

    override val name = "Pass the Pigs"
    override val options = listOf(targetOption, touchingOption)
    override val inPlay = MidGame(25, deal = 1)

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Be the first to ${rules[targetOption]} points.",
        "On your turn, roll the two pigs as many times as you like. Each roll adds points for how they land.",
        "Two pigs in different poses score for both, and one on its side adds nothing.",
        "Both pigs on the same side are a Sider, for 1. But if one shows its dot and the other doesn't, you pig out: you lose all your points for the turn, and pass the pigs.",
        "If the pigs touch, you're makin' bacon: you lose your whole score.".takeIf { rules[touchingOption] },
        "Pass the pigs before that happens, and your points for the turn are added to your score.",
    )

    override fun worths(rules: Rules): List<Worth> = buildList {
        add(worth("Sider", "1", PigPose.DOT, PigPose.DOT))
        PigPose.entries.filter { it.points > 0 }.mapTo(this) { worth(it.word, "${it.points}, two for ${points(it, it)}", it) }
        add(worth("Pig out", "Lose the turn", PigPose.DOT, PigPose.PLAIN))
        if (rules[touchingOption]) add(worth("Makin' bacon", "Lose it all", PigPose.DOT, PigPose.TROTTER, isTouching = true))
    }

    private fun worth(name: String, worth: String, vararg poses: PigPose, isTouching: Boolean = false) = Worth(name, worth, PieceKind.PIG, pigs(poses.asList(), isTouching))

    override fun unrolled(rules: Rules): List<Piece> = pigs(listOf(PigPose.TROTTER, PigPose.TROTTER))

    override fun roll(rules: Rules, random: Random): List<Piece> =
        pigs(List(2) { LANDINGS.random(random) }, isTouching = rules[touchingOption] && random.nextInt(TOUCHING) == 0)

    override fun count(dice: List<Piece>): Roll {
        val pigs = dice.map { it as LittlePig }
        val (one, other) = pigs.map { it.pose }
        val posed = listOf(one, other).filter { it.points > 0 }
        val points = points(one, other)

        return when {
            pigs.any { it.isTouching } -> Roll.LosesAll("is makin' bacon")
            posed.isEmpty() && one != other -> Roll.LosesTurn("pigs out")
            posed.isEmpty() -> Roll.Scores(1, "rolls a Sider, for 1")
            one == other -> Roll.Scores(points, "rolls a Double ${one.word}, for $points")
            else -> Roll.Scores(points, "rolls ${posed.joinToString(" and ") { "a ${it.word}" }}, for $points")
        }
    }

    internal fun pigs(poses: List<PigPose>, isTouching: Boolean = false) = poses.mapIndexed { index, pose -> LittlePig(pose, isTurned = index == 1, isTouching = isTouching) }

    private fun points(one: PigPose, other: PigPose) = (one.points + other.points) * if (one == other) 2 else 1

    /** By itself. */
    private val PigPose.points get() = when (this) {
        PigPose.DOT, PigPose.PLAIN -> 0
        PigPose.RAZORBACK, PigPose.TROTTER -> 5
        PigPose.SNOUTER -> 10
        PigPose.JOWLER -> 15
    }
}
