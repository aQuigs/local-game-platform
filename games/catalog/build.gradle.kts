import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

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
val played = layout.buildDirectory.file("played.txt")

val playOnJava = tasks.register<Test>("playOnJava") {
    val tests = tasks.named<Test>("jvmTest").get()
    testClassesDirs = tests.testClassesDirs
    classpath = tests.classpath
    filter.includeTestsMatching("*PlayedOnJavaTest")
    outputs.file(played)
    systemProperty("played", played.get().asFile.path)
}

// An iPhone finds what comes with an app beside it, as the Simulator does beside a test
val resourcesBesideTest = tasks.register<Copy>("resourcesBesideTest") {
    dependsOn("linkDebugTestIosSimulatorArm64")
    from(rootDir.resolve("table/src/main/resources"), rootDir.resolve("games").listFiles().orEmpty().map { it.resolve("src/main/resources") })
    into(layout.buildDirectory.dir("bin/iosSimulatorArm64/debugTest"))
}

tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    dependsOn(playOnJava, resourcesBesideTest)
    environment("SIMCTL_CHILD_PLAYED", played.get().asFile.path)
}
