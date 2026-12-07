package com.sqftware.gamenight.platform

/** Makes no sound, and tells a test what its player would have heard and felt. */
class TestCues : Cues {
    val heard = mutableListOf<Cue>()
    val felt = mutableListOf<Cue>()

    override fun sound(cue: Cue) {
        heard += cue
    }

    override fun vibrate(cue: Cue) {
        felt += cue
    }
}
