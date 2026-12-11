import java.time.Duration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// A module of plain Kotlin with no Android in it: the platform, what rules are written in, or a transport.

plugins {
    id("org.jetbrains.kotlin.jvm")
}

// Compiles against the Java 17 API, not the JDK Gradle runs on: with a JDK 21 build, a call like List.removeFirst would
// otherwise bind to the Java 21 method, which Android before 15 lacks. Android lint does not check these modules, so a
// Java 12-17 API that Android 11 lacks still gets through; prefer Kotlin's own collection functions.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        freeCompilerArgs.add("-Xjdk-release=17")
    }
}

dependencies {
    "testImplementation"(versionCatalogs.named("libs").findLibrary("junit").get())
}

// The shared CI workflow and pre-commit hook run testDebugUnitTest, which a plain JVM module does not otherwise have.
// A Test task of its own, rather than an alias, so --tests filtering still works.
tasks.register<Test>("testDebugUnitTest") {
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
}

// A test that hangs would otherwise hold a CI run for hours
tasks.withType<Test>().configureEach {
    timeout = Duration.ofMinutes(10)
    // Many test JVMs run at once, and the default collector would have each use every core
    jvmArgs("-XX:+UseSerialGC")
}
