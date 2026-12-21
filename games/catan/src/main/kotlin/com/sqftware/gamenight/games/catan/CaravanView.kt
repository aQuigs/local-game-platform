package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

internal val oasisToken = Token(TokenSheet.OASIS.picture(0), Terrain.OASIS.title)

/** Which faces right, or left where the corner it comes [to] is. */
private fun camel(on: Side, to: Corner) = if (to.x < on.other(to).x) camelToken.copy(picture = TokenSheet.CAMELS.picture(1)) else camelToken

internal val camelToken = Token(TokenSheet.CAMELS.picture(0), "Camel")

/** What says where the votes of that [color] are. */
internal fun voteToken(color: Color) = circleToken(color, "vote")

/** The camels on the paths, each facing the way its caravan goes, with where the next may go while that is voted on, and how many are yet to come. */
internal fun CatanState.caravanPiles(own: Caravans): List<PileView> {
    val votes = (phase as? Vote)?.sides.orEmpty().entries.groupBy({ it.value }, { voteToken(color(it.key)) })
    val next = if (phase is Leading) own.places(island).mapValues { (on, to) -> camel(on, to) } else emptyMap()

    return paths(votes + own.camels.mapValues { (on, to) -> listOf(camel(on, to)) }, would = next) + counted(Piles.camels, camelToken, own.left, PileLayout.STACK, frame.won)
}
