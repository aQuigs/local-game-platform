package com.sqftware.gamenight.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PictureTest {
    @Test
    fun aDrawingIsPaintedWithItsGradientsCutsAndOpacities() {
        val pixels = imageOf(
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="60" height="10">
            <linearGradient id="a" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="10" y2="0"><stop offset="0.5" stop-color="#ff0000"/><stop offset="0.5" stop-color="#0000ff"/></linearGradient>
            <radialGradient id="c" gradientUnits="userSpaceOnUse" cx="45" cy="10" r="5" gradientTransform="scale(1 0.5)"><stop offset="0.9" stop-color="#ff0000"/><stop offset="0.9" stop-color="#0000ff"/></radialGradient>
            <clipPath id="b"><path d="M10 0h5v10h-5z"/></clipPath>
            <path fill="url(#a)" d="M0 0h10v10h-10z"/>
            <path fill="#00ff00" clip-path="url(#b)" d="M10 0h10v10h-10z"/>
            <path fill="#ffffff" fill-opacity=".5" d="M20 0h10v10h-10z"/>
            <path fill="none" stroke="#ffffff" stroke-width="4" stroke-dasharray="4 20" d="M30 5h10"/>
            <path fill="url(#c)" d="M40 0h10v10h-10z"/>
            <path fill="none" stroke="#ffffff" stroke-width="8" stroke-linecap="round" d="M55 5h1"/>
            </svg>
            """,
        ).toPixelMap()

        assertEquals(listOf(Color.Red, Color.Blue), listOf(2, 7).map { pixels[it, 5] })
        assertEquals(listOf(Color.Green, Color.Transparent), listOf(12, 17).map { pixels[it, 5] })
        assertEquals(0.5f, pixels[25, 5].alpha, 0.01f)
        assertEquals(listOf(Color.White, Color.Transparent, Color.Transparent), listOf(32 to 5, 32 to 9, 38 to 5).map { (x, y) -> pixels[x, y] })
        assertEquals(listOf(Color.Red, Color.Red, Color.Blue), listOf(45 to 5, 48 to 5, 45 to 8).map { (x, y) -> pixels[x, y] })
        assertEquals(listOf(Color.White, Color.Transparent), listOf(52 to 5, 51 to 1).map { (x, y) -> pixels[x, y] })
    }
}
