plugins {
    id("gamenight.shared-module")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            for (game in parent!!.childProjects.keys - name) api(project(":games:$game"))
        }

        jvmTest.dependencies { implementation(project.dependencies.testFixtures(project(":table"))) }
    }
}

// See leaveToCiWhenQuick
tasks.withType<Test>().configureEach {
    systemProperty("quick", providers.gradleProperty("quick").isPresent)
}

// What every game comes to on Java, for the iPhone Simulator to come to as well
val playOnJava = tasks.register<Test>("playOnJava") {
    val played = layout.buildDirectory.file("played/played.txt")
    val tests = tasks.named<Test>("jvmTest").get()
    testClassesDirs = tests.testClassesDirs
    classpath = tests.classpath
    filter.includeTestsMatching("*PlayedOnJavaTest")
    outputs.file(played)
    systemProperty("played", played.get().asFile.path)
}

putResourcesBesideTests()

tasks.named<Copy>("resourcesBesideTest") {
    dependsOn(playOnJava)
    from(layout.buildDirectory.dir("played"))
}
