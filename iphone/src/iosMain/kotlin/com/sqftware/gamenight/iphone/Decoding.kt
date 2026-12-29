package com.sqftware.gamenight.iphone

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.plus
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.AVFAudio.AVAudioCompressedBuffer
import platform.AVFAudio.AVAudioConverter
import platform.AVFAudio.AVAudioConverterInputStatus_EndOfStream
import platform.AVFAudio.AVAudioConverterInputStatus_HaveData
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMBuffer
import platform.CoreAudioTypes.AudioStreamBasicDescription
import platform.CoreAudioTypes.kAudioFormatOpus
import platform.posix.memcpy
import platform.posix.memmove

/** How many samples Apple's decoder leaves out at the start by itself, where others leave out none. */
private const val LEFT_OUT = 120

/** What sound so many [channels] make once it is decoded. */
internal fun soundOf(channels: Int) = AVAudioFormat(standardFormatWithSampleRate = RATE.toDouble(), channels = channels.toUInt())

/** Decodes a [recording] a part at a time, by the phone's own decoder. */
@OptIn(ExperimentalForeignApi::class)
internal class Decoding(private val recording: OggOpus) {
    private val opus = memScoped {
        val description = alloc<AudioStreamBasicDescription>().apply {
            mSampleRate = RATE.toDouble()
            mFormatID = kAudioFormatOpus
            mFramesPerPacket = PACKET.toUInt()
            mChannelsPerFrame = recording.channels.toUInt()
        }

        AVAudioFormat(streamDescription = description.ptr)
    }
    private val sound = soundOf(recording.channels)
    private val decoder = AVAudioConverter(fromFormat = opus, toFormat = sound)
    private var taken = 0
    private var skipped = recording.skipped - LEFT_OUT
    private var left = recording.lasts

    /** The next part of it, no longer than [most] samples, or null once it is over. */
    fun next(most: Int = recording.packets.size * PACKET): AVAudioPCMBuffer? {
        if (left <= 0) return null
        val part = AVAudioPCMBuffer(pCMFormat = sound, frameCapacity = most.toUInt())

        decoder.convertToBuffer(part, error = null) { _, status ->
            val isOver = taken == recording.packets.size
            status!!.pointed.value = if (isOver) AVAudioConverterInputStatus_EndOfStream else AVAudioConverterInputStatus_HaveData
            if (isOver) null else packed(recording.packets[taken++])
        }
        if (skipped > 0) part.skip(skipped)
        skipped = 0
        part.frameLength = minOf(part.frameLength.toInt(), left).toUInt()
        left = if (part.frameLength == 0u) 0 else left - part.frameLength.toInt()

        return part.takeIf { it.frameLength > 0u }
    }

    private fun packed(packet: ByteArray) = AVAudioCompressedBuffer(opus, packetCapacity = 1u, maximumPacketSize = packet.size.toLong()).apply {
        packet.usePinned { memcpy(data, it.addressOf(0), packet.size.toULong()) }
        packetDescriptions!!.pointed.apply {
            mStartOffset = 0
            mVariableFramesInPacket = 0u
            mDataByteSize = packet.size.toUInt()
        }
        packetCount = 1u
        byteLength = packet.size.toUInt()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun AVAudioPCMBuffer.skip(samples: Int) {
    val left = frameLength.toInt() - samples

    for (channel in 0..<format.channelCount.toInt()) floatChannelData!![channel]!!.let { memmove(it, it + samples, left.toULong() * Float.SIZE_BYTES.toULong()) }
    frameLength = left.toUInt()
}
