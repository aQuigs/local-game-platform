plugins {
    id("gamenight.shared-module")
    id("org.jetbrains.kotlin.plugin.serialization")
    // The contract every game must pass runs from each game module's tests
    `java-test-fixtures`
}

kotlin {
    sourceSets.commonMain.dependencies {
        // Moves and views can be written down, to cross between devices, and so can the state of a game, to be kept
        api(libs.kotlinx.serialization.json)
        // Locks, which Kotlin itself has for Java alone
        api(libs.kotlinx.atomicfu)
    }
}

dependencies {
    testFixturesApi(libs.junit)
    // What a watcher is shown is checked field by field, whatever fields there are
    testFixturesImplementation(libs.kotlinx.serialization.json)
}
