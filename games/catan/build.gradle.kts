plugins { id("gamenight.game") }

// Several games of many boards, whose whole matches one after another take longer than a module's tests may
tasks.withType<Test>().configureEach { maxParallelForks = 3 }
