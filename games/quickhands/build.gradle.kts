plugins { id("gamenight.game") }

// All that another skin would replace is in that one folder
tasks.processResources {
    from("skin/words.properties") { into("quickhands") }
}
