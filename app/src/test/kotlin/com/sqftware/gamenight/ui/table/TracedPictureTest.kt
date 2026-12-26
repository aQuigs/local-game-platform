package com.sqftware.gamenight.ui.table

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PoolMake
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TracedPictureTest {
    /** As the app would close where Android refuses one. */
    @Test
    fun androidTakesEveryShaderThatThePageHasToo() {
        for (shader in listOf(IceTray.shader) + Lane.Bed.entries.map { it.shader } + PoolMake.entries.map { it.shader } + PocketMake.entries.map { it.shader }) traced(shader)
    }
}
