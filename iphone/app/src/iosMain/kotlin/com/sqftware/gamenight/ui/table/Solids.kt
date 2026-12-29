package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.channels.ReceiveChannel

/** Nothing yet: the trap is the one board that is drawn with OpenGL. */
@Composable
internal fun Solids(sights: ReceiveChannel<SolidSight>, large: IntSize, modifier: Modifier, fresh: () -> Unit) = Box(modifier)
