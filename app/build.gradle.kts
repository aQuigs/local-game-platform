import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("gamenight.android-module")
}

android {
    namespace = "com.sqftware.gamenight"

    defaultConfig {
        applicationId = "com.sqftware.gamenight"
        targetSdk = 37
    }

    buildFeatures {
        compose = true
    }

    sourceSets {
        // What the screens in src/main ask of a phone, which the module iphone has its own of
        getByName("main").kotlin.directories.add("src/android/kotlin")
        // Screen tests: run on the JVM by Robolectric, and on the emulator
        getByName("test").kotlin.directories.add("src/sharedTest/kotlin")
        getByName("androidTest").kotlin.directories.add("src/sharedTest/kotlin")
    }

    // The app speaks English alone, but its libraries bring their words in some 70 other languages
    androidResources.localeFilters += "en"

    testOptions.unitTests.isIncludeAndroidResources = true
}

// On the debug build, which CI has at hand: a release holds the same but for its code
androidComponents.onVariants(androidComponents.selector().withBuildType("debug")) { variant ->
    tasks.register<CheckContents>("checkContents") {
        apk = variant.artifacts.get(SingleArtifact.APK)
        limit = 15
    }
}

// The Android that Robolectric runs, which it would otherwise download for itself
val androidAll = configurations.create("androidAll") { isTransitive = false }

tasks.withType<Test>().configureEach {
    val android = androidAll.incoming.files

    // Or another Android would be passed on what was found with the last one
    inputs.files(android).withPropertyName("androidAll").withPathSensitivity(PathSensitivity.NAME_ONLY)
    jvmArgumentProviders.add { listOf("-Drobolectric.dependency.dir=${android.singleFile.parent}") }
    // Any change to a game runs all of these again, which takes longer than all else that a commit runs
    enabled = !providers.gradleProperty("quick").isPresent
    // On a Mac, Robolectric otherwise logs every frame it draws
    environment("ANDROID_LOG_TAGS", "*:e")
    maxHeapSize = "2g"

    if (providers.environmentVariable("CI").isPresent) maxParallelForks = 3
    // CI runs as many parts side by side as it lists, each as -PappTests=<part>: by name, as the root build file deals out the games
    providers.gradleProperty("appTests").orNull?.let { part ->
        val parts = providers.fileContents(rootProject.layout.projectDirectory.file(".github/android_ci_parts.json")).asText.get().split("-PappTests=").size - 1
        // The number deals out what takes longest evenly. The lowest bits of a hash would come out alike whatever it is
        include { it.isDirectory || ("119${it.name}".hashCode() ushr 8) % parts == part.toInt() - 1 }
    }
}

apply(from = "../scripts/android-app.gradle")

// Tells builds apart in Android's App info and in a game log. Only here, since the script above numbers the build
android.defaultConfig.versionName = "0.1.${android.defaultConfig.versionCode}"

dependencies {
    implementation(project(":games:catalog"))
    implementation(project(":device"))
    implementation(project(":transport:internet"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    // No version of its own: the activity library brings the rest of androidx.lifecycle, which holds this to the same one
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    // Works out QR codes
    implementation(libs.zxing.core)

    // Declares the empty ComponentActivity that Compose UI tests render a single composable into
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":transport:lan")))
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.robolectric)
    androidAll(libs.robolectric.android)

    // What a screen test uses, on the JVM and on the emulator
    for (screenTest in listOf("testImplementation", "androidTestImplementation")) {
        screenTest(platform(libs.androidx.compose.bom))
        screenTest(libs.androidx.test.ext.junit)
        // ui-test-junit4 only brings Espresso 3.5.0 at runtime, which cannot inject input on API 34 and later
        screenTest(libs.androidx.test.espresso.core)
        screenTest(libs.androidx.compose.ui.test.junit4)
        // A neighborhood with no network under it, so that two phones at one table can be tested on one device
        screenTest(testFixtures(project(":platform")))
        // Cards as a test writes them
        screenTest(testFixtures(project(":table")))
    }
}
