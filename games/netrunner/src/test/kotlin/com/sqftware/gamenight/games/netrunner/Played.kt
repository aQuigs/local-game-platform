package com.sqftware.gamenight.games.netrunner

import kotlin.random.Random

/** Something a side may do, and the table after it. */
internal class Way(val by: Side, val what: Any, val then: () -> Table)

/** All that someone can do now, the picks of an identity included, or the one thing that goes on by itself. */
internal fun Table.ways(): List<Way> = when {
    opening != null -> waitsFor.flatMap { side -> identities(side).map { Way(side, it) { picked(it) } } }
    asked != null -> asked.question.options.map { Way(asked.question.by ?: turn.side, it) { afterAnswer(it) } }
    else -> actions().map { Way(turn.side, it) { after(it) } }
}

internal fun identities(side: Side): List<Card> = allCards.filter { it.kind == Kind.IDENTITY && it.side == side }

internal val pairs: List<Pair<Card, Card>> get() = identities(Side.CORP).flatMap { corp -> identities(Side.RUNNER).map { corp to it } }

/** How someone plays: at random, but for how much they like to do some things. */
internal enum class Style(val likes: (Table, Way) -> Int) {
    ANYHOW({ _, _ -> 1 }),

    /** The Corp builds and scores, and the Runner builds and runs little, so that games go long. */
    STEADY({ table, way ->
        when (val what = way.what) {
            is Action.Scores -> 200
            is Action.Advances -> if (table[what.number]?.card?.kind == Kind.AGENDA) 60 else 2
            is Action.Installs, is Action.Rezzes, is Action.Plays, is Action.Uses, is Pick.It, is Pick.Breaks -> 8
            is Action.Runs -> 1
            Pick.Word("Jack out"), Pick.Word("Leave it"), Pick.Word("Let it happen") -> 1
            else -> 4
        }
    }),

    /** The Runner stays away, and the Corp never scores, until its cards are gone. */
    IDLE({ _, way -> if (way.what is Action.Runs || way.what is Action.Scores || way.what is Action.Advances || (way.what as? Action.Plays)?.card?.id == "scorched_earth") 0 else 1 }),
}

/** Every table of a game between them, to its end, each with what was done to come there. */
internal fun played(corp: Card, runner: Card, seed: Long, style: Style, most: Int = 20_000): Sequence<Pair<Any?, Table>> {
    val random = Random(seed)

    return generateSequence<Pair<Any?, Table>>(null to opened(seed).picked(corp).picked(runner)) { (_, table) ->
        if (table.end != null) return@generateSequence null
        val ways = table.ways()
        val likes = ways.map { style.likes(table, it) }
        val way = if (likes.sum() == 0) ways.random(random) else random.nextInt(likes.sum()).let { at -> ways[likes.runningReduce(Int::plus).indexOfFirst { it > at }] }

        way.what to way.then()
    }.take(most)
}
