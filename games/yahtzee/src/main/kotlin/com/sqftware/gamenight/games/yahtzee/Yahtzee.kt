package com.sqftware.gamenight.games.yahtzee

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** What one seat has scored, by the box it is in. Each Yahtzee after the first adds its bonus to the first one's box. */
data class Scored(private val boxes: Map<Box, Int> = emptyMap()) {
    val open: List<Box> get() = Box.entries - boxes.keys
    val upper: Int get() = boxes.filterKeys { it.face != null }.values.sum()
    val bonus: Int get() = if (upper >= ENOUGH) BONUS else 0
    val total: Int get() = boxes.values.sum() + bonus

    /** Whether a Yahtzee has been scored as one. */
    val hasYahtzee: Boolean get() = (this[Box.YAHTZEE] ?: 0) > 0

    /** Whether it is settled if there is a [bonus]. */
    val isUpperDone: Boolean get() = bonus > 0 || open.none { it.face != null }

    operator fun get(box: Box): Int? = boxes[box]

    fun adding(points: Int, box: Box) = Scored(boxes + (box to (boxes[box] ?: 0) + points))

    companion object {
        /** In the upper half, for the [BONUS]: what three of each number come to. */
        const val ENOUGH = 63
        const val BONUS = 35
    }
}

data class YahtzeeState(
    val scored: Map<Seat, Scored>,
    val turn: Seat,
    /** Feeds each roll and moves on with every use, so a replay rolls the same dice. */
    val seed: Long,
    val dice: List<Die>,
    /** How often each die has been rolled in this game. */
    val rolls: List<Int>,
    val extras: Boolean,
    val said: Notice,
    /** In this turn. */
    val rollsLeft: Int = Yahtzee.ROLLS,
) {
    val isRolled: Boolean get() = rollsLeft < Yahtzee.ROLLS
}

/**
 * Yahtzee: in turn, each seat rolls five dice up to three times, keeping any it likes, and scores them in one of its boxes,
 * each of which is used once. The highest total once every box is used wins.
 */
object Yahtzee : Game<YahtzeeState> {
    val extrasOption = RuleOption.Switch("yahtzee.extras", "Bonus for extra Yahtzees", default = true)

    override val name = "Yahtzee"
    override val players = 1..6
    override val options = listOf(extrasOption)
    override val inPlay get() = recorded
    override val category = GameCategory.DICE
    override val hasHands = false

    // The sheet is read and written on the right way up, by whoever's turn it is
    override val isPassedAround = true

    val dice = PileId("dice")

    internal const val ROLLS = 3
    private const val EXTRA = 100
    private val positions = List(5) { it }

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Have the most points once everyone has filled their column of the score sheet. You can also play alone, for the best total you can get.",
        "On your turn, roll the five dice. Tap any you want to keep, then roll the rest again, up to three rolls in all.",
        "Then choose a line of the sheet to score your dice on. You use each line once, so when nothing fits, you have to take a 0 somewhere.",
        "Ones to Sixes score the total of that number alone. Get ${Scored.ENOUGH} or more from those six lines, such as three of each, and you get a bonus of ${Scored.BONUS}.",
        "3 of a kind, 4 of a kind and Chance score the total of all five dice. Chance takes any dice at all.",
        "A full house, three of one number and two of another, scores 25. A small straight, four numbers in a row, scores 30. A large straight, five in a row, scores 40.",
        "A Yahtzee, five of a kind, scores ${Box.YAHTZEE_POINTS}.",
        ("Each Yahtzee after one you scored ${Box.YAHTZEE_POINTS} for gets a bonus of $EXTRA. Once your Yahtzee line is used, another has to go on the line for its number. " +
            "If that is used too, it counts as anything you like on the lines below, such as a large straight.").takeIf { rules[extrasOption] },
    )

    override fun start(players: Int, rules: Rules, seed: Long): YahtzeeState {
        val random = Random(seed)
        val first = seats(players).random(random)
        val unrolled = positions.map { Die(Die.faces.first) }
        val said = if (players == 1) Notice("Roll the dice") else Notice("rolls first", first)

        return YahtzeeState(seats(players).associateWith { Scored() }, first, random.nextLong(), unrolled, positions.map { 0 }, rules[extrasOption], said)
    }

    override fun choices(state: YahtzeeState, seat: Seat): List<Choice<YahtzeeState>> {
        fun roll(keepable: List<Int>) = Move.Roll(dice, keepable).then { state.rolled(it.kept) }

        return when {
            seat != state.turn -> emptyList()
            !state.isRolled -> listOf(roll(keepable = emptyList()))
            state.rollsLeft > 0 -> listOf(roll(keepable = positions)) + state.scorings()
            else -> state.scorings()
        }
    }

    override fun premoves(state: YahtzeeState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(Move.Roll(dice)))

    override fun outcome(state: YahtzeeState): Outcome? =
        if (state.scored.values.any { it.open.isNotEmpty() }) null else placedByHighest(state.scored.size) { state.scored.getValue(it).total }

    override val stats: Stats<YahtzeeState> = Stats(
        count("Rolls") { seat -> moveOf(seat) is Move.Roll },
        most("Best turn") { seat -> if (moveOf(seat) is Move.Score) added { it.scored.getValue(seat).total } else null },
        count("Zeros taken") { seat -> (moveOf(seat) as? Move.Score)?.points == 0 },
        count("Yahtzees") { seat -> moveOf(seat) is Move.Score && before.isYahtzee },
        rounds = Rounds("round", points = { state -> state.scored.entries.associate { (seat, scored) -> setOf(seat) to scored.total } }) {
            move is Move.Score && after.scored.values.distinctBy { it.open.size }.size == 1
        },
    )

    override fun view(state: YahtzeeState, seat: Seat): TableView {
        // Until a turn's first roll, the last turn's dice still lie there
        val faded = if (state.isRolled) emptySet() else positions.toSet()
        val pile = PileView(dice, "", PileLayout.ROW, state.dice, kind = PieceKind.DIE, faded = faded, rolls = state.rolls)

        return TableView(listOf(pile), outcome(state)?.lastWord(with = "${state.scored.values.first().total} points") ?: state.said, sheet = state.sheet())
    }

    private fun YahtzeeState.sheet(): Sheet {
        fun line(label: String, sum: Boolean = false, mark: Scored.() -> Any?) = SheetLine(label, scored.values.map { it.mark()?.toString().orEmpty() }, sum)

        val (upper, lower) = Box.entries.partition { it.face != null }.toList().map { half -> half.map { box -> line(box.label) { get(box) } } }
        val bonus = line("Bonus", sum = true) { if (isUpperDone) this.bonus else "${this.upper}/${Scored.ENOUGH}" }

        return Sheet(upper + bonus + lower + line("Total", sum = true) { total })
    }

    private val YahtzeeState.isYahtzee get() = dice.distinct().size == 1

    /** Whether the dice are a Yahtzee as good as any house or straight, there being no box left for it as one. */
    private val YahtzeeState.isJoker get() = extras && isYahtzee && Box.YAHTZEE !in scored.getValue(turn).open

    /** What the dice may be scored as. A joker goes in its own number's box, or else the lower half, or else anywhere. */
    private fun YahtzeeState.scorings(): List<Choice<YahtzeeState>> {
        val open = scored.getValue(turn).open
        val boxes = if (isJoker) open.filter { it.face == dice.first().face }.ifEmpty { open.filter { it.face == null } }.ifEmpty { open } else open

        return boxes.map { box -> Move.Score(box.label, box.points(dice, isJoker)).then { scoring(box, it.points) } }
    }

    private fun YahtzeeState.rolled(kept: List<Int>): YahtzeeState {
        val random = Random(seed)
        val left = rollsLeft - 1

        return copy(
            seed = random.nextLong(),
            dice = dice.mapIndexed { position, die -> if (position in kept) die else Die(Die.faces.random(random)) },
            rolls = rolls.mapIndexed { position, times -> if (position in kept) times else times + 1 },
            rollsLeft = left,
            said = Notice("has ${listOf("no rolls", "one roll", "two rolls")[left]} left", turn),
        )
    }

    private fun YahtzeeState.scoring(box: Box, points: Int): YahtzeeState {
        val before = scored.getValue(turn)
        val extra = extras && isYahtzee && before.hasYahtzee
        val after = before.adding(points, box).let { if (extra) it.adding(EXTRA, Box.YAHTZEE) else it }
        val said = "scores $points on ${box.label}${if (extra) ", and $EXTRA for another Yahtzee" else ""}"

        return copy(scored = scored + (turn to after), turn = Seat((turn.index + 1) % scored.size), rollsLeft = ROLLS, said = Notice(said, turn))
    }
}
