plugins {
    id("gamenight.kotlin-module")
    // The contract every card game must pass runs from each card game module's tests
    `java-test-fixtures`
}

dependencies {
    api(project(":platform"))

    testFixturesApi(testFixtures(project(":platform")))
}
