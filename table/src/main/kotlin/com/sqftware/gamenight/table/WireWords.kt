@file:OptIn(ExperimentalSerializationApi::class)

package com.sqftware.gamenight.table

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.encoding.CompositeEncoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.modules.EmptySerializersModule

/** A kind of thing, a field of one or a value, as devices write it: in this [shape], if it is a field, [since] that `TABLE_WIRE`. */
data class WireWord(val since: Int, val shape: String)

/**
 * All that devices can say to each other. A line of the file has a version, a kind of thing, and what came with that version of its fields
 * and values. A field is declared again when its shape changes, and a board when its places move or what it shows takes another time, as an
 * older app has them otherwise: only the last counts. Pictures that go by number are declared by it. A line with neither is for a new way to
 * lay out what was there before, which only a game that comes to it asks for by its [Game.wire].
 */
val WIRE_WORDS: Map<String, WireWord> by lazy {
    declared.flatMap { line ->
        val (since, kind) = line.split(' ')

        line.split(' ').drop(2).map { "$kind.${it.substringBefore(':')}" to WireWord(since.toInt(), it.substringAfter(':', "")) }
    }.toMap()
}

/** The last version that any of them came with. */
val LATEST_WIRE: Int by lazy { declared.maxOf { it.substringBefore(' ').toInt() } }

private val declared by lazy { WireWord::class.java.getResource("/wire-words.txt")!!.readText().trim().lines() }

/** What is in this that a device which knows no version after [wire] cannot read. */
fun Snapshot.wordsAfter(wire: Int): Set<String> = view.wordsAfter(wire) + wordsOf(ListSerializer(Move.serializer()), moves).after(wire)

fun TableView.wordsAfter(wire: Int): Set<String> = wordsOf(TableView.serializer(), this).after(wire)

fun List<Worth>.wordsAfter(wire: Int): Set<String> = wordsOf(ListSerializer(Worth.serializer()), this).after(wire)

val SerialDescriptor.wireName: String get() = serialName.removeSuffix("?").substringAfterLast('.')

private fun Set<String>.after(wire: Int) = filterTo(mutableSetOf()) { word -> WIRE_WORDS[word].let { it == null || it.since > wire } }

private fun <T> wordsOf(serializer: SerializationStrategy<T>, value: T): Set<String> = Words().also { it.encodeSerializableValue(serializer, value) }.said

private class Words : AbstractEncoder() {
    override val serializersModule = EmptySerializersModule()

    val said = mutableSetOf<String>()

    private var field = ""

    // As on a line, where what is as usual is left out
    override fun shouldEncodeElementDefault(descriptor: SerialDescriptor, index: Int) = false

    override fun beginStructure(descriptor: SerialDescriptor): CompositeEncoder {
        if (descriptor.hasFields) said += "type.${descriptor.wireName}"

        return this
    }

    override fun encodeInline(descriptor: SerialDescriptor): Encoder {
        said += "type.${descriptor.wireName}"
        said += "${descriptor.wireName}.${descriptor.getElementName(0)}"

        return this
    }

    override fun encodeElement(descriptor: SerialDescriptor, index: Int): Boolean {
        if (descriptor.hasFields) {
            field = "${descriptor.wireName}.${descriptor.getElementName(index)}"
            said += field
        }

        return true
    }

    override fun encodeEnum(enumDescriptor: SerialDescriptor, index: Int) {
        said += "${enumDescriptor.wireName}.${enumDescriptor.getElementName(index)}"
    }

    override fun encodeValue(value: Any) {
        if (field.endsWith(".picture")) said += "$field.$value"
    }

    override fun encodeNull() = Unit

    private val SerialDescriptor.hasFields get() = kind == StructureKind.CLASS || kind == StructureKind.OBJECT
}
