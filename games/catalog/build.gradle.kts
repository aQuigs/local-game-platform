plugins {
    id("gamenight.shared-module")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            for (game in parent!!.childProjects.keys - name) api(project(":games:$game"))
        }

        jvmTest.dependencies { implementation(project.dependencies.testFixtures(project(":table"))) }
        nativeTest.dependencies { implementation(libs.kotlinx.coroutines.core) }
    }
}

// A list calls no Java, and to compile it as an iPhone's takes what every game has for one, which is a good part of the whole build
tasks.testDebugUnitTest { setDependsOn(dependsOn - "compileCommonMainKotlinMetadata") }

// What every game comes to on Java, for Kotlin/Native to come to as well
val playOnJava = tasks.register<Test>("playOnJava") {
    val played = layout.buildDirectory.file("played/played.txt")
    val tests = tasks.named<Test>("jvmTest").get()
    testClassesDirs = tests.testClassesDirs
    classpath = tests.classpath
    filter.includeTestsMatching("*PlayedOnJavaTest")
    outputs.file(played)
    systemProperty("played", played.get().asFile.path)
}

putResourcesBesideTests { from(playOnJava.map { layout.buildDirectory.dir("played") }) }
