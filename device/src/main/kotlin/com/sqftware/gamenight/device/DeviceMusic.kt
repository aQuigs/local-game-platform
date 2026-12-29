package com.sqftware.gamenight.device

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaPlayer
import com.sqftware.gamenight.platform.Jukebox
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.Music
import com.sqftware.gamenight.platform.Record
import com.sqftware.gamenight.platform.pieces
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// The app's own sounds, and those that are over in a moment
private val passing = setOf(
    AudioAttributes.USAGE_GAME,
    AudioAttributes.USAGE_ASSISTANCE_SONIFICATION,
    AudioAttributes.USAGE_NOTIFICATION,
    AudioAttributes.USAGE_NOTIFICATION_EVENT,
)

/** Recorded music, which gives way to anything else the phone plays, a game's own [music] included. */
class DeviceMusic(
    context: Context,
    pieces: Map<Mood, List<String>> = Mood.entries.associateWith { it.pieces.shuffled() },
    music: Flow<Boolean> = flowOf(false),
) : Music by Jukebox(playsElsewhere(context), own = music, pieces, record = { DeviceRecord(context, context.recording(it)) })

private fun playsElsewhere(context: Context) = callbackFlow {
    val audio = context.getSystemService(AudioManager::class.java)

    fun tell() {
        // The voices of a phone call are not among what is played
        trySend(audio.mode != AudioManager.MODE_NORMAL || audio.activePlaybackConfigurations.any { it.audioAttributes.usage !in passing })
    }

    val onMode = AudioManager.OnModeChangedListener { tell() }
    val onPlayback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) = tell()
    }

    audio.addOnModeChangedListener(context.mainExecutor, onMode)
    audio.registerAudioPlaybackCallback(onPlayback, null)
    tell()

    awaitClose {
        audio.removeOnModeChangedListener(onMode)
        audio.unregisterAudioPlaybackCallback(onPlayback)
    }
}

private class DeviceRecord(private val context: Context, private val piece: Int) : Record {
    private var position = 0

    // Opening a recording takes too long for the main thread
    override suspend fun play(volume: Flow<Float>) = withContext(Dispatchers.IO) {
        val audio = gameAudio(AudioAttributes.CONTENT_TYPE_MUSIC)
        val player = MediaPlayer.create(context, piece, audio, AudioManager.AUDIO_SESSION_ID_GENERATE) ?: awaitCancellation()
        val ended = CompletableDeferred<Unit>()

        try {
            player.setOnCompletionListener { ended.complete(Unit) }
            // One that cannot be played is not taken to have ended, or the next would fail at once too, and so on
            player.setOnErrorListener { _, _, _ -> true }
            player.seekTo(position)
            volume.first().let { player.setVolume(it, it) }
            player.start()

            coroutineScope {
                val following = launch { volume.collect { player.setVolume(it, it) } }
                ended.await()
                following.cancel()
            }
        } finally {
            position = if (ended.isCompleted) 0 else player.currentPosition
            player.release()
        }
    }
}
