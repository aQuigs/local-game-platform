plugins {
    id("gamenight.kotlin-module")
    id("org.jetbrains.kotlin.plugin.serialization")
    // The contract every game must pass runs from each game module's tests
    `java-test-fixtures`
}

dependencies {
    // Moves and views can be written down, to cross between devices
    implementation(libs.kotlinx.serialization.core)

    testFixturesApi(libs.junit)
    testFixturesImplementation(libs.kotlinx.serialization.core)
    testImplementation(libs.kotlinx.serialization.json)
}
