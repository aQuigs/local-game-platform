package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Something that lies on a table. */
@Serializable
sealed interface Piece

/** What every piece of a pile is, which can be told even from those whose faces are not seen. */
enum class PieceKind { CARD, DIE }

@Serializable
@SerialName("die")
data class Die(val face: Int) : Piece {
    init {
        require(face in faces) { "A die has no $face" }
    }

    companion object {
        val faces = 1..6
    }
}
