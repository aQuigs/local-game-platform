package com.sqftware.gamenight.device

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaPlayer
import com.sqftware.gamenight.platform.Music
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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

/** Recorded music, one piece after another, which gives way to anything else the phone plays rather than stopping it, a game's own [music] included. */
class DeviceMusic(
    private val context: Context,
    private val pieces: List<Int> = listOf(R.raw.music_bossa, R.raw.music_lofi, R.raw.music_piano).shuffled(),
    private val music: Flow<Boolean> = flowOf(false),
) : Music {
    // Where it goes on from, after it has given way
    private var piece = 0
    private var position = 0

    private val givesWay = callbackFlow {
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
    }.distinctUntilChanged()

    // Opening a recording takes too long for the main thread
    override suspend fun play(volume: Flow<Float>) = withContext(Dispatchers.IO) {
        combine(givesWay, music) { elsewhere, isOwn -> elsewhere || isOwn }.distinctUntilChanged().collectLatest { givesWay ->
            // It may be no more than the gap between two songs
            delay(1.seconds)

            while (!givesWay) {
                playToTheEnd(pieces[piece], volume)
                piece = (piece + 1) % pieces.size
                position = 0
            }
        }
    }

    private suspend fun playToTheEnd(recording: Int, volume: Flow<Float>) {
        val audio = gameAudio(AudioAttributes.CONTENT_TYPE_MUSIC)
        val player = MediaPlayer.create(context, recording, audio, AudioManager.AUDIO_SESSION_ID_GENERATE) ?: awaitCancellation()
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
            position = player.currentPosition
            player.release()
        }
    }
}
