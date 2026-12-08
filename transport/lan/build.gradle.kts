plugins {
    id("gamenight.kotlin-module")
    // A network of this machine alone, for whatever is tested over one
    `java-test-fixtures`
}

dependencies {
    api(project(":transport:socket"))

    testFixturesApi(testFixtures(project(":transport:socket")))
    testImplementation(testFixtures(project(":platform")))
}
