plugins {
    id("gamenight.kotlin-module")
}

// The nights that every game plays in its own testAcrossDevices are the module's main code, and its tests are of how a night is played
dependencies {
    api(testFixtures(project(":transport:lan")))
    api(testFixtures(project(":platform")))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(project(":games:boggle"))
    testImplementation(project(":games:pickup"))
    testImplementation(project(":games:scattergories"))
    testImplementation(project(":games:shutthebox"))
}

tasks.withType<Test>().configureEach {
    // Still compiled, as they forward all that a game has
    enabled = !providers.gradleProperty("quick").isPresent
}
