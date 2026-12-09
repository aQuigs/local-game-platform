plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    api(project(":games:blackjack"))
    api(project(":games:bs"))
    api(project(":games:euchre"))
    api(project(":games:fs"))
    api(project(":games:gofish"))
    api(project(":games:golf"))
    api(project(":games:hearts"))
    api(project(":games:kings"))
    api(project(":games:liarsdice"))
    api(project(":games:oldmaid"))
    api(project(":games:open"))
    api(project(":games:ratscrew"))
    api(project(":games:rummy"))
    api(project(":games:shithead"))
    api(project(":games:slapjack"))
    api(project(":games:snap"))
    api(project(":games:spades"))
    api(project(":games:speed"))
    api(project(":games:spoons"))
    api(project(":games:war"))
    api(project(":games:whist"))
    api(project(":games:yahtzee"))

    testImplementation(testFixtures(project(":cards")))
}
