@file:OptIn(ExperimentalSerializationApi::class)

package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.WIRE_WORDS
import com.sqftware.gamenight.table.wireName
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import org.junit.Assert.assertEquals
import org.junit.Test

/** All that any message can have in it, told from the messages themselves, so that nothing new goes out undeclared. */
class WireWordsTest {
    private val sayable = buildMap {
        for (messages in listOf(FromGuest.serializer().descriptor, FromHost.serializer().descriptor)) {
            // A message and a move can go by the same name
            for (message in messages.getElementDescriptor(1).elementDescriptors) addAllOf(message, "${messages.wireName}.${message.wireName}")
        }
    }

    @Test
    fun allThatCanBeSaidIsDeclaredInItsShape() {
        // The number of a picture is told only by a game that shows it
        val declared = WIRE_WORDS.filterKeys { it.substringBeforeLast('.') !in sayable }.mapValues { it.value.shape }

        assertEquals("new or changed, so to declare in wire-words.txt under a raised TABLE_WIRE", emptyList<String>(), (sayable.entries - declared.entries).map { (word, shape) -> "$word:$shape" }.sorted())
        assertEquals("gone, which an older app may not bear, so raise PROTOCOL", emptyList<String>(), (declared.keys - sayable.keys).sorted())
    }

    @Test
    fun theVersionIsThatOfTheLatestDeclared() = assertEquals(WIRE_WORDS.values.maxOf { it.since }, TABLE_WIRE)

    private fun MutableMap<String, String>.addAllOf(thing: SerialDescriptor, name: String = thing.wireName) {
        val words = when (thing.kind) {
            StructureKind.CLASS, StructureKind.OBJECT -> thing.fields().mapKeys { (field, _) -> "$name.$field" } + ("type.$name" to "")
            SerialKind.ENUM -> thing.elementNames.associate { "$name.$it" to "" }
            else -> emptyMap()
        }
        val isKnown = words.isNotEmpty() && keys.containsAll(words.keys)

        for ((word, shape) in words) assertEquals("two things are called $word", shape, getOrPut(word) { shape })

        if (!isKnown && thing.kind != SerialKind.ENUM) thing.elementDescriptors.forEach { addAllOf(it) }
    }

    private fun SerialDescriptor.fields() = (0 until elementsCount).associate { getElementName(it) to getElementDescriptor(it).shape + if (isElementOptional(it)) "=" else "" }

    /** Its type, with a ? where it can be null. A field that can be left out has a = after that. */
    private val SerialDescriptor.shape: String get() = when (kind) {
        StructureKind.LIST, StructureKind.MAP -> kind.toString().lowercase() + elementDescriptors.joinToString(",", "<", ">") { it.shape }
        else -> wireName
    } + if (isNullable) "?" else ""
}
