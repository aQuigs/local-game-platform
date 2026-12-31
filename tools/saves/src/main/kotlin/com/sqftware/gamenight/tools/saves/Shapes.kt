@file:OptIn(ExperimentalSerializationApi::class)

package com.sqftware.gamenight.tools.saves

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Stand
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.nonNullOriginal
import kotlinx.serialization.json.JsonNames

/** What serial names need not say, as nearly all are from there. */
private val HOME = Stand::class.java.packageName.substringBeforeLast('.') + "."

/**
 * A field, or with no [type] one of the things that something can be, by its name and then any it had before. The type has a = after it where the field may be left out,
 * and a ? where it may be null.
 */
private data class Part(val names: List<String>, val type: String = "") {
    val name get() = names.first()
    val isNeeded get() = type.isNotEmpty() && !type.endsWith("=")

    fun reads(older: Part) = type.removeSuffix("=").let { now -> older.type.removeSuffix("=").let { it == now || "$it?" == now } }

    override fun toString() = names.joinToString("|") + if (type.isEmpty()) "" else ":$type"

    companion object {
        fun read(written: String) = Part(written.substringBefore(':').split('|'), written.substringAfter(':', ""))
    }
}

/** What the states of games are made of, as they are written: each kind of thing, with its fields or what it can be, and each game with the choices of its house rules. */
class Shapes private constructor(private val all: Map<String, List<Part>>) {
    val names: Set<String> get() = all.keys

    /** A line for each. */
    val lines: List<String> get() = all.toSortedMap().map { (name, parts) -> (listOf(name) + parts).joinToString(" ") }

    operator fun plus(other: Shapes): Shapes {
        val torn = names.intersect(other.names).filter { all[it] != other.all[it] }
        check(torn.isEmpty()) { "Two things have one name: $torn" }

        return Shapes(all + other.all)
    }

    /** What saves of the [older] shapes have in them that these cannot read, or lack that these need. */
    fun problemsWith(older: Shapes): List<String> = older.all.flatMap { (name, before) ->
        val now = all[name] ?: return@flatMap listOf("$name is gone")

        fun Part.before() = before.firstOrNull { old -> old.names.any { it in names } }

        (before.flatMap { it.names } - now.flatMap { it.names }.toSet()).map { "$name has lost $it" } +
            now.filter { part -> part.before()?.let(part::reads) == false }.map { "$name had ${it.before()}, not $it" } +
            now.filter { it.isNeeded && it.before() == null }.map { "$name needs $it, which no older save has" }
    }

    /** What is in these that the [older] have not. */
    fun newSince(older: Shapes): Set<String> = names.filterTo(mutableSetOf()) { all[it] != older.all[it] }

    /** The house rules new to a game that the [older] have, which do not say by their [Before] what its past games count as. */
    fun undecidedSince(older: Shapes): List<String> = older.all.flatMap { (name, before) ->
        val now = all[name].orEmpty()

        (now.keys('=') - before.keys('=') - now.keys('<')).map { "$name $it" }
    }

    private fun List<Part>.keys(mark: Char) = map { it.name }.filter { mark in it }.mapTo(mutableSetOf()) { it.substringBefore(mark) }

    /** What each sealed thing in these can be that nothing is said of here, as it was not made serializable: a state with it in it could not be written. */
    fun leftOut(): List<String> = all.flatMap { (name, parts) ->
        val kinds = classCalled(name)?.takeIf { it.isSealed }?.kinds().orEmpty()

        // Counted, as pieces have names of their own
        if (kinds.size <= parts.size) emptyList() else kinds.map { it.canonicalName.removePrefix(HOME) }.filter { kind -> parts.none { it.name == kind } }.map { "$name can be $it" }
    }

    private fun Class<*>.kinds(): List<Class<*>> = if (isSealed) permittedSubclasses.flatMap { it.kinds() } else listOf(this)

    /** The class that a serializer calls [name], unless it has a name of its own there. A dot in it may be a class within another. */
    private fun classCalled(name: String): Class<*>? = generateSequence(HOME + name.substringBefore('<')) { if ('.' in it) it.substringBeforeLast('.') + "$" + it.substringAfterLast('.') else null }
        .firstNotNullOfOrNull { runCatching { Class.forName(it, false, Shapes::class.java.classLoader) }.getOrNull() }

    companion object {
        fun of(game: Game<*>): Shapes = of(game.serializer.descriptor) + Shapes(mapOf("rules.${game.folder}" to game.options.flatMap(::choices)))

        /** A game goes on by the rules it was dealt by, and one whose choice is gone by the default. What past games from before the [option] count as comes last, after a <. */
        private fun choices(option: RuleOption<*>): List<Part> {
            val before = when (val before = option.before) {
                is Before.As -> "${option.key}<${before.choice}"
                Before.Omitted -> "${option.key}<"
                null -> null
            }

            return (option.choices.map { "${option.key}=$it" } + listOfNotNull(before)).map { Part(listOf(it)) }
        }

        fun of(state: SerialDescriptor): Shapes {
            val all = mutableMapOf<String, List<Part>>()

            fun add(thing: SerialDescriptor) {
                check(thing.kind != PolymorphicKind.OPEN) { "${thing.serialName} could be anything: seal it, or say what it can be by OneOf" }
                if (thing.name in all) return

                // Of one that is sealed, the second says what it can be
                val whole = if (thing.kind == PolymorphicKind.SEALED) thing.getElementDescriptor(1) else thing
                val parts = when (thing.kind) {
                    StructureKind.CLASS, StructureKind.OBJECT -> whole.parts { at -> getElementDescriptor(at).type + if (isElementOptional(at)) "=" else "" }
                    PolymorphicKind.SEALED -> whole.parts { "" }.sortedBy { it.name }
                    SerialKind.ENUM -> whole.parts { "" }
                    else -> null
                }

                if (parts != null) all[thing.name] = parts
                if (thing.kind != SerialKind.ENUM) whole.elementDescriptors.forEach(::add)
            }
            add(state)

            return Shapes(all)
        }

        fun read(lines: List<String>) = Shapes(lines.map { it.split(' ') }.associate { parts -> parts.first() to parts.drop(1).map(Part::read) })

        private fun SerialDescriptor.parts(type: SerialDescriptor.(at: Int) -> String) = List(elementsCount) { at ->
            val former = getElementAnnotations(at).filterIsInstance<JsonNames>().flatMap { it.names.toList() }

            Part((listOf(getElementName(at)) + former).map { it.short }, type(at))
        }

        private val SerialDescriptor.type: String get() = when (kind) {
            StructureKind.LIST, StructureKind.MAP -> kind.toString().lowercase() + elementDescriptors.joinToString(",", "<", ">") { it.type }
            else -> name
        } + if (isNullable) "?" else ""

        private val SerialDescriptor.name: String get() = serialName.removeSuffix("?").short + arguments.let { if (it.isEmpty()) "" else it.joinToString(",", "<", ">") { of -> of.type } }

        /** What a thing that can be of any type is of, as a pile of cards. The library keeps that to itself, but a pair is of what it has. */
        private val SerialDescriptor.arguments: List<SerialDescriptor> get() = nonNullOriginal.run {
            if (serialName == "kotlin.Pair" || serialName == "kotlin.Triple") return elementDescriptors.toList()

            javaClass.methods.firstOrNull { it.name.startsWith("getTypeParameterDescriptors") }?.invoke(this) as Array<*>?
        }.orEmpty().map { it as SerialDescriptor }

        private val String.short get() = removePrefix(HOME).replace(' ', '_')
    }
}
