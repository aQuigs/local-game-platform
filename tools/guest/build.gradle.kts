plugins {
    id("gamenight.kotlin-module")
    application
}

dependencies {
    // Not only used here: the host run from the computer plays its seat through this module, in the cards' own types
    api(project(":cards"))
    implementation(project(":transport:lan"))

    testImplementation(project(":games:shithead"))
    testImplementation(project(":games:war"))
    testImplementation(testFixtures(project(":platform")))
    testImplementation(testFixtures(project(":transport:lan")))
}

application {
    mainClass = "com.sqftware.gamenight.tools.guest.MainKt"
    // Ktor logs through SLF4J, which would otherwise warn on every run that it has nowhere to log to
    applicationDefaultJvmArgs = listOf("-Dslf4j.internal.verbosity=ERROR")
}
