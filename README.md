# local-game-platform

Game Night: card, dice, domino and board games with friends in the same room, no internet needed, or elsewhere by invite, with no server in between. One phone hosts a table over local Wi-Fi or its hotspot, everyone else joins, and the app deals, keeps the turns and enforces the rules. Shithead and War come first; each game is a rules module on a shared platform. Native Kotlin + Jetpack Compose, CLI-only workflow.

## Local dev

Requires JDK 21, Gradle, the Android command-line tools with `platform-tools` and `emulator`, and an arm64 `google_apis_playstore` system image. `scripts/emulator.sh` never installs anything and says what is missing.

```bash
./gradlew testDebugUnitTest                               # unit and screen tests
scripts/emulator-lock.sh ./gradlew connectedDebugAndroidTest  # screen tests on the emulator
scripts/emulator-lock.sh scripts/run.sh                   # install and open the app
pre-commit install                                        # hygiene checks, markdownlint, lint and the quick unit tests on commit
```
