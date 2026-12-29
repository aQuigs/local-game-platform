package androidx.compose.foundation

import androidx.compose.ui.Modifier

/** Nothing here: on an iPhone, only a swipe from the very edge of its screen is the system's. */
fun Modifier.systemGestureExclusion(): Modifier = this
