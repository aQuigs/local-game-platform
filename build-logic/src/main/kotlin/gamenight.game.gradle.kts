// One game's rules, which know nothing but what rules are written in.

plugins {
    id("gamenight.shared-module")
    // A game that is under way is kept as its state, which an update can go on from
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies { api(project(":table")) }
        jvmTest.dependencies { implementation(project.dependencies.testFixtures(project(":table"))) }
    }
}

// See leaveToCiWhenQuick and isThorough
tasks.withType<Test>().configureEach {
    for (much in listOf("quick", "thorough")) systemProperty(much, providers.gradleProperty(much).isPresent)
    // Over in seconds, of which up to half would go on optimizing what hardly runs again, so only what runs ten times as often as usual is
    jvmArgs("-XX:Tier4InvocationThreshold=50000", "-XX:Tier4MinInvocationThreshold=6000", "-XX:Tier4CompileThreshold=150000", "-XX:Tier4BackEdgeThreshold=400000")
}

val acrossDevices = configurations.create("acrossDevices") {
    isCanBeConsumed = false
    attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
}
val acrossDevicesTests = configurations.create("acrossDevicesTests") {
    isCanBeConsumed = false
    isTransitive = false
    extendsFrom(acrossDevices)
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.CLASSES))
    }
}

dependencies {
    for (tests in listOf(":tools:nights", ":tools:alike")) acrossDevices(project(tests))
}

// What the page is styled by and shows is nothing to a game's rules, and would have every game tested again
normalization.runtimeClasspath {
    ignore("media/**")
    ignore("**/*.css")
}

// Apart from the game's own tests, as every change to the platform or the page runs these again
tasks.register<Test>("testAcrossDevices") {
    val game = kotlin.jvm().compilations["main"]
    val classes = game.output.classesDirs

    group = "verification"
    description = "Plays the game between a host and its guests, and holds the page to what the app makes of it."
    testClassesDirs = acrossDevicesTests
    classpath = files(game.output.allOutputs, game.runtimeDependencyFiles, acrossDevices)
    jvmArgumentProviders.add { listOf("-Dgames=${classes.asPath}") }
    // A night keeps all that its phones were sent, which is a lot when a game with a big board goes on and on
    maxHeapSize = "1g"

    for (asked in listOf("NIGHTS", "FIRST_NIGHT")) inputs.property(asked, providers.environmentVariable(asked).orElse(""))
    // As many nights as were asked for take as long as they take
    if (providers.environmentVariable("NIGHTS").isPresent) {
        testLogging.showStandardStreams = true
        timeout.unset()
    } else {
        // Over sooner still than the game's own tests, which some long sums in a few make worth optimizing for
        jvmArgs("-XX:TieredStopAtLevel=1")
    }
}
