package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
class PixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

@Serializable
class PixelPoint(val x: Int, val y: Int)

/**
 * The picture of a [Tower] that is out, in pixels of that: from where to where it is always in sight, the opening of its [window], and what is behind that. There
 * are the [pictures] at a stop of the drum, one over another, with those of the next stop so far [beside] them, and two [numerals], drawn as the paths of an SVG
 * and so far [apart]. The [anchor] is a point of its axis that it gets up about, as its [rise] shows, and its [base] is a picture of its own. `tools/darktower.py` makes its file.
 */
@Serializable
class StandingTower(val width: Int, val height: Int, val top: Int, val bottom: Int, val window: PixelBox, val pictures: List<PixelBox>, val beside: Int, val numerals: List<String>, val apart: Int, val anchor: PixelPoint, val rise: Rise, val base: Base) {
    /**
     * So many [views] of it side by side, as the eye comes down from over its board, in pixels of those: how large each is, where its [anchor] is and how far that is [over]
     * the table, and how wide a [cell] of its board is. In its own picture it is so many times [larger].
     */
    @Serializable
    class Rise(val views: Int, val width: Int, val height: Int, val anchor: PixelPoint, val over: Float, val cell: Float, val larger: Float)

    /** How large the picture of its base is, in pixels of that, where its [keypad] is let into it, and where it is [under] the tower, in pixels of the tower's picture. */
    @Serializable
    class Base(val width: Int, val height: Int, val keypad: PixelBox, val under: PixelBox)

    companion object {
        /** For the page. */
        val written: String by lazy { resource("board/tower.json").decodeToString() }

        val measured: StandingTower by lazy { Json.decodeFromString(written) }
    }
}
