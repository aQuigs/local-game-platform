plugins {
    id("gamenight.kotlin-module")
}

// What every game asks of the app and the page in its own testAcrossDevices is the module's main code, and its tests ask of what no game has
dependencies {
    api(testFixtures(project(":table")))
    api(testFixtures(project(":transport:lan")))
    implementation(libs.kotlinx.serialization.json)
}

tasks.withType<Test>().configureEach {
    // Still compiled, as they go through every kind of move and piece
    enabled = !providers.gradleProperty("quick").isPresent
}
