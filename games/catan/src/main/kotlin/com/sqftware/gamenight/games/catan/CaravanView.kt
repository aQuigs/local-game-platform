package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

internal val oasisToken = Token(TokenSheet.OASIS.picture(0), Terrain.OASIS.title)

/** One that faces right, or left where the corner it comes [to] is. */
private fun camel(on: Side, to: Corner) = if (to.x < on.other(to).x) camelToken.copy(picture = TokenSheet.CAMELS.picture(1)) else camelToken

internal val camelToken = Token(TokenSheet.CAMELS.picture(0), "Camel")

/** What says where the votes of that [color] are, which lies on a road there. */
internal fun voteToken(color: Color) = discToken(color, "vote")

/** The camels on the paths, each facing the way its caravan goes, a faint one wherever else the next may go while that is voted on, and how many are yet to come. */
internal fun CatanState.caravanPiles(own: Caravans): List<PileView> {
    val votes = (phase as? Vote)?.sides.orEmpty().entries.groupBy({ it.value }, { voteToken(color(it.key)) })
    val next = (phase as? Vote)?.places(this).orEmpty().mapValues { (on, to) -> camel(on, to) }

    return (next - votes.keys).map { (on, camel) -> pile(Piles.next(on), "Next camel", camel, frame.next(on)).copy(faded = setOf(0)) } +
        paths(votes + own.camels.mapValues { (on, to) -> listOf(camel(on, to)) }, would = if (phase is Leading) next else emptyMap()) +
        counted(Piles.camels, camelToken, own.left, PileLayout.STACK, frame.won)
}
