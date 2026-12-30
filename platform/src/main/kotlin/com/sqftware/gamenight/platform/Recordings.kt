package com.sqftware.gamenight.platform


/** All that can be heard, first what a player misses most, as one back at a game at once. */
val allHeard: List<Heard> =
    (listOf(Cue.YOUR_TURN, Cue.TICK, Cue.GAME_OVER) + Cue.entries).distinct()

private fun takes(name: String, count: Int = 1) = List(count) { "${name}_${it + 1}" }

/** What it is heard by, any of them, since no two cards sound quite alike: files in sounds/raw, by their names alone. */
val Heard.recordings: List<String> get() = when (this) {
    is Softly -> what.recordings
    Cue.CARD_MOVED -> takes("card", 5)
    Cue.TILE_MOVED -> takes("tile", 4)
    Cue.CHECKER_MOVED -> takes("checker", 3)
    Cue.FLAP_MOVED -> takes("flap", 3)
    Cue.CHIPS_MOVED -> takes("chips", 6)
    Cue.COIN_MOVED -> takes("coin")
    Cue.GEM_MOVED -> takes("gem")
    Cue.PIN_MOVED -> takes("pin")
    Cue.STONE_MOVED -> takes("stone")
    Cue.MARBLE_MOVED -> takes("marble")
    Cue.HANDFUL_TAKEN -> takes("handful")
    Cue.PEN_USED -> takes("pen", 3)
    Cue.MARBLE_ROLLING -> takes("roll")
    Cue.GLASS_CLICKED -> takes("glass")
    Cue.BORDER_KNOCKED -> takes("border")
    Cue.MARBLES_PICKED_UP -> takes("pickup")
    Cue.WEIGHT_SLIDING -> takes("weight_slide")
    Cue.WEIGHTS_MET -> takes("weights")
    Cue.WEIGHT_FELL -> takes("gutter")
    Cue.DISC_SLIDING -> takes("disc_slide")
    Cue.DISCS_MET -> takes("disc_hit")
    Cue.DISC_FELL -> takes("alley_drop")
    Cue.CUE_STRUCK -> takes("cue_strike")
    Cue.RACK_SCATTERED -> takes("pool_break")
    Cue.BALLS_CLICKED -> takes("pool_click", 4)
    Cue.CUSHION_HIT -> takes("cushion", 3)
    Cue.BALL_POCKETED -> takes("pocket", 2)
    Cue.RING_STRUCK -> takes("ring_strike")
    Cue.RING_SLIDING -> takes("ring_slide")
    Cue.RINGS_MET -> takes("ring_click", 4)
    Cue.RIM_KNOCKED -> takes("ring_rim", 3)
    Cue.RING_POCKETED -> takes("ring_pocket", 2)
    Cue.PAPER_SLIDING -> takes("paper_slide")
    Cue.TIME_UP -> takes("time_up")
    Cue.TWANG -> takes("twang")
    Cue.FLICK -> takes("flick")
    Cue.LAND -> takes("land")
    Cue.SHOT -> takes("shot")
    Cue.TICK -> takes("tick")
    Cue.KNOCK -> takes("knock")
    Cue.BUST -> takes("bust")
    // It starts with a moment of silence, for the piece that took it to land
    Cue.PIECE_TAKEN -> takes("taken", 3)
    Cue.PIECE_TURNED -> takes("turned", 3)
    Cue.PIECE_DROPPED -> takes("dropped", 3)
    Cue.CHEER -> takes("cheer")
    Cue.NIGHTFALL -> takes("nightfall")
    Cue.DAWN -> takes("dawn")
    Cue.DIE_ROLLED -> takes("die", 3)
    Cue.DICE_ROLLED -> takes("dice", 3)
    // Each starts with a moment of silence, for the card that brought it about to be heard first
    Cue.YOUR_TURN -> listOf("your_turn")
    Cue.GAME_OVER -> listOf("game_over")
}

/** The pieces of the app's music, of which one plays after another. */
val Mood.pieces: List<String> get() = when (this) {
    Mood.CALM -> listOf("music_bossa", "music_lofi", "music_piano")
    Mood.INTENSE -> listOf("music_rock", "music_chase", "music_wardrums", "music_phantom", "music_overtime")
}
