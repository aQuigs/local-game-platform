package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** What [pieces] that lie like this are called, and what they are [worth], or with none to show, what is called that. */
@Serializable
data class Worth(val name: String, val worth: String, val kind: PieceKind, val pieces: List<Piece>)
