// One game's rules, which know nothing but what rules are written in.

plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    api(project(":table"))

    testImplementation(testFixtures(project(":table")))
}

// See leaveToCiWhenQuick
tasks.withType<Test>().configureEach {
    systemProperty("quick", providers.gradleProperty("quick").isPresent)
}
