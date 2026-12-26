@file:OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)

package com.sqftware.gamenight.table

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Writes any of [all] that a game has once and for all, as a card with what it does, as no more than its [id], as a constant is written as its name. */
abstract class ById<T>(name: String, private val id: (T) -> String, all: () -> Collection<T>) : KSerializer<T> {
    // Once it is needed, since what a game has may be what this is made for
    private val all by lazy { all().toList() }

    override val descriptor: SerialDescriptor by lazy {
        buildSerialDescriptor(name, SerialKind.ENUM) { this@ById.all.forEach { element(id(it), buildSerialDescriptor("$name.${id(it)}", StructureKind.OBJECT)) } }
    }

    override fun serialize(encoder: Encoder, value: T) = encoder.encodeEnum(descriptor, descriptor.getElementIndex(id(value)))

    override fun deserialize(decoder: Decoder): T = all[decoder.decodeEnum(descriptor)]
}
