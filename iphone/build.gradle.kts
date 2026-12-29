import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

// The ports on an iPhone, as the module device has them on Android
kotlin {
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies { api(project(":transport:lan")) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

val iphoneIsOn = tasks.register<Exec>("iphoneIsOn") {
    mustRunAfter("linkDebugTestIosSimulatorArm64")
    commandLine("xcrun", "simctl", "bootstatus", "booted")
}

// On an iPhone that is on, as the bare one that tests have otherwise draws nothing
tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    dependsOn(iphoneIsOn)
    standalone = false
    device = "booted"
    testLogging.exceptionFormat = TestExceptionFormat.FULL
}

putResourcesBesideTests { comesWithRecordings(project) }
