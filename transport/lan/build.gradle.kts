plugins {
    id("gamenight.kotlin-module")
    // A network of this machine alone, for whatever is tested over one
    `java-test-fixtures`
}

dependencies {
    api(project(":transport:socket"))

    testFixturesApi(testFixtures(project(":transport:socket")))
    testImplementation(testFixtures(project(":platform")))
}

// The app has these as Android resources, which a page cannot be served from
tasks.processResources {
    from(rootDir.resolve("app/src/main/res/font")) {
        into("browser")
    }
    from(rootDir.resolve("sounds/raw")) {
        include("dice_*.ogg", "tile_*.ogg", "checker_*.ogg", "flap_*.ogg", "pigs_*.ogg", "knock_*.ogg", "bust_*.ogg", "taken_*.ogg", "turned_*.ogg", "dropped_*.ogg", "game_over.ogg")
        into("browser")
    }
    from(rootDir.resolve("pictures/drawable-nodpi")) { into("browser") }
}
