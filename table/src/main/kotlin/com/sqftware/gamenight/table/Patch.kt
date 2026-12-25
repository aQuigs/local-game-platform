package com.sqftware.gamenight.table

/**
 * A patch of cloth in this [shape], which costs its [price] in buttons and so much [time], as its tag says, and has some [buttons] sewn on. Its picture is [at]
 * so many squares from the left and the top of `patches.webp`. Its back is that mirrored but for what its tag says, which is as far along in
 * `patchtags.webp`.
 * Devices tell each other of one by its place among these, so it keeps that.
 */
enum class Patch(val shape: Polyomino, val price: Int, val time: Int, val buttons: Int, val at: Pair<Int, Int>) {
    MEDALLIONS(Polyomino.X7, 1, 4, 1, 0 to 0),
    SQUARES(Polyomino.X8, 5, 3, 1, 5 to 0),
    OGEES(Polyomino.X6, 0, 3, 1, 9 to 0),
    VINES(Polyomino.T5, 5, 5, 2, 13 to 0),
    PLAID(Polyomino.W6, 8, 6, 3, 16 to 0),
    TRELLIS(Polyomino.T6, 7, 2, 2, 0 to 3),
    SUNFLOWERS(Polyomino.Z6, 1, 2, 0, 4 to 3),
    LILACS(Polyomino.F6, 2, 1, 0, 8 to 3),
    PINSTRIPES(Polyomino.H7, 2, 3, 0, 12 to 3),
    WAVES(Polyomino.L4, 4, 6, 2, 15 to 3),
    DAISIES(Polyomino.L4, 4, 2, 1, 17 to 3),
    SCALES(Polyomino.W, 10, 4, 3, 0 to 6),
    ROSETTES(Polyomino.Y6, 3, 6, 2, 3 to 6),
    BUTTERCUPS(Polyomino.X, 5, 4, 2, 6 to 6),
    LINEN(Polyomino.P, 2, 2, 0, 9 to 6),
    ARGYLE(Polyomino.U, 1, 2, 0, 11 to 6),
    VALENTINES(Polyomino.T4, 2, 2, 0, 13 to 6),
    CANDY_STRIPES(Polyomino.S4, 7, 6, 3, 15 to 6),
    PEACHES(Polyomino.S4, 3, 2, 1, 17 to 6),
    SNOWFLAKES(Polyomino.L5, 10, 3, 2, 0 to 9),
    PETALS(Polyomino.N, 2, 3, 1, 4 to 9),
    POLKA_DOTS(Polyomino.S6, 4, 2, 0, 8 to 9),
    PINWHEELS(Polyomino.P6, 10, 5, 3, 12 to 9),
    CIRCLES(Polyomino.V3, 1, 3, 0, 16 to 9),
    LILIES(Polyomino.M6, 7, 4, 2, 0 to 11),
    TILES(Polyomino.U6, 1, 5, 1, 4 to 11),
    SPECKLES(Polyomino.Y, 3, 4, 1, 8 to 11),
    RINGS(Polyomino.V3, 3, 1, 0, 12 to 11),
    RIBBONS(Polyomino.O4, 6, 5, 2, 14 to 11),
    DIAMONDS(Polyomino.I5, 7, 1, 1, 0 to 13),
    MOSS(Polyomino.I4, 3, 3, 1, 5 to 13),
    HEARTS(Polyomino.I3, 2, 2, 0, 9 to 13),
    LEAVES(Polyomino.I2, 2, 1, 0, 12 to 13),

    /** The only one of a single square, which has no price: it comes from the time board. */
    LEATHER(Polyomino.I1, 0, 0, 0, 14 to 13),
}
