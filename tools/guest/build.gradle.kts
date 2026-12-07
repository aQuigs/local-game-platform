plugins {
    id("gamenight.kotlin-module")
    application
}

dependencies {
    implementation(project(":cards"))
    implementation(project(":transport:lan"))

    testImplementation(project(":games:shithead"))
    testImplementation(project(":games:war"))
    testImplementation(testFixtures(project(":platform")))
}

application {
    mainClass = "com.sqftware.gamenight.tools.guest.MainKt"
    // Ktor logs through SLF4J, which would otherwise warn on every run that it has nowhere to log to
    applicationDefaultJvmArgs = listOf("-Dslf4j.internal.verbosity=ERROR")
}
