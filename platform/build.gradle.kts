plugins {
    id("gamenight.shared-module")
    id("org.jetbrains.kotlin.plugin.serialization")
    // Lines and neighbors with no network under them, for the tests of every module that plays across devices
    `java-test-fixtures`
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":table"))
        // A seat follows its game as a flow of snapshots
        api(libs.kotlinx.coroutines.core)
        // The failures of a line, which are Java's own on Android
        api(libs.kotlinx.io.core)
        // What crosses between devices is written as JSON, which a browser can read too
        implementation(libs.kotlinx.serialization.json)
    }
}

dependencies {
    testFixturesApi(testFixtures(project(":table")))
    testFixturesApi(libs.kotlinx.coroutines.test)
}
