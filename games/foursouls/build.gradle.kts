plugins { id("gamenight.game") }

dependencies {
    // To read the situations that its cards are tested with
    testImplementation(libs.kotlinx.serialization.json)
}
