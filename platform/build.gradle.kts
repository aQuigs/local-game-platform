plugins {
    id("gamenight.kotlin-module")
    // The contract every game must pass runs from each game module's tests
    `java-test-fixtures`
}

dependencies {
    // A seat follows its game as a flow of snapshots
    api(libs.kotlinx.coroutines.core)

    testFixturesApi(libs.junit)
}
