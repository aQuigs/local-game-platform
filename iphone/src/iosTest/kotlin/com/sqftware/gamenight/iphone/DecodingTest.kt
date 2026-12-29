package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.allHeard
import com.sqftware.gamenight.platform.pieces
import com.sqftware.gamenight.platform.recordings
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import platform.AVFAudio.AVAudioPCMBuffer

class DecodingTest {
    @OptIn(ExperimentalForeignApi::class)
    private fun AVAudioPCMBuffer.loudest() = floatChannelData!![0]!!.let { all -> (0..<frameLength.toInt()).maxOf { abs(all[it]) } }

    @Test
    fun everySoundIsDecodedWholeAndCanBeHeard() {
        val broken = allHeard.flatMap { it.recordings }.distinct().filter { name ->
            val opus = recording(name)
            val sound = Decoding(opus).next()

            sound?.frameLength?.toInt() != opus.lasts || sound.loudest() !in 0.001f..1.5f
        }

        assertEquals(emptyList(), broken)
    }

    @Test
    fun musicIsDecodedWholeASecondAtATime() {
        for (piece in Mood.entries.flatMap { it.pieces }) {
            val opus = recording(piece)
            val decoding = Decoding(opus)

            assertEquals(opus.lasts, generateSequence { decoding.next(most = RATE) }.sumOf { it.frameLength.toInt() }, piece)
        }
    }
}
