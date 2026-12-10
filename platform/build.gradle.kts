plugins {
    id("gamenight.kotlin-module")
    id("org.jetbrains.kotlin.plugin.serialization")
    // Lines and neighbors with no network under them, for the tests of every module that plays across devices
    `java-test-fixtures`
}

dependencies {
    api(project(":table"))
    // A seat follows its game as a flow of snapshots
    api(libs.kotlinx.coroutines.core)
    // What crosses between devices is written as JSON, which a browser can read too
    implementation(libs.kotlinx.serialization.json)

    testFixturesApi(testFixtures(project(":table")))
    testFixturesApi(libs.kotlinx.coroutines.test)
}
