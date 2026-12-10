// One game's rules, which know nothing but what rules are written in.

plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    api(project(":table"))

    testImplementation(testFixtures(project(":table")))
}
