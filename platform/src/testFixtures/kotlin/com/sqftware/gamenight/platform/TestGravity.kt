package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.MutableStateFlow

/** Held however a test says, on its back to start with. */
class TestGravity : Gravity {
    override val up = MutableStateFlow(Gravity.Up(0f, 0f, 1f))
}
