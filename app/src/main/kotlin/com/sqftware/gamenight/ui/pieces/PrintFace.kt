package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalResources
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Print
import kotlin.math.min

private val sheets = mapOf(
    Deck.COURT to R.drawable.court,
    Deck.LOYALTY to R.drawable.loyalty,
    Deck.MISSION to R.drawable.mission,
    Deck.TABLEAU to R.drawable.tableau,
    Deck.VILLAGE to R.drawable.village,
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
).mapValues { (deck, id) -> (Print.sheets.getValue(deck).size + 1).let { PictureSheet(id, columns = min(it, Print.ACROSS), rows = (it + Print.ACROSS - 1) / Print.ACROSS, room = 1f) } }

/** The whole of a card of [deck], or with no [print] its back. */
@Composable
internal fun BoxScope.PrintFace(deck: Deck, print: Print?) {
    val sheet = sheets.getValue(deck)
    val picture = sheet.read(LocalResources.current)
    val prints = Print.sheets.getValue(deck)

    Box(Modifier.matchParentSize().drawBehind { with(sheet) { draw(picture, if (print == null) prints.size else prints.indexOf(print)) } })
}
