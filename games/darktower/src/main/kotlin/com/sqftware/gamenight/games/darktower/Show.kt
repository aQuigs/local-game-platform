package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.named
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

/** How many milliseconds a picture without a tune of its own is lit, and the window is dark before a battle. */
private const val LIT = 1_590
private const val DARK = 1_600

/** How long the last number of a game is seen before the tower makes way for the board. */
private const val LAST = 3_000

/** What is heard of the tower while it stays in its place on the board. */
private val quiet = setOf(TowerTune.BEEP, TowerTune.FRONTIER, TowerTune.TURN_OVER)

/**
 * One thing that the [tower] does, with what is [said] of it to its player, if that is new, and the [world] from then on. Everyone else has [heard] only what
 * it plays: no number, nor a picture lit to a plain beep. It is held for so many milliseconds once the drum is still. While a battle is seen to be [isFought],
 * its player may call a retreat. The tower [isOut] for all but what is only heard of it.
 */
@Serializable
data class Beat(
    val tower: Tower = Tower(),
    val world: World,
    val said: Notice? = null,
    val heard: Notice? = said.takeIf { tower.digits.isEmpty() && (tower.picture == null || tower.tune != TowerTune.BEEP) },
    val hold: Int = 0,
    val isFought: Boolean = false,
    val isOut: Boolean = tower.picture != null || tower.tune !in quiet,
) {
    val lasts: Duration get() = (tower.millis + hold).milliseconds
}

/**
 * Writes what the tower is to do next, beat by beat. A change to the [world], or to whether a battle [isFought], is seen with the beat that is written after it,
 * and the state has nothing of it before. What moves on the board waits for the tower to lie down there.
 */
internal class Show(val state: DarkTowerState) {
    private val random = Random(state.seed)
    private val beats = mutableListOf<Beat>()
    private var last = state.now
    private val isFast = state.rules[DarkTower.isFast]

    val name get() = state.turn.named

    var isFought = false
    var world = state.world
    var band: Band
        get() = world.bands.getValue(state.turn)
        set(value) {
            world = world.with(state.turn, value)
        }

    fun roll(): Int = random.roll()

    /** One of 2, 4, 8 or 16 by that, each as likely as another. */
    fun roll(range: IntRange): Int = range.first + roll() % (range.last - range.first + 1)

    fun mine(words: String) = Notice(words, state.turn)

    /** What has changed so far is seen as the key goes down. */
    fun atOnce() {
        last = last.copy(world = world)
    }

    /** Plays [tune] in the dark. A [hold] shorter than the tune lets the next beat come while it is still heard. */
    fun play(tune: TowerTune, said: Notice? = null, hold: Int = tune.millis) = add(Tower(last.tower.to, tune = tune), said, hold)

    fun pause(said: Notice? = null, hold: Int = paced(DARK)) = add(Tower(last.tower.to), said, hold)

    /** Turns the drum to [picture] and lights it. */
    fun light(
        picture: TowerPicture, said: Notice, digits: String = "", tune: TowerTune = TowerTune.BEEP, isFlashing: Boolean = false,
        hold: Int = if (tune == TowerTune.BEEP) paced(LIT) else tune.millis,
    ) {
        if (picture.stop != last.tower.to) beats += Beat(Tower(last.tower.to, picture.stop, isFast = isFast), last.world, isFought = last.isFought)

        add(Tower(picture.stop, picture = picture, digits = digits, isFlashing = isFlashing, tune = tune), said, hold)
    }

    /** As [light], until its player has decided. */
    fun ask(picture: TowerPicture, said: Notice, digits: String = "", isFlashing: Boolean = false) = light(picture, said, digits, isFlashing = isFlashing, hold = 0)

    /** Lights how many warriors the band has from [now] on, as each of these does with something of its. */
    fun countWarriors(now: Int = band.warriors, picture: TowerPicture = TowerPicture.WARRIOR, tune: TowerTune = TowerTune.BEEP) {
        band = band.holding(warriors = now)
        light(picture, mine("has ${band.army}"), digits(band.warriors), tune)
    }

    fun countGold(now: Int = band.gold) {
        band = band.holding(gold = now)
        light(TowerPicture.GOLD, mine("has ${band.gold} gold"), digits(band.gold))
    }

    fun countFood(now: Int) {
        band = band.holding(food = now)
        light(TowerPicture.FOOD, mine("has ${band.food} food"), digits(band.food))
    }

    /** The last that the tower shows. */
    fun end(said: Notice, number: Int) = add(Tower(last.tower.to, digits = digits(number), isFlashing = true), said, LAST)

    fun digits(number: Int) = "$number".padStart(2, '0')

    private fun add(tower: Tower, said: Notice?, hold: Int) {
        val next = Beat(tower, world, said, hold = hold, isFought = isFought)
        val isLyingDown = last.isOut && !next.isOut
        val isMoving = world.standing != last.world.standing

        if (isLyingDown && isMoving) beats += Beat(Tower(last.tower.to), last.world, hold = Tower.LIES_DOWN, isOut = false)
        last = if (isLyingDown && !isMoving) next.copy(hold = maxOf(hold, Tower.LIES_DOWN)) else next
        beats += last
    }

    private fun paced(millis: Int) = if (isFast) millis / 2 else millis

    /** The state with the first of it on, and [next] after the last. */
    fun ready(next: Phase): DarkTowerState = state.copy(seed = random.nextLong(), phase = Phase.Showing(beats, next)).goingOn()
}

/** What the tower does next, with [said] of whoever's turn it is, up to the phase that it [write]s. */
internal fun DarkTowerState.show(said: String? = null, write: Show.() -> Phase): DarkTowerState =
    Show(if (said == null) this else with(said = Notice(said, turn))).run { ready(write()) }

/** With the next beat on, if there is one. What is to be decided waits for no more than the light. */
internal fun DarkTowerState.goingOn(): DarkTowerState {
    val (beats, next) = phase as Phase.Showing
    val beat = beats.firstOrNull() ?: return entered(next)
    val rest = beats.drop(1)

    return copy(now = beat.copy(said = beat.said ?: now.said, heard = beat.heard ?: now.heard), shown = shown + 1, phase = if (rest.isEmpty() && beat.lasts == Duration.ZERO) next else Phase.Showing(rest, next))
}
