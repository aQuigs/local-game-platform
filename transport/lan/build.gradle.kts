plugins {
    id("gamenight.kotlin-module")
    // A network of this machine alone, for whatever is tested over one, and what a host that is not the app sends the page
    `java-test-fixtures`
}

dependencies {
    api(project(":transport:socket"))
    implementation(libs.kotlinx.serialization.json)

    testFixturesApi(testFixtures(project(":transport:socket")))
    testFixturesImplementation(libs.junit)
    testImplementation(testFixtures(project(":platform")))
}

// Never among the main resources, which the app would then have beside its own of the same files
tasks.processTestFixturesResources {
    from(listOf("app/src/main/res/font", "app/src/main/res/drawable-nodpi", "sounds/raw").map(rootDir::resolve)) {
        exclude("music_*")
        into("media")
    }
}
