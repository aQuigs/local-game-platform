plugins {
    id("gamenight.kotlin-module")
    // A network of this machine alone, for whatever is tested over one, and what a host that is not the app sends the page
    `java-test-fixtures`
}

dependencies {
    api(project(":transport:socket"))
    implementation(libs.kotlinx.serialization.json)

    testFixturesApi(testFixtures(project(":transport:socket")))
    testFixturesImplementation(libs.junit)
    testImplementation(testFixtures(project(":platform")))
}

// What the page may play, which a phone cannot list for itself: all but the music, and what only the app is heard by
val listRecordings = tasks.register("listRecordings") {
    val sounds = rootDir.resolve("sounds/raw")
    val list = layout.buildDirectory.file("recordings/recordings.txt")

    inputs.dir(sounds)
    outputs.file(list)
    doLast { list.get().asFile.writeText(sounds.list().orEmpty().filter { it.matches(Regex("(?!music_|card_|your_turn).*\\.ogg")) }.sorted().joinToString("\n")) }
}
tasks.processResources { from(listRecordings) { into("browser") } }

// Never among the main resources, which the app would then have beside its own of the same files
tasks.processTestFixturesResources {
    from(listOf("app/src/main/res/font", "app/src/main/res/drawable-nodpi", "app/src/main/res/raw", "sounds/raw").map(rootDir::resolve)) {
        exclude("music_*")
        into("media")
    }
}
