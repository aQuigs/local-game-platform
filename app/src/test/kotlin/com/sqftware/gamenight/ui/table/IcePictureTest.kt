package com.sqftware.gamenight.ui.table

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IcePictureTest {
    /** Android refuses what a browser takes, as by its limit on how long a shader may be with its loops written out, and the app would close there. */
    @Test
    fun androidTakesTheShaderThatDrawsTheIce() {
        IcePicture()
    }
}
