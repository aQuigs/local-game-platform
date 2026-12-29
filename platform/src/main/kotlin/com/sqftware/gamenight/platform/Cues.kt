package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.TowerTune
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val SOUND = "sound"
private const val SOUND_VOLUME = "soundVolume"
private const val MUSIC = "music"
private const val MUSIC_VOLUME = "musicVolume"
private const val TURN_SIGN = "turnSign"
private const val TURN_SOUND = "turnSound"
private const val VIBRATION = "vibration"
private const val REMINDER = "reminder"
private const val NO_REMINDER = "off"

/** As phones saved it when music was only on or off. */
private const val NO_MUSIC = "false"

/** What a player hears of a game. */
sealed interface Heard {
    /** Whether it is only the sound of play going on, and nothing for its player to come back to the table for. */
    val isSoundOfPlay: Boolean get() = this != Cue.YOUR_TURN && this != Cue.GAME_OVER

    /** Whether it is music of a game's own, which the app's music gives way to while it is kept going. */
    val isMusic: Boolean get() = false
}

/** A tower plays its [tune]. */
data class Tune(val tune: TowerTune) : Heard

/** [what] is heard, only so many [percent] as loud as it was recorded. */
data class Softly(val what: Heard, val percent: Int) : Heard

/** What each of Simon's lenses sounds for as long as it is lit, in the order of `Lenses.DYES`. */
enum class LensTone : Heard {
    GREEN,
    RED,
    YELLOW,
    BLUE,
}

/**
 * What IGT's Ocean Magic is heard with, each cut from its own films but the horn for small bubbles, which is taken from IGT's game itself: a key pressed, Bubble Boost
 * turned on, the horn that blows a few bubbles, some, many or a big one, a reel that stops, a chest that lands on one or a reel held for the next, bubbles that burst over
 * a logo or one that turns wild, a win or the bonus, what is won counted and once it is, a big win, the bubbles to pick coming up, one picked, and the tunes of its reels
 * and of its free games.
 */
enum class OceanCue(override val isMusic: Boolean = false) : Heard {
    PRESSED,
    BOOSTED,
    HORN_FEW,
    HORN_SOME,
    HORN_MANY,
    HORN_BIG,
    STOPPED,
    CHEST,
    HELD,
    BURST,
    WILD,
    CHORD,
    COUNTING,
    COUNTED,
    SPLASH,
    OPENED,
    POPPED,
    TUNE(isMusic = true),
    FREE_TUNE(isMusic = true),
}

/**
 * What a Cash Machine and a Green Machine are heard with, each cut from films of a real one, and Triple Red Hot 7s, with those of IGT's own online game. A Cash Machine: its reels
 * turning, one that stops, the digit that it then shows, where a 10 has everyone wait for the rest, as [two][CASH_WAITING] digits do, zeros that have the others spin again
 * and red lights that do, a win counted of up to so many credits, and of more than the most of those, and once one of more than 20 is. A Green Machine: a spin that sets off, one of four tunes to
 * which its reels turn, one that stops without a bill or on one of up to 5, 20 or more, and what those pay as it is counted and once it is. Triple Red Hot 7s: a spin that sets off,
 * another bet, its reels turning and the tune with that, each that stops, on a wild that wins, or on a bonus after one on every reel before it, all three of those, the last reel as it is
 * awaited, a win counted and once it is, free games won and the fire of those, their start and their tune, how much one pays, and what they won.
 */
enum class MoneyCue(override val isMusic: Boolean = false) : Heard {
    CASH_TURNING(isMusic = true),
    CASH_STOPPED,
    CASH_ONE,
    CASH_TWO,
    CASH_FIVE,
    CASH_TEN,
    CASH_ZERO,
    CASH_WAITING(isMusic = true),
    CASH_ZEROS(isMusic = true),
    CASH_RED(isMusic = true),
    CASH_WIN_2(isMusic = true),
    CASH_WIN_5(isMusic = true),
    CASH_WIN_15(isMusic = true),
    CASH_WIN_20(isMusic = true),
    CASH_WIN_25(isMusic = true),
    CASH_WIN_99(isMusic = true),
    CASH_WIN_199(isMusic = true),
    CASH_WIN_499(isMusic = true),
    CASH_WIN_ON(isMusic = true),
    CASH_COUNTED,
    GREEN_PRESSED,
    GREEN_TUNE_1(isMusic = true),
    GREEN_TUNE_2(isMusic = true),
    GREEN_TUNE_3(isMusic = true),
    GREEN_TUNE_4(isMusic = true),
    GREEN_STOPPED,
    GREEN_SMALL,
    GREEN_MIDDLE,
    GREEN_LARGE,
    GREEN_COUNTING(isMusic = true),
    GREEN_COUNTED,
    REDHOT_PRESSED,
    REDHOT_SET,
    REDHOT_TURNING(isMusic = true),
    REDHOT_TUNE(isMusic = true),
    REDHOT_STOPPED_1,
    REDHOT_STOPPED_2,
    REDHOT_STOPPED_3,
    REDHOT_WILD_1,
    REDHOT_WILD_2,
    REDHOT_WILD_3,
    REDHOT_BONUS_1,
    REDHOT_BONUS_2,
    REDHOT_BONUS_3,
    REDHOT_BELL,
    REDHOT_HELD(isMusic = true),
    REDHOT_COUNTING(isMusic = true),
    REDHOT_COUNTED,
    REDHOT_WON,
    REDHOT_FIRE(isMusic = true),
    REDHOT_START,
    REDHOT_FREE_TUNE(isMusic = true),
    REDHOT_TIMES,
    REDHOT_TOLD,
}

/** Something at the table that a player should know of without looking. */
enum class Cue : Heard {
    CARD_MOVED,
    TILE_MOVED,
    CHECKER_MOVED,
    FLAP_MOVED,
    CHIPS_MOVED,
    COIN_MOVED,
    GEM_MOVED,
    PIN_MOVED,
    PEN_USED,
    STONE_MOVED,
    MARBLE_MOVED,

    /** Pieces have been drawn from a bag, or put back in it. */
    BAG_USED,

    /** Several pieces have been taken at once out of a hollow in a board. */
    HANDFUL_TAKEN,

    /** A piece has been taken off a board. */
    PIECE_TAKEN,

    /** A piece has been turned over where it lies. */
    PIECE_TURNED,

    /** A piece has been dropped into a board that stands upright. */
    PIECE_DROPPED,

    /** One die, or two, which lie still sooner than the more of [DICE_ROLLED]. */
    DIE_ROLLED,
    DICE_ROLLED,
    PIGS_ROLLED,

    /** The bubble that a die is in has been pressed, which pops it. */
    DIE_POPPED,
    TRAY_SHAKEN,
    WHEEL_SPUN,

    /** What moves by itself on the set of a game show has hit something, or taken a step. */
    PROP_HIT,

    /** The drum of a tower has set off for its next stop, and goes on from there, or is still by then or soon after it set off. */
    MOTOR_TURNED,
    MOTOR_STOPPED,
    MOTOR_STOPPED_SOON,

    /** A pin of a wheel of prizes has passed its pointer. */
    PIN_PASSED,

    /** The ball of a roulette wheel has been let go around it, has hit its pockets, or rattles in one. */
    BALL_ROLLED,
    BALL_STRUCK,
    BALL_RATTLED,

    /** A bugle calls the horses of a race to its gate, that opens with a bell, they gallop by, or are slowed down to be seen at the wire, and whoever looks on roars as they come to it. */
    BUGLE_BLOWN,
    GATE_OPENED,
    HORSES_GALLOPED,
    HORSES_SLOWED,
    CROWD_ROARED,

    /** A marble that falls among others has hit something. */
    MARBLE_STRUCK,

    /** A head has gone out over a pond for its marbles. */
    HEAD_SENT,

    /** Two marbles that roll in a pond have hit each other. */
    MARBLES_MET,

    /** On a court, marbles roll, kept going as loud and as quick as the fastest does, two have hit each other or one the border, and those won have been picked up. */
    MARBLE_ROLLING,
    GLASS_CLICKED,
    BORDER_KNOCKED,
    MARBLES_PICKED_UP,

    /** A steel ball rolls along a board that is tilted, kept going as loud and as quick as it does, has hit one of the board's walls, or has fallen through one of its holes. */
    ROLLING,
    WALL_HIT,
    HOLE_DROP,

    /** A puck rolls along an alley on its steel ball, kept going as loud and as quick as the fastest rolls. */
    PUCK_ROLLING,

    /** A weight slides down a shuffleboard table, kept going as loud and as quick as the fastest slides, has hit another, or has fallen into the gutter. */
    WEIGHT_SLIDING,
    WEIGHTS_MET,
    WEIGHT_FELL,

    /** A disc slides down a shuffleboard court, kept going as loud and as quick as the fastest slides, has hit another, or has dropped into an alley. */
    DISC_SLIDING,
    DISCS_MET,
    DISC_FELL,

    /**
     * A cue has struck a ball, a rack of balls has been broken, two balls have hit each other, or one a cushion, or has fallen into a pocket, or balls roll on cloth, kept
     * going as loud and as quick as the fastest rolls.
     */
    CUE_STRUCK,
    RACK_SCATTERED,
    BALLS_CLICKED,
    CUSHION_HIT,
    BALL_POCKETED,

    /** A cue has struck a wooden ring, rings slide on a wooden board, kept going as loud and as quick as the fastest slides, two have hit each other, or one the board's rim, or has fallen into a pocket. */
    RING_STRUCK,
    RING_SLIDING,
    RINGS_MET,
    RIM_KNOCKED,
    RING_POCKETED,

    /** The hook at the end of a chain of monkeys has caught an arm, a monkey has come down on the felt, or their barrel is poured out. */
    HOOK_CAUGHT,
    MONKEY_LANDED,
    MONKEYS_POURED,

    /** Wood slides on wood, kept going as loud and as quick as it does, or a wooden block does not give to a tap, or hits another or the table. */
    BLOCK_SLIDING,
    BLOCK_STUCK,
    BLOCK_KNOCKED,

    /** Folded paper slides on wood, kept going as loud and as quick as it does. */
    PAPER_SLIDING,

    /** A magnet drags iron filings along under a plastic lid, kept going as loud and as quick as it does, or their card is shaken. */
    FILINGS_DRAGGED,
    FILINGS_SHAKEN,

    /**
     * A lever has snapped up, a light hollow ball has knocked on a rim or into the funnel under it, has hit a cage or a backboard, has landed on a
     * court, or rolling out from a chute has knocked into a tray.
     */
    LEVER_SNAPPED,
    RIM_HIT,
    CAGE_HIT,
    BALL_BOUNCED,
    TRAY_KNOCKED,

    /** A ball rolls down a chute and out from it to a tray, kept going as loud and as quick as recorded. */
    CHUTE_ROLLING,

    /**
     * A machine of plastic: its crank turned, kept going as loud and as quick as it is, a boot that kicks its bucket over, a marble on a stair, down a gutter, kept
     * going as it goes, into a bathtub and onto a diving board, a diver in a washtub and a cage down its post, and a part put on or a loose piece that falls.
     */
    CRANK_TURNING,
    SIGN_SNAPPED,
    BUCKET_KICKED,
    BUCKET_TIPPED,
    STAIR_KNOCKED,
    GUTTER_ROLLING,
    BATHTUB_HIT,
    BOARD_SLAPPED,
    DIVER_LANDED,
    TOOTH_CAUGHT,
    CAGE_LANDED,
    PART_SET,
    PART_FELL,

    /** A disc has been lifted out of a spring tray, which was loose or held tight, or the tray's bar has jumped a mark or more, as it slams or springs. */
    LOOSE_ONE_TAKEN,
    HELD_ONE_TAKEN,
    BAR_JUMPED,

    /** A racer's button pressed, which ratchets it a step, and its head flipped over at an end of its track. */
    PRESS,
    FLIP,

    /** Lenses buzz, in place of the tones of what they light. */
    RAZZ,

    /** A mallet has come down on a block of ice, a block has landed on the table under its frame, and so has the big one with the figure on it. */
    ICE_STRUCK,
    ICE_LANDED,
    FIGURE_FELL,

    /** Plastic tweezers have gripped a marble, tissue paper tears a little further, and a marble has landed on hard plastic. */
    TWEEZERS_GRIPPED,
    TISSUE_TORE,
    MARBLE_LANDED,

    KNOCK,
    BUST,
    JEER,
    BLAST,
    CHEER,
    NIGHTFALL,
    DAWN,
    TIME_UP,
    BUZZER,
    CLICK,
    TWANG,
    PULL,
    DROP,
    POUR,
    FLICK,
    SLIDE,
    LAND,
    SHOT,

    TICK,

    /** A second of the ticking of a timer wound up by hand. */
    CLOCKWORK,

    YOUR_TURN,
    GAME_OVER,
}

/** Lets this device's player hear a cue, or feel it. */
interface Cues {
    /** Has [all] of these, in this order, ready to be heard before any other that is not yet. */
    fun ready(all: List<Heard>)

    /** At [volume], of which 1 is as loud as the device is set to. */
    fun sound(heard: Heard, volume: Float)

    /** Keeps [heard] going round and round at [volume], and [pace] times as quick as it was recorded, until it is kept at a volume of 0. */
    fun keep(heard: Heard, volume: Float, pace: Float)

    /** Felt with the game in sight only if [evenInSight], since its player is likely to be looking at it. */
    fun vibrate(cue: Cue, evenInSight: Boolean)

    /** Calls a player who has the game out of sight just then back to it for their turn, until [callOff]. They want to hear or feel it only where it [isLoud], which a device may have no other way to do out of sight. */
    fun call(isLoud: Boolean)

    fun callOff()

    /** Has every sound start at once, rather than after the device has woken to make it, until this is canceled. */
    suspend fun standBy(): Nothing

    /** Keeps the device from sleeping through [wait], as for a reminder. */
    suspend fun stayAwake(wait: suspend () -> Unit)
}

/** How a player is shown that it is their turn, besides the tag on the name of everyone the table waits on. */
enum class TurnSign { BAR, RIM, TAG }

/**
 * Which cues a player wants, and what [music] with them, if any. Of the sounds, the one for their turn also takes [turnSound], and they see it by the [turnSign].
 * One kept waiting on is reminded each time another [reminder] goes by, unless that is null.
 */
data class CueSettings(
    val sound: Boolean = true,
    val turnSound: Boolean = true,
    val vibration: Boolean = true,
    val reminder: Duration? = 45.seconds,
    val music: Mood? = Mood.CALM,
    val soundVolume: Float = 1f,
    val musicVolume: Float = 0.5f,
    val turnSign: TurnSign = TurnSign.BAR,
) {
    fun isHeard(heard: Heard): Boolean = sound && (turnSound || heard != Cue.YOUR_TURN)

    companion object {
        val reminders: List<Duration?> = listOf(null, 20.seconds, 45.seconds)

        /** None is silent, which is for the switches. */
        val volumes = 0.1f..1f
    }
}

/** The settings kept in [store], or the defaults for any it does not have. */
class SavedCueSettings(private val store: KeyValueStore) {
    var current: CueSettings
        get() = CueSettings(
            sound = store[SOUND]?.toBooleanStrictOrNull() ?: true,
            turnSound = store[TURN_SOUND]?.toBooleanStrictOrNull() ?: true,
            vibration = store[VIBRATION]?.toBooleanStrictOrNull() ?: true,
            reminder = reminder(),
            music = music(),
            soundVolume = volume(SOUND_VOLUME) ?: CueSettings().soundVolume,
            musicVolume = volume(MUSIC_VOLUME) ?: CueSettings().musicVolume,
            turnSign = TurnSign.entries.find { it.name == store[TURN_SIGN] } ?: CueSettings().turnSign,
        )
        set(chosen) {
            store[SOUND] = chosen.sound.toString()
            store[TURN_SOUND] = chosen.turnSound.toString()
            store[VIBRATION] = chosen.vibration.toString()
            store[MUSIC] = chosen.music?.name ?: NO_MUSIC
            store[REMINDER] = chosen.reminder?.inWholeSeconds?.toString() ?: NO_REMINDER
            store[SOUND_VOLUME] = chosen.soundVolume.toString()
            store[MUSIC_VOLUME] = chosen.musicVolume.toString()
            store[TURN_SIGN] = chosen.turnSign.name
        }

    private fun reminder() = when (val kept = store[REMINDER]) {
        NO_REMINDER -> null
        else -> kept?.toIntOrNull()?.seconds?.takeIf { it in CueSettings.reminders } ?: CueSettings().reminder
    }

    // A player who wanted quiet before there was music still does
    private fun music() = when (val kept = store[MUSIC] ?: store[SOUND]) {
        NO_MUSIC -> null
        else -> Mood.entries.find { it.name == kept } ?: CueSettings().music
    }

    private fun volume(key: String) = store[key]?.toFloatOrNull()?.takeIf { it in CueSettings.volumes }
}
