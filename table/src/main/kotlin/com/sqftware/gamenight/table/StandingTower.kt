package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
class PixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * The picture of a [Tower] that is out, in pixels of that: from where to where it is always in sight, the opening of its [window], and what is behind that. There
 * are the [pictures] at a stop of the drum, one over another, with those of the next stop so far [beside] them, and two [numerals], drawn as the paths of an SVG
 * and so far [apart]. `tools/darktower.py` makes its file.
 */
@Serializable
class StandingTower(val width: Int, val height: Int, val top: Int, val bottom: Int, val window: PixelBox, val pictures: List<PixelBox>, val beside: Int, val numerals: List<String>, val apart: Int) {
    companion object {
        /** For the page. */
        val written: String by lazy { resource("board/tower.json").readText() }

        val measured: StandingTower by lazy { Json.decodeFromString(written) }
    }
}
