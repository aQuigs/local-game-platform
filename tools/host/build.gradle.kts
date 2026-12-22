plugins {
    id("gamenight.kotlin-module")
    application
}

dependencies {
    implementation(project(":games:catalog"))
    implementation(project(":transport:lan"))
    // For the page's pictures, fonts and recordings
    implementation(testFixtures(project(":transport:lan")))
    implementation(project(":transport:internet"))
    // Plays its own seat the way a guest run from the computer does
    implementation(project(":tools:guest"))
}

application {
    mainClass = "com.sqftware.gamenight.tools.host.MainKt"
    // Ktor logs through SLF4J, which would otherwise warn on every run that it has nowhere to log to
    applicationDefaultJvmArgs = listOf("-Dslf4j.internal.verbosity=ERROR")
}
