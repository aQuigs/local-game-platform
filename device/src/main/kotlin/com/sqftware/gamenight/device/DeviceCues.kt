package com.sqftware.gamenight.device

import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues

private const val TAG = "DeviceCues"

/**
 * Recorded sounds, at the volume of music and games, which the volume keys set and a phone on vibrate still plays, and the
 * haptic feedback of the app's [window], which unlike the vibrator takes no permission.
 */
class DeviceCues(private val window: View) : Cues, AutoCloseable {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
        .apply { setOnLoadCompleteListener { _, sound, status -> if (status != 0) Log.w(TAG, "Sound $sound is not heard: $status") } }

    private val sounds = Cue.entries.associateWith { cue -> recordings(cue).map { pool.load(window.context, it, 1) } }

    override fun sound(cue: Cue) {
        // Out of sight, the app speaks up only for what its player may want to come back to
        if (cue.isSoundOfPlay && window.windowVisibility != View.VISIBLE) {
            return
        }

        pool.play(sounds.getValue(cue).random(), 1f, 1f, 1, 0, 1f)
    }

    override fun vibrate(cue: Cue) {
        window.performHapticFeedback(if (cue == Cue.YOUR_TURN) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CONFIRM)
    }

    override fun close() = pool.release()

    private fun recordings(cue: Cue) = when (cue) {
        // Several, since no two cards sound quite alike
        Cue.CARD_MOVED -> listOf(R.raw.card_1, R.raw.card_2, R.raw.card_3, R.raw.card_4, R.raw.card_5)
        // The last three are of a larger handful
        Cue.DICE_ROLLED -> listOf(R.raw.dice_1, R.raw.dice_2, R.raw.dice_3, R.raw.dice_4, R.raw.dice_5, R.raw.dice_6)
        // Each starts with a moment of silence, for the card that brought it about to be heard first
        Cue.YOUR_TURN -> listOf(R.raw.your_turn)
        Cue.GAME_OVER -> listOf(R.raw.game_over)
    }
}
