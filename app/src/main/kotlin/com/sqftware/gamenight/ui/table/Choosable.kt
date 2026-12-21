package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How large what is [Choosable] is to touch, where there is room. */
internal val Touchable = 48.dp

/** One of several faces of which one is chosen. While that [isChosen], a ring as round as its [corner] goes around it. */
@Composable
internal fun Choosable(isChosen: Boolean, corner: Dp, modifier: Modifier, onChoose: () -> Unit, face: @Composable (ring: Modifier) -> Unit) {
    val ring = if (isChosen) Modifier.ringed(Ring * 2, LocalTableColors.current.playable, corner) else Modifier

    Box(modifier.selectable(isChosen, role = Role.RadioButton, onClick = onChoose), Alignment.Center) { face(ring) }
}
