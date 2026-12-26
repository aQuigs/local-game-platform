plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    testImplementation(project(":games:catalog"))
    testImplementation(testFixtures(project(":table")))
    testImplementation(testFixtures(project(":transport:lan")))
    testImplementation(libs.kotlinx.serialization.json)
}

tasks.withType<Test>().configureEach {
    // Still compiled, as they go through every kind of move and piece
    enabled = !providers.gradleProperty("quick").isPresent
    maxHeapSize = "1g"
}
