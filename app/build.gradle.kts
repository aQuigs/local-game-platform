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
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }
}

apply(from = "../scripts/android-app.gradle")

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
    testImplementation(testFixtures(project(":platform")))
    testImplementation(testFixtures(project(":cards")))
    testImplementation(testFixtures(project(":transport:lan")))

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
