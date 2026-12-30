package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PanelFaceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aPanelWithNoRoomLeftIsNotDrawn() {
        compose.show {
            Column {
                // A picture is taken of something
                PanelFace(Panel(PanelMake.PLAIN), timer = null, Modifier.size(20.dp))
                for (make in PanelMake.entries) {
                    PanelFace(Panel(make, "A"), timer = null, Modifier.size(20.dp, 0.dp))
                    PanelFace(Panel(make, "A"), timer = null, Modifier.size(0.dp, 1.dp))
                }
            }
        }

        compose.pixels()
    }
}
