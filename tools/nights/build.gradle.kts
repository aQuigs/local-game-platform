plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    testImplementation(project(":games:war"))
    testImplementation(project(":games:shithead"))
    testImplementation(testFixtures(project(":transport:lan")))
    testImplementation(testFixtures(project(":platform")))
}

tasks.withType<Test>().configureEach {
    // However many nights are played, the rest of the machine has work of its own to do, such as running an emulator
    jvmArgs("-XX:ActiveProcessorCount=2")
    // So that a run is a fresh one whenever what it is asked to play changes
    listOf("NIGHTS", "FIRST_NIGHT").forEach { inputs.property(it, providers.environmentVariable(it).orElse("")) }
    testLogging.showStandardStreams = providers.environmentVariable("NIGHTS").isPresent
}
