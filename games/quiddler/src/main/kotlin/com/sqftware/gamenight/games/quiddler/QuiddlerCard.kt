package com.sqftware.gamenight.games.quiddler

import com.sqftware.gamenight.cards.decksFor
import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.ScannedCard

/** How many cards there are of each letter or two, and the points printed on them. */
private val PRINTED = """
    A 10 2, B 2 8, C 2 8, D 4 5, E 12 2, F 2 6, G 4 6, H 2 7, I 8 2, J 2 13, K 2 8, L 4 3, M 2 5, N 6 5, O 8 2, P 2 6, Q 2 15, R 6 5,
    S 4 3, T 6 3, U 6 4, V 2 11, W 2 10, X 2 12, Y 4 4, Z 2 14, CL 2 10, ER 2 7, IN 2 7, QU 2 9, TH 2 9
""".trim().split(Regex(",\\s+")).map { it.split(' ') }

private val worth = PRINTED.associate { (letters, _, points) -> card(letters) to points.toInt() }

private val pack: List<ScannedCard> = PRINTED.flatMap { (letters, copies) -> List(copies.toInt()) { card(letters) } }

/** As many packs as so many [players] need, each enough for all that it is meant for. */
internal fun packFor(players: Int): List<ScannedCard> = List(decksFor(players, Quiddler.usualMost)) { pack }.flatten()

/** The card with these [letters], one or two capitals. */
internal fun card(letters: String) = ScannedCard(CardSet.QUIDDLER, letters.lowercase(), letters)

internal fun cards(letters: String) = letters.split(' ').map(::card)

internal val ScannedCard.points: Int get() = worth.getValue(this)

internal val List<ScannedCard>.points: Int get() = sumOf { it.points }

/** What these cards spell, one after another. */
internal val List<ScannedCard>.spelled: String get() = joinToString("") { it.name }
