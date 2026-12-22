plugins {
    id("gamenight.kotlin-module")
    // A network of this machine alone, for whatever is tested over one
    `java-test-fixtures`
}

dependencies {
    api(project(":transport:socket"))
    implementation(libs.kotlinx.serialization.json)

    testFixturesApi(testFixtures(project(":transport:socket")))
    testFixturesImplementation(libs.junit)
    testImplementation(testFixtures(project(":platform")))
}

// The app has these as Android resources, which a page cannot be served from
tasks.processResources {
    from(listOf("font", "drawable-nodpi").map { rootDir.resolve("app/src/main/res/$it") }) {
        into("browser")
    }
    from(rootDir.resolve("sounds/raw")) {
        include("die_*.ogg", "dice_*.ogg", "tile_*.ogg", "checker_*.ogg", "chips_*.ogg", "flap_*.ogg", "pen_*.ogg", "tray_*.ogg", "wheel_*.ogg", "claves_*.ogg", "bag_*.ogg", "time_up_*.ogg", "buzzer_*.ogg", "click_*.ogg", "twang_*.ogg", "pigs_*.ogg", "coin_*.ogg", "gem_*.ogg", "marble_*.ogg", "clack_*.ogg", "chomp_*.ogg", "ball_*.ogg", "rattle_*.ogg", "balls_*.ogg", "flapper_*.ogg", "rolling_*.ogg", "pull_*.ogg", "drop_*.ogg", "pour_*.ogg", "loose_*.ogg", "held_*.ogg", "sprung_*.ogg", "press_*.ogg", "flip_*.ogg", "flick_*.ogg", "slide_*.ogg", "paper_slide_*.ogg", "land_*.ogg", "shot_*.ogg", "roll_*.ogg", "glass_*.ogg", "border_*.ogg", "pickup_*.ogg", "pin_*.ogg", "pop_*.ogg", "stone_*.ogg", "blast_*.ogg", "handful_*.ogg", "knock_*.ogg", "bust_*.ogg", "cheer_*.ogg", "nightfall_*.ogg", "dawn_*.ogg", "taken_*.ogg", "turned_*.ogg", "dropped_*.ogg", "tower_*.ogg", "tick_*.ogg", "clockwork_*.ogg", "steel_roll_*.ogg", "puck_roll_*.ogg", "wall_tick_*.ogg", "hole_drop_*.ogg", "hook_*.ogg", "clatter_*.ogg", "spill_*.ogg", "lens_*.ogg", "razz_*.ogg", "tap_*.ogg", "block_*.ogg", "stuck_*.ogg", "cube_*.ogg", "crash_*.ogg", "snap_*.ogg", "rim_*.ogg", "cage_*.ogg", "bounce_*.ogg", "chute_roll_*.ogg", "bugle_*.ogg", "bell_*.ogg", "hooves_*.ogg", "crowd_*.ogg", "slot_*.ogg", "cash_*.ogg", "green_*.ogg", "game_over.ogg", "weight_slide_*.ogg", "weights_*.ogg", "gutter_*.ogg", "disc_slide_*.ogg", "disc_hit_*.ogg", "alley_drop_*.ogg")
        into("browser")
    }
}
