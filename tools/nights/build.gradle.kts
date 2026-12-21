import java.time.Duration

plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    testImplementation(project(":games:catalog"))
    testImplementation(testFixtures(project(":transport:lan")))
    testImplementation(testFixtures(project(":platform")))
    testImplementation(libs.kotlinx.serialization.json)
}

tasks.withType<Test>().configureEach {
    // Still compiled, as they forward all that a game has
    enabled = !providers.gradleProperty("quick").isPresent
    // A night keeps all that its phones were sent, which is a lot when a game with a big board goes on and on
    maxHeapSize = "1g"
    if (providers.environmentVariable("CI").isPresent) {
        // By the end of a CI job nothing else runs beside these, so they take the whole machine, for more nights at once
        maxParallelForks = 2
        maxHeapSize = "2g"
        jvmArgs("-XX:-UseSerialGC", "-XX:+UseParallelGC")
    } else {
        // However many nights are played, the rest of the machine has work of its own to do, such as running an emulator
        jvmArgs("-XX:ActiveProcessorCount=2")
    }
    // Every game in the catalog plays its nights here, so a run grows with each game added, past the limit a hung test is given
    timeout = Duration.ofMinutes(15)
    // So that a run is a fresh one whenever what it is asked to play changes
    listOf("NIGHTS", "FIRST_NIGHT").forEach { inputs.property(it, providers.environmentVariable(it).orElse("")) }
    // These play every game, and a game added changes which one most nights play, by which they take a minute more or less
    // than before: on a slow CI runner they had come to the 10 minutes that every other module gets
    timeout = Duration.ofMinutes(20)
    // As many nights as were asked for take as long as they take
    if (providers.environmentVariable("NIGHTS").isPresent) {
        testLogging.showStandardStreams = true
        timeout.unset()
    }
}
