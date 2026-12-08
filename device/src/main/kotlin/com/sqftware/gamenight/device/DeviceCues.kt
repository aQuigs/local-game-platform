package com.sqftware.gamenight.device

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues
import java.util.concurrent.Executors

private const val TAG = "DeviceCues"

/**
 * Sounds made here, at the volume of music and games, which the volume keys set and a phone on vibrate still plays, and the
 * haptic feedback of the app's [window], which unlike the vibrator takes no permission.
 */
class DeviceCues(private val window: View) : Cues {
    override fun sound(cue: Cue) {
        // Out of sight, the app speaks up only for what its player may want to come back to
        if (cue == Cue.CARD_MOVED && window.windowVisibility != View.VISIBLE) {
            return
        }

        player.execute {
            try {
                tracks.getOrPut(cue) { track(samples(cue)) }.apply {
                    stop()
                    reloadStaticData()
                    play()
                }
            } catch (unheard: RuntimeException) {
                // A phone can run out of the means to make another sound, which is no reason to end a game. A track that
                // will not play is made afresh the next time.
                Log.w(TAG, "$cue is not heard", unheard)
                tracks.remove(cue)?.release()
            }
        }
    }

    override fun vibrate(cue: Cue) {
        window.performHapticFeedback(if (cue == Cue.YOUR_TURN) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CONFIRM)
    }

    private fun samples(cue: Cue) = when (cue) {
        // Long enough to outlast a speaker waking up, which swallows the start of a sound
        Cue.CARD_MOVED -> tune(Note(hertz = 1_200.0, seconds = 0.15))
        Cue.YOUR_TURN -> tune(Note(hertz = 659.3, seconds = 0.14), Note(hertz = 880.0, seconds = 0.25))
        Cue.GAME_OVER -> tune(Note(hertz = 523.3, seconds = 0.14), Note(hertz = 659.3, seconds = 0.14), Note(hertz = 784.0, seconds = 0.4))
    }

    private fun track(samples: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()

        track.write(samples, 0, samples.size)

        return track
    }

    private companion object {
        // Not the thread that draws, which would keep the first card of a game waiting while its sound is made
        val player = Executors.newSingleThreadExecutor()

        // Kept for as long as the app runs, since a phone has only so many and a window comes and goes
        val tracks = mutableMapOf<Cue, AudioTrack>()
    }
}
