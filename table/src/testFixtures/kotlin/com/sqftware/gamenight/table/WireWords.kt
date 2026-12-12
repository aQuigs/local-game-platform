@file:OptIn(ExperimentalSerializationApi::class)

package com.sqftware.gamenight.table

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.encoding.CompositeEncoder
import kotlinx.serialization.modules.EmptySerializersModule

/** Each word that moves and views are written with, and what a guide to a game shows of its pieces, and the `TABLE_WIRE` it came with. A line of the file has that, what the words are of, and the words. */
val WIRE_WORDS: Map<String, Int> = Snapshot::class.java.getResource("/wire-words.txt")!!.readText().trim().lines().flatMap { line ->
    val parts = line.split(' ')

    parts.drop(2).map { "${parts[1]}.$it" to parts[0].toInt() }
}.toMap()

/** Every word there can be, whether or not a game has used it. */
val possibleWireWords: Set<String> get() = buildSet {
    addWordsOf(TableView.serializer().descriptor)
    addWordsOf(Move.serializer().descriptor)
    addWordsOf(Worth.serializer().descriptor)
}

/** The words this is written with. */
val Snapshot.wireWords: Set<String> get() = wordsOf(TableView.serializer(), view) + wordsOf(ListSerializer(Move.serializer()), moves)

val List<Worth>.wireWords: Set<String> get() = wordsOf(ListSerializer(Worth.serializer()), this)

private fun <T> wordsOf(serializer: SerializationStrategy<T>, value: T) = Words().also { it.encodeSerializableValue(serializer, value) }.said

private val SerialDescriptor.word get() = serialName.removeSuffix("?").substringAfterLast('.')
private val SerialDescriptor.isWhole get() = !isInline && (kind == StructureKind.CLASS || kind == StructureKind.OBJECT)

private fun MutableSet<String>.addWordsOf(descriptor: SerialDescriptor) {
    val words = when {
        descriptor.isWhole -> descriptor.elementNames.map { "${descriptor.word}.$it" } + "type.${descriptor.word}"
        descriptor.kind == SerialKind.ENUM -> descriptor.elementNames.map { "${descriptor.word}.$it" }
        else -> emptyList()
    }
    val isKnown = words.isNotEmpty() && !addAll(words)

    if (!isKnown && descriptor.kind != SerialKind.ENUM) descriptor.elementDescriptors.forEach { addWordsOf(it) }
}

private class Words : AbstractEncoder() {
    override val serializersModule = EmptySerializersModule()

    val said = mutableSetOf<String>()

    // As on a line, where what is as usual is left out
    override fun shouldEncodeElementDefault(descriptor: SerialDescriptor, index: Int) = false

    override fun beginStructure(descriptor: SerialDescriptor): CompositeEncoder {
        if (descriptor.isWhole) said += "type.${descriptor.word}"

        return this
    }

    override fun encodeElement(descriptor: SerialDescriptor, index: Int): Boolean {
        if (descriptor.isWhole) said += "${descriptor.word}.${descriptor.getElementName(index)}"

        return true
    }

    override fun encodeEnum(enumDescriptor: SerialDescriptor, index: Int) {
        said += "${enumDescriptor.word}.${enumDescriptor.getElementName(index)}"
    }

    override fun encodeValue(value: Any) = Unit

    override fun encodeNull() = Unit
}
