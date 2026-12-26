package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare

/** The box that goes around after a guess, on the board in place of the cards, with a slot for a chip that says yes and one for no. */
internal object AnswerBox {
    val box = PileId("box")
    val chip = PileId("chip")

    /** In the order of its slots, and of what is behind each. */
    private val answers = listOf(true, false)

    private val shut = Token(TokenSheet.ANSWERBOX.picture(0), "Answer Box")

    fun slot(isYes: Boolean) = PileId(if (isYes) "yes" else "no")

    private fun side(isYes: Boolean) = PileId(if (isYes) "said yes" else "said no")

    /** Closed, with a chip beside it for whoever it [isHere] with. Only who [answered] sees where their own went. */
    fun closed(isHere: Boolean, answered: Boolean?): List<PileView> =
        listOf(box(shut), pile(chip, "Chip", PieceKind.TOKEN, listOf(chip(0)).filter { isHere }, bare(1, 4, columns = 2, rows = 1))) + answers.mapIndexed { index, isYes ->
            val standing = chip(index + 1)

            pile(slot(isYes), if (isYes) "YES" else "NO", PieceKind.TOKEN, listOf(standing).filter { answered == isYes }, PilePlace.Cell(index + 1, 1, Shade.SPACE)).copy(turned = mapOf(0 to standing))
        }

    /** With so many chips on either side of it. */
    fun opened(yes: Int, no: Int): List<PileView> {
        val sides = answers.zip(listOf(yes, no)).mapIndexed { index, (isYes, count) ->
            val chips = Token(TokenSheet.ANSWERBOX.picture(1 + count), "$count ${if (isYes) "yes" else "no"}")

            pile(side(isYes), "", PieceKind.MODEL, listOf(chips).filter { count > 0 }, bare(index + 1, 1, columns = 1, rows = 3))
        }

        return listOf(box(Token(TokenSheet.ANSWERBOX.picture(1), "Open Answer Box", back = shut))) + sides
    }

    private fun box(token: Token) = pile(box, "", PieceKind.MODEL, listOf(token), bare(1, 1, columns = 2, rows = 3))

    private fun chip(picture: Int) = Token(TokenSheet.ANSWERCHIPS.picture(picture), "chip")
}
