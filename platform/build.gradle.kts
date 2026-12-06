plugins {
    id("gamenight.kotlin-module")
    // The contract every game must pass runs from each game module's tests
    `java-test-fixtures`
}

dependencies {
    testFixturesApi(libs.junit)
}
