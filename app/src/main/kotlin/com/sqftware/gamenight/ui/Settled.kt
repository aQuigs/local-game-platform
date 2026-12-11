package com.sqftware.gamenight.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay

const val SETTLE_MILLIS = 400L

/** Whether this has been on screen a moment. Until then, a tap already on its way to what was there should land on nothing. */
@Composable
fun rememberSettled(): Boolean = produceState(initialValue = false) {
    delay(SETTLE_MILLIS)
    value = true
}.value
