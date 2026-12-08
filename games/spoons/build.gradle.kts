plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    api(project(":cards"))

    testImplementation(testFixtures(project(":cards")))
}
