plugins {
    id("gamenight.kotlin-module")
    id("org.jetbrains.kotlin.plugin.serialization")
    // The contract every game must pass runs from each game module's tests
    `java-test-fixtures`
}

dependencies {
    // A seat follows its game as a flow of snapshots
    api(libs.kotlinx.coroutines.core)
    // What crosses between devices is written as JSON, which a browser can read too
    api(libs.kotlinx.serialization.json)

    testFixturesApi(libs.junit)
    testFixturesApi(libs.kotlinx.coroutines.test)
}
