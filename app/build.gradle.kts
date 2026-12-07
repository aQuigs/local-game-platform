plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.sqftware.gamenight"
    // Compose 1.13 compiles only against 37.1 or later; a minor SDK level adds APIs without changing runtime behavior
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.sqftware.gamenight"
        // Android 14: the first that can stop a lookup of a table that never answers, which otherwise blocks every later one
        minSdk = 34
        targetSdk = 37
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

apply(from = "../scripts/android-app.gradle")

dependencies {
    implementation(project(":games:war"))
    implementation(project(":games:shithead"))
    implementation(project(":transport:lan"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    // No version of its own: the activity library brings the rest of androidx.lifecycle, which holds this to the same one
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    // Declares the empty ComponentActivity that Compose UI tests render a single composable into
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    // ui-test-junit4 only brings Espresso 3.5.0 at runtime, which cannot inject input on API 34 and later
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // A neighborhood with no network under it, so that two phones at one table can be tested on one device
    androidTestImplementation(testFixtures(project(":platform")))
    // Cards as a test writes them
    androidTestImplementation(testFixtures(project(":cards")))
}
