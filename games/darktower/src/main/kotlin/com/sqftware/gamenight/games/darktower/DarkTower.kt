package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import kotlin.random.Random
import kotlin.random.nextInt
import kotlin.time.Duration

/** What the tower draws everything by: 0 to 15. */
internal fun Random.roll(): Int = nextInt(16)

/** Dark Tower: each player leads a band through three foreign kingdoms for their keys, and home again to take the tower that tells them what they meet. */
object DarkTower : Game<DarkTowerState> {
    /** The level at which all begin with everything but enough warriors. */
    internal const val SHORT = 4

    /** How many Brigands may hold the tower at each level but the third, which is as the first or the second. */
    private val garrisons = mapOf(1 to 17..32, 2 to 33..64, SHORT to 16..16)

    val level = RuleOption.Pick("darktower.level", "Level", choices = listOf(1, 2, 3, SHORT), default = 1)
    val pegasus = RuleOption.Pick("darktower.pegasus", "Pegasus mode", choices = PegasusMode.entries.indices.toList(), default = 0, words = PegasusMode.entries.associate { it.ordinal to it.word })
    val isFast = RuleOption.Switch("darktower.fast", "Faster tower", default = false)

    override val name = "Dark Tower"
    override val players = 1..4
    override val options = listOf(level, pegasus, isFast)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50)
    override val hasHands = true
    // The tower is turned to face whoever's turn it is, as one phone is handed to them
    override val isPeeked = false
    override val wire = 123

    override fun howToPlay(rules: Rules) = paragraphs(
        if (rules[level] == SHORT) "You're home with all three keys, and a Scout, a Healer, a Beast and a Sword. Be the first to solve the Riddle of the Keys and defeat the 16 Brigands in the Dark Tower."
        else "Travel through the three foreign kingdoms, to your right, and find a key in each: Brass, then Silver, then Gold. Then be the first to get home, solve the Riddle of the Keys and defeat the Brigands in the Dark Tower, ${garrisons[rules[level]]?.run { "$first to $last" } ?: "17 to 64"} of them.",
        "On your turn, step to a space that touches yours, or stay, and press the key that names it." +
            (if (rules.pegasusMode.isKept) " Or fly with Pegasus, who is always yours," else " Or fly once with Pegasus, if you've found it,") +
            " anywhere in the kingdom you're in${if (rules.pegasusMode.isOverFrontiers) ", or to a building in the next once you have this one's key" else ""}." +
            " The tower shows what happens." + if (rules[isFast]) " It's quick about it." else "",
        "Each turn your band eats one food for every 15 warriors. Without enough, a warrior dies. A warrior carries 6 gold, and a Beast 50 more.",
        "Move: you may be safe, or meet Brigands, plague or the Dragon, or get lost and go back. A Healer cures plague, a Scout finds the way and gives you another turn, and a Sword slays the Dragon and wins its hoard. If the Dragon robs you, you put it on a space that nobody can enter until it attacks again.",
        "Tomb and Ruin: fight Brigands for treasure, unless you find it with no fight, or find nothing. There's always gold, and maybe the key of that kingdom, a Sword, Pegasus, or the Wizard, who robs another player for you.",
        "In a battle you win a round and halve the Brigands, or lose it and a warrior. More warriors win more often. Retreat costs a warrior, and the battle ends by itself when you have two or fewer.",
        "Bazaar: buy one kind of thing, if you like. Haggling may bring the price down or close the Bazaar, and asking for more than you can pay for closes it.",
        "Sanctuary and Citadel: you get warriors, gold or food if you're nearly out. At your own Citadel with all three keys, up to 24 warriors are doubled, but not twice in a row.",
        "Frontier: it takes you to the next kingdom once you have the key of the one you're in. You can't go back.",
        "Dark Tower: say which key goes first and which second. If you're wrong, your turn is over, so keep the answer to yourself.",
        "Alone, you fight on to the last warrior, and lose when that one dies.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): DarkTowerState = with(Random(seed)) {
        val garrison = garrisons[rules[level]] ?: garrisons.getValue(nextInt(1..2))

        DarkTowerState(
            rules, players, nextLong(), first = seats(players).random(this), brigands = garrison.random(this),
            riddle = if (rules[level] == SHORT) listOf(Key.GOLD, Key.SILVER) else generateSequence { Key.entries[roll() % 3] }.distinct().take(2).toList(),
        )
    }

    override fun choices(state: DarkTowerState, seat: Seat): List<Choice<DarkTowerState>> = state.choices(seat)

    /** A pawn or the Dragon stands taller than the ring of the empty space it is put on, which only the host's view makes room for. */
    override fun showsAtOnce(move: Move, view: TableView) = false

    /** Nobody while the tower plays its theme, or it would be heard with the call to the first turn. */
    override fun waitingOn(state: DarkTowerState, able: Set<Seat>) = when {
        state.phase !is Phase.Showing -> able
        state.now.tower.tune == TowerTune.THEME -> emptySet()
        else -> setOf(state.turn)
    }

    override fun onward(state: DarkTowerState): DarkTowerState? = if (state.phase is Phase.Showing && timer(state) == null) state.goingOn() else null

    override fun pause(state: DarkTowerState): Duration = state.now.lasts

    /** A battle goes on unless its player stops it, who could do nothing while it did so by itself. Its time runs on once they have, or they would see the same for as long again. */
    override fun timer(state: DarkTowerState): Duration? = if (state.canRetreat || state.battle?.isRetreating == true) state.now.lasts else null

    override fun showsTimer(state: DarkTowerState) = false

    override fun timeUp(state: DarkTowerState): DarkTowerState = state.goingOn()

    override fun view(state: DarkTowerState, seat: Seat): TableView = state.seenBy(seat)

    override fun outcome(state: DarkTowerState): Outcome? = state.outcome

    override val stats: Stats<DarkTowerState> = Stats(
        times("Battles won") { it.battleWon != null },
        times("Treasures found") { it.isTreasure },
        sum("Warriors lost") { seat -> maxOf(before.warriors(seat) - after.warriors(seat), 0) },
        most("Most warriors at once") { seat -> after.warriors(seat) },
        times("Times lost") { it.now.tower.picture == TowerPicture.LOST },
        times("Bazaars closed") { it.now.tower.picture == TowerPicture.BAZAAR_CLOSED },
        rounds = Rounds("round", label = "Warriors after each round", points = { state -> state.seats.associate { setOf(it) to state.warriors(it) } }) {
            after.round != before.round || starts { it.outcome != null }
        },
    )

    /** How many times it comes to [what] in a seat's own turn. */
    private fun times(label: String, what: (DarkTowerState) -> Boolean) = count<DarkTowerState>(label) { seat -> before.turn == seat && starts(what) }

    private val DarkTowerState.battle get() = (phase as? Phase.Showing)?.next as? Phase.Battle

    private val DarkTowerState.battleWon get() = battle?.takeIf { it.brigands == 0 }

    /** Every battle but the last is won for one, and the other way is through a door. */
    private val DarkTowerState.isTreasure get() = battleWon?.let { it.besiegers == null }
        ?: (now.tower.tune == TowerTune.DOOR_OPENS && (phase as Phase.Showing).beats.any { it.tower.picture == TowerPicture.GOLD })

    private fun DarkTowerState.warriors(seat: Seat) = world.bands[seat]?.warriors ?: 0
}
