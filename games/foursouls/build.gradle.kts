plugins { id("gamenight.game") }

kotlin {
    // To read the situations that its cards are tested with
    sourceSets.jvmTest.dependencies { implementation(libs.kotlinx.serialization.json) }
}
