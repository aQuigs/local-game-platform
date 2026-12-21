plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    for (game in parent!!.childProjects.keys - name) api(project(":games:$game"))

    testImplementation(testFixtures(project(":table")))
}

// See leaveToCiWhenQuick
tasks.withType<Test>().configureEach {
    systemProperty("quick", providers.gradleProperty("quick").isPresent)
}
