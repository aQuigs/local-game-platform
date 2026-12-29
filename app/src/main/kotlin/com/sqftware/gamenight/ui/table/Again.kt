package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.MarkSize

/** The way to see the last move again, by a touch on its mark, which is grayed unless it [isLive], and whether that [isOn] now. */
class Again(val isOn: Boolean, val isLive: Boolean, val onTouch: () -> Unit)

/** What lies over all of something that is only looked at for a while, where any touch, or a way back, [ends][onEnd] that and does nothing else. It is [called] so aloud. */
@Composable
internal fun EndedByTouch(called: String, onEnd: () -> Unit) {
    BackHandler(onBack = onEnd)
    Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = called, onClick = onEnd))
}

/** Says that the table shows the last move again, where its marks are at any other time: [isUpright], by the icon of its mark, as words would lie over the table. */
@Composable
internal fun ReplaySign(isUpright: Boolean) = Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
    if (isUpright) {
        Column(Modifier.width(MarkSize).padding(vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_replay), stringResource(R.string.table_replay), Modifier.size(16.dp))
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, Modifier.size(16.dp))
        }
    } else {
        Row(Modifier.height(MarkSize).padding(horizontal = 10.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Text(stringResource(R.string.table_replay), style = MaterialTheme.typography.labelLarge)
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, Modifier.size(16.dp))
        }
    }
}
