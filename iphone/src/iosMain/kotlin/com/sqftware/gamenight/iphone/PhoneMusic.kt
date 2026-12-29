package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Jukebox
import com.sqftware.gamenight.platform.Music
import com.sqftware.gamenight.platform.Record
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPlayerNode
import platform.AVFAudio.AVAudioPlayerNodeCompletionDataRendered
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionSilenceSecondaryAudioHintNotification
import platform.AVFAudio.secondaryAudioShouldBeSilencedHint
import platform.UIKit.UIApplicationDidBecomeActiveNotification

/** How many seconds of a piece are decoded ahead of what is heard, rather than all of it, which would take 60 MB. */
private const val AHEAD = 3

/** Recorded music, which gives way to anything else the phone plays, a game's [own] included. */
fun phoneMusic(speaker: Speaker, own: Flow<Boolean>): Music {
    val player = AVAudioPlayerNode().also { speaker.connect(2, it) }

    return Jukebox(playsElsewhere(), own, record = { PhoneRecord(it, player, speaker) })
}

private fun playsElsewhere() = callbackFlow {
    fun tell() {
        trySend(AVAudioSession.sharedInstance().secondaryAudioShouldBeSilencedHint)
    }

    // The first comes only while the app is in sight
    val told = listOf(AVAudioSessionSilenceSecondaryAudioHintNotification, UIApplicationDidBecomeActiveNotification).map { whenever(it, ::tell) }
    tell()

    awaitClose { told.forEach { it() } }
}

private class PhoneRecord(private val piece: String, private val player: AVAudioPlayerNode, private val speaker: Speaker) : Record {
    private var decoding: Decoding? = null

    /** Decoded, and not all heard yet. */
    private val ahead = ArrayDeque<AVAudioPCMBuffer>()

    override suspend fun play(volume: Flow<Float>) = coroutineScope {
        player.volume = volume.first()
        val following = launch { volume.collect { player.volume = it } }

        try {
            withContext(Dispatchers.Default) { playToTheEnd() }
        } finally {
            player.stop()
            following.cancel()
        }
    }

    private suspend fun playToTheEnd() {
        val decoding = decoding ?: Decoding(recording(piece)).also { decoding = it }

        while (true) {
            val woke = speaker.wake()
            val heard = Channel<Unit>(Channel.UNLIMITED)
            fun give(part: AVAudioPCMBuffer) = player.scheduleBuffer(part, AVAudioPlayerNodeCompletionDataRendered) { _ -> heard.trySend(Unit) }

            // It is given all anew each time that the speaker was asleep, which drops what it had
            if (woke != null) {
                ahead.forEach(::give)
                player.play()
            }
            while (speaker.isAwakeSince(woke)) {
                while (ahead.size < AHEAD) ahead += decoding.next(most = RATE)?.also(::give) ?: break
                if (ahead.isEmpty()) {
                    this.decoding = null
                    return
                }

                // A part that is dropped is said to be over too
                val isOver = withTimeoutOrNull(2.seconds) { heard.receive() } != null
                if (isOver && speaker.isAwakeSince(woke)) ahead.removeFirst()
            }
            delay(1.seconds)
        }
    }
}
