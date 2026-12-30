package com.sqftware.gamenight.platform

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
}

/** [what] is heard, only so many [percent] as loud as it was recorded. */
data class Softly(val what: Heard, val percent: Int) : Heard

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

    /** On a court, marbles roll, kept going as loud and as quick as the fastest does, two have hit each other or one the border, and those won have been picked up. */
    MARBLE_ROLLING,
    GLASS_CLICKED,
    BORDER_KNOCKED,
    MARBLES_PICKED_UP,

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

    /** Folded paper slides on wood, kept going as loud and as quick as it does. */
    PAPER_SLIDING,

    KNOCK,
    BUST,
    CHEER,
    NIGHTFALL,
    DAWN,
    TIME_UP,
    TWANG,
    FLICK,
    LAND,
    SHOT,

    TICK,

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
