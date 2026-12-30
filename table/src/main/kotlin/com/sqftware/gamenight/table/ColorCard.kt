package com.sqftware.gamenight.table


/** The cards on a table: [PLAYING] cards, as its host likes them to look, or [PrintedCard]s as one deck of them is printed. */
enum class Deck(
    /** Whether what tells a card from others is not in its corners, so that another beside it must not lie on it. */
    val isAllFace: Boolean = false,

    /** Whether the file of its pictures is an SVG. */
    val isDrawn: Boolean = false,

    /** How much of a card, from its top, is its name, which stays in view over what is to be read on its back. */
    val head: Float = 0f,
) {
    PLAYING,

    /** Who someone in a village secretly is. */
    VILLAGE(isAllFace = true, isDrawn = true),

    /** What sets of cards to finish, each by its name in poker over an example of it. */
    GOALS(isAllFace = true, isDrawn = true, head = 43 / 140f),
}
