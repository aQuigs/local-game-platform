plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    // On the same classpath as the Kotlin plugin it extends, for the modules whose types cross the wire
    implementation(libs.kotlin.serialization.plugin)
}
