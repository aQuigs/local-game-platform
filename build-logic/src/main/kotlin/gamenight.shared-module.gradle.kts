import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// A module that every kind of phone runs: what rules are written in, the games and the platform. Its code in src/main is
// compiled for Android and for iOS, so nothing there can call Java. What only one of them can do is in src/jvmMain or
// src/iosMain.

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    // See gamenight.kotlin-module
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
            freeCompilerArgs.add("-Xjdk-release=17")
        }
    }

    iosArm64()
    iosSimulatorArm64()
    // Nobody plays there, but it plays the rules as an iPhone does and takes no Mac to test them
    if (path == ":table" || path.startsWith(":games:")) linuxX64()

    sourceSets {
        commonMain {
            kotlin.srcDir("src/main/kotlin")
            resources.srcDir("src/main/resources")
        }

        // Run on both, where the rest of the tests, in src/test, run on Java alone
        commonTest.dependencies { implementation(kotlin("test")) }

        jvmTest {
            kotlin.srcDir("src/test/kotlin")
            resources.srcDir("src/test/resources")
            dependencies { implementation(versionCatalogs.named("libs").findLibrary("junit").get()) }
        }
    }
}

// What the plugin sees to by itself in a plain JVM module: fixtures bring along what they are for, and the module's own tests have what they need
pluginManager.withPlugin("java-test-fixtures") {
    kotlin.sourceSets.named("jvmTestFixtures") { kotlin.srcDir("src/testFixtures/kotlin") }

    dependencies {
        "testFixturesApi"(project(path))
        "jvmTestImplementation"(testFixtures(project(path)))
    }
}

// See gamenight.kotlin-module
tasks.register<Test>("testDebugUnitTest") {
    val tests = tasks.named<Test>("jvmTest").get()
    testClassesDirs = tests.testClassesDirs
    classpath = tests.classpath
    group = "verification"
    description = "Runs this module's unit tests under the name every module shares."
    // For a call to Java to fail here too, and not only where iPhones are built for
    dependsOn("compileCommonMainKotlinMetadata")
}

limitTests()
