package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Print

private val sheets = mapOf(
    Deck.COURT to R.drawable.court,
    Deck.LOYALTY to R.drawable.loyalty,
    Deck.MISSION to R.drawable.mission,
    Deck.TABLEAU to R.drawable.tableau,
    Deck.CAMELOT to R.drawable.camelot,
    Deck.QUEST to R.drawable.quest,
    Deck.REGALIA to R.drawable.regalia,
    Deck.WEIMAR to R.drawable.weimar,
    Deck.ARTICLES to R.drawable.articles,
    Deck.BALLOTS to R.drawable.ballots,
    Deck.VILLAGE to R.raw.village,
    Deck.CAREER to R.drawable.career,
    Deck.SALARY to R.drawable.salary,
    Deck.HOME to R.drawable.home,
    Deck.STOCK to R.drawable.stock,
    Deck.PAPER to R.drawable.paper,
    Deck.NOISE to R.drawable.noise,
    Deck.PACE to R.drawable.pace,
    Deck.CANDY to R.drawable.candy,
    Deck.RESOURCE to R.drawable.resource,
    Deck.DEVELOPMENT to R.drawable.development,
    Deck.PROGRESS to R.drawable.progress,
    Deck.INVASION to R.drawable.invasion,
    Deck.TRADERS to R.raw.traders,
    Deck.EVENT to R.raw.event,
    Deck.GOALS to R.raw.goals,
).mapValues { (deck, id) -> Print.sheet(deck).let { (across, down) -> PictureSheet(id, across, down) } }

/** The whole of a card of [deck], or with no [print] its back. */
@Composable
internal fun BoxScope.PrintFace(deck: Deck, print: Print?) {
    val prints = Print.sheets.getValue(deck)

    Box(Modifier.matchParentSize().pictured(sheets.getValue(deck), if (print == null) prints.size else prints.indexOf(print)))
}
