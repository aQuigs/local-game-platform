@file:OptIn(ExperimentalSerializationApi::class)

package com.sqftware.gamenight.table

import kotlinx.serialization.ContextualSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.modules.SerializersModule

/**
 * A match as it stood: the [state] of its game, who had [resigned], and what each seat was [boughtIn] for. A later version of the app goes on from it by
 * [Match.from], under rules of its own, so what is written of a state is read for as long as a game of it may lie paused:
 *
 * - What is added to a state has a default, which is what a game from before then has.
 * - What is renamed keeps its old name as another, by [kotlinx.serialization.json.JsonNames], or a class or a constant as its [kotlinx.serialization.SerialName].
 * - What is taken out or made another way is read by a [kotlinx.serialization.json.JsonTransformingSerializer] on the class that had it.
 *
 * A house rule that is added says by its [Before] what a game from before then has. A choice of one that is gone gives way to the default, and a state with anything else in it that this version does not know is not read at all, rather than
 * go on without it unnoticed. The tests of `tools/saves` notice all of that, but not a number that comes to mean something else, as a place in a list that has changed.
 */
@Serializable
data class Stand(val state: JsonElement, val resigned: Set<Seat> = emptySet(), val boughtIn: List<Int> = emptyList())

/** Writes what is as usual too, since a later version may have something else as usual. */
internal val Game<*>.stateFormat: Json get() = Json {
    encodeDefaults = true
    allowStructuredMapKeys = true
    allowSpecialFloatingPointValues = true
    // Which kind of thing one is stands beside it, not among its fields, as a constant has none
    useArrayPolymorphism = true
    serializersModule = SerializersModule { contextual(Rules::class, RulesOf(options)) }
}

/** The rules in a state, which only the game that they are of can read, by [RulesOf]. */
internal object RulesInState : KSerializer<Rules> by ContextualSerializer(Rules::class, fallbackSerializer = null, typeArgumentsSerializers = emptyArray())

/** Every choice of a game's [options], for one left at its default to stay as it was even where a later version has another. */
private class RulesOf(private val options: List<RuleOption<*>>) : KSerializer<Rules> {
    private val written = MapSerializer(String.serializer(), String.serializer())

    override val descriptor = SerialDescriptor("com.sqftware.gamenight.table.Rules", written.descriptor)

    override fun serialize(encoder: Encoder, value: Rules) = encoder.encodeSerializableValue(written, options.written(value))

    override fun deserialize(decoder: Decoder): Rules = options.read(options.withThoseSince(decoder.decodeSerializableValue(written))::get)
}
