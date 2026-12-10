package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Something that lies on a table. */
@Serializable
sealed interface Piece

/**
 * What every piece of a pile is, which can be told even from those whose faces are not seen. One that is rolled, to one of [faces],
 * is so where it lies, and others move from pile to pile.
 */
enum class PieceKind(val faces: List<Piece> = emptyList()) {
    CARD,
    DIE(Die.faces.map(::Die)),
    ;

    val isRolled: Boolean get() = faces.isNotEmpty()
}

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
