#!/bin/zsh

# Plays the app on the emulator with players run from this computer, over the real network: as the host of two guests,
# and as a guest at a table hosted here. CLAUDE.md says what to build first.
#   ANDROID_SERIAL=emulator-5554 scripts/emulator-lock.sh scripts/hosted-night.sh [debug|release] [scenario...]
# The scenario "browser" runs only when named, and with PYTHON set to a Python that has Playwright and its Chromium.
# It exits 0 only when every scenario passed, and keeps its logs under build/logs/hosted-night-<build>/.

set -u

cd "$(dirname "$0")/.."

APP=com.sqftware.gamenight
BUILD=${1:-debug}
GUEST=tools/guest/build/install/guest/bin/guest
HOST=tools/host/build/install/host/bin/host
LOGS=build/logs/hosted-night-$BUILD

# Where the emulator finds this computer, and the port a table opens on unless it is taken. An address goes without the
# port when it is this one, and has any other as a fifth number, on a host's screen as here.
HERE=10.0.2.2
USUAL_PORT=29452

CHROME=com.android.chrome
CHROME_FLAGS=/data/local/tmp/chrome-command-line

# A deal of two-player War that its guest plays out in under 40 turns, so that two whole games played by touch take minutes
# and not half an hour. The app is given half as many again before its game is given up on.
SHORT_GAME=700
TURNS=60

# How long each wait may last, in seconds. A table where nothing moves fails HostedNightTest in half a minute, so the
# night's own deadline is only for a game that keeps moving and never ends.
OPEN_WAIT=60
SCREEN_WAIT=30
NIGHT_WAIT=600
LEAVE_WAIT=30
ADB_WAIT=30
INSTALL_WAIT=120

# A line with no answer for 6 s is cut, and one is asked after every 3 s, so 12 s of silence is always noticed
SILENCE=12

# Android stops an app running some 10 s after it is neither on screen nor the app before that one, and its guests give
# a host up after 6 to 9 s of silence. With nothing to keep the app at its table, they were gone 21 s after their host
# left it.
AWAY=35

typeset -A GUESTS
PORT=
SINCE=
OPENED=
SCREEN=()
AT=
RUNNING=
SCENARIO=
FAILED=()
SUMMARY=()

# Says what went wrong
fail() {
  print -r -- "$SCENARIO: $*" >&2
  return 1
}

# Put before a number of seconds and a command, kills the command if it outlives them
LIMIT=(perl -e 'alarm shift; exec @ARGV')

# Every word with the emulator has a deadline. Some of them wait for a device for as long as there is none, and a script
# left waiting holds the one emulator from every other session on the machine.
adb() {
  $LIMIT $ADB_WAIT adb "$@"
}

there() {
  [[ $(adb get-state 2>/dev/null) == device ]]
}

# Waits up to some seconds for a check to pass. It answers 1 once they have all gone by, and 2 as soon as there is no emulator.
within() {
  local deadline=$(( SECONDS + $1 ))

  until "${@:2}"; do
    (( SECONDS < deadline )) || return 1
    there || return 2
    sleep 0.2
  done
}

# The one sign that a process is done
exited() {
  ! kill -0 $1 2>/dev/null
}

need() {
  [[ -e $1 ]] && return
  print -r -- "$1 is missing. Build it first: ./gradlew $2"
  exit 2
}

uninstall() {
  adb uninstall $APP.test > /dev/null 2>&1
  adb uninstall $APP > /dev/null 2>&1
}

# Puts away whatever a scenario started, however far it got: its guests, a test or a tool still playing the host, the
# forwarded port and the app
end_scenario() {
  local pid

  for pid in ${(v)GUESTS}; do
    # KILL, since a guest stopped to make it silent hears nothing gentler
    kill -KILL $pid 2>/dev/null
  done
  GUESTS=()

  [[ -n $RUNNING ]] && kill $RUNNING 2>/dev/null
  RUNNING=
  [[ -n $PORT ]] && adb forward --remove tcp:$PORT > /dev/null 2>&1
  PORT=
  adb reverse --remove-all > /dev/null 2>&1
  adb shell am force-stop $APP > /dev/null 2>&1
}

# Leaves the computer and the emulator as they were found, however the script ends
clean_up() {
  end_scenario
  adb shell "am clear-debug-app; rm -f $CHROME_FLAGS" > /dev/null 2>&1
  uninstall
}

# The emulator's clock, as its log is asked for everything since
device_time() {
  adb shell "date '+%m-%d %H:%M:%S.000'"
}

table_opened() {
  PORT=$(adb logcat -d -T "$SINCE" -s LanNeighborhood:I 2>/dev/null | sed -n 's/.*A table is open on port \([0-9]*\).*/\1/p' | tail -1)
  [[ -n $PORT ]]
}

# Puts the table the app has opened since the scenario began within reach, by the port its network adapter logs
reach_table() {
  within $OPEN_WAIT table_opened || fail "no table was opened within $OPEN_WAIT s" || return
  adb forward tcp:$PORT tcp:$PORT > /dev/null || fail "port $PORT could not be forwarded"
}

seat_guests() {
  local name pid

  reach_table || return

  for name in Bea Cy; do
    $GUEST 127.0.0.1 $PORT $name 0 > $LOGS/$SCENARIO-$name.log 2>&1 &
    # By way of a variable: zsh keeps "$!" as it is written when it is assigned straight to an element
    pid=$!
    GUESTS[$name]=$pid
  done
}

# Holds a guest to how it should have left, and how soon: its last word, and an exit of 0 for a table that ended and
# for nothing else
left() {
  local name=$1 word=$2 limit=${3:-$LEAVE_WAIT} log=$LOGS/$SCENARIO-$1.log code

  within $limit exited $GUESTS[$name] || fail "$name was still at the table $limit s on: $(tail -1 $log)" || return
  wait $GUESTS[$name]
  code=$?

  [[ $(tail -1 $log) == "Left: $word" ]] || fail "$name should have ended with \"Left: $word\", not \"$(tail -1 $log)\"" || return
  [[ $word == ENDED && $code == 0 || $word != ENDED && $code != 0 ]] || fail "$name exited $code after \"Left: $word\""
}

# Holds a player to having logged so many of a kind of line
said() {
  local count=$(grep -c "^$2" $LOGS/$SCENARIO-$3.log)

  (( count == $1 )) || fail "$3 should have said \"$2\" $1 times, not $count"
}

# Takes in the screen as it now is: each thing on it with its text, its description and where it is. One in motion can
# come back empty.
look() {
  local dump=$(adb exec-out uiautomator dump /dev/tty 2>/dev/null)

  SCREEN=(${(s:<node :)dump})
}

# Puts in AT the middle of the first thing on the screen last looked at whose text or description matches. With "offered",
# only if it can be touched.
spot() {
  local thing place

  for thing in $SCREEN; do
    [[ $thing == *(text|content-desc)=\"${~1}\"* && $thing =~ 'bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"' ]] || continue
    place=$MATCH
    # Whether it can be touched is said of the box a thing sits in, which is told apart only by lying in the same place
    [[ ${2:-} != offered || -n ${(M)SCREEN:#*clickable=\"true\"*$place*} ]] || continue

    AT="$(( (match[1] + match[3]) / 2 )) $(( (match[2] + match[4]) / 2 ))"
    return
  done

  return 1
}

# What a newcomer is told of a game stays over the top of the table until it is put away, so a wait puts it away, as it does
# an offer to join a real table that someone in the house has open
showing() {
  look
  spot "$@" && return
  { spot Dismiss || spot 'Not now' } && adb shell input tap ${=AT}
  return 1
}

await_screen() {
  within $SCREEN_WAIT showing "$@" || fail "\"$1\" was not on screen within $SCREEN_WAIT s"
}

tap() {
  await_screen "$@" && adb shell input tap ${=AT}
}

scrolled_to() {
  showing "$@" && return
  # Slowly, so that the page stops where the finger does
  adb shell input swipe 500 1400 500 700 600
  return 1
}

# Taps something that may be further down a page than the screen shows
tap_below() {
  within $SCREEN_WAIT scrolled_to "$@" || fail "\"$1\" was not on the page within $SCREEN_WAIT s" || return
  adb shell input tap ${=AT}
}

# Leaves out what was typed to find it
found() {
  look
  SCREEN=(${SCREEN:#*EditText*})
  spot "$@"
}

# Opens a game by a search, since a slow finger on the list of games would hold one of them, which opens what is said of it
open_game() {
  tap 'Search *' || return
  adb shell input text "$1"
  within $SCREEN_WAIT found "$1" || fail "\"$1\" was not found within $SCREEN_WAIT s" || return
  adb shell input tap ${=AT}
}

# Lets an app reach what is near without Android 17 asking first
allow_local_network() {
  (( $(adb shell getprop ro.build.version.sdk) < 37 )) || adb shell pm grant $1 android.permission.ACCESS_LOCAL_NETWORK || fail "the local network could not be allowed to $1"
}

# The app as it is before its first launch, already allowed all it would stop to ask for
clear_app() {
  adb shell pm clear $APP > /dev/null
  allow_local_network $APP || return
  adb shell pm grant $APP android.permission.POST_NOTIFICATIONS || fail "notifications could not be allowed"
}

open_app() {
  clear_app || return
  adb shell am start -W -n $APP/.MainActivity > /dev/null
}

# Answers what the app asks on the way to the first thing tapped in it. The field has the focus already.
give_name() {
  await_screen 'What should friends call you?' || return
  adb shell input text Ann
  tap Save
}

# The app hosting War for two guests who have sat down, unless told otherwise as seat_guests has them.
host_by_touch() {
  open_app && open_game War && give_name && await_screen 'Pass this phone' && tap 'Host a game' && ${1:-seat_guests} && await_screen Bea && await_screen Cy
}

# Collects along the way the cards the app wins
card_or_result() {
  showing 'Game over' || spot '*: Deck, *' offered && return
  spot Collect && adb shell input tap ${=AT}
  return 1
}

# Turns the app's card as often as asked, each once its deck is offered again: in War nothing moves until every seat
# has. Fewer if the game ends first: a seat that runs out of cards is offered none, and the others play on to the end at once.
turn_cards() {
  repeat $1; do
    within $SCREEN_WAIT card_or_result || fail "the app was offered no card within $SCREEN_WAIT s, and the game is not over" || return
    spot 'Game over' && return
    adb shell input tap ${=AT}
  done
}

# Closes the table from its game, as far as home. The way is through the lobby, where closing asks, and back from a game
# under way asks what is to become of it.
close_table() {
  look

  if spot 'Game over'; then
    tap 'Back to the lobby' || return
  else
    adb shell input keyevent KEYCODE_BACK
    await_screen 'Pause or end this game?' && tap 'End game' || return
  fi

  tap Back && await_screen 'Close this table?' && tap 'Close table' && await_screen 'Your stats'
}

# A table whose host is played by one of HostedNightTest's tests, which opens it, plays as many games as said and closes
# it. The guests sit down once it opens, and must each have been shown every result, and the same ones.
played_by_test() {
  local test=$1 games=$2 name

  # Not through the function, so that what is waited for and stopped is adb itself. Its own deadline is a last resort,
  # for when this script is no longer there to stop it.
  $LIMIT $(( NIGHT_WAIT + 60 )) adb shell am instrument -w -e hostedNight true -e class $APP.HostedNightTest#$test \
    $APP.test/androidx.test.runner.AndroidJUnitRunner > $LOGS/$SCENARIO-instrument.log 2>&1 &
  RUNNING=$!

  seat_guests || return
  within $NIGHT_WAIT exited $RUNNING || fail "the host was still playing after $NIGHT_WAIT s" || return
  RUNNING=
  grep -q '^OK (1 test)' $LOGS/$SCENARIO-instrument.log || fail "HostedNightTest did not pass, see $LOGS/$SCENARIO-instrument.log" || return

  for name in Bea Cy; do
    left $name ENDED && said $games Result $name || return
  done
  [[ $(grep '^Result:' $LOGS/$SCENARIO-Bea.log) == $(grep '^Result:' $LOGS/$SCENARIO-Cy.log) ]] || fail "the guests were shown different results"
}

# Two games of Indian Poker, the lobby between them and the table closed
night() {
  played_by_test aHostOpensATablePlaysTwoGamesWithItsGuestsAndClosesIt 2
}

# A game of Shithead to its end. Its moves name cards, some of them cards nobody has seen, and a guest has to shed its
# own with some sense for the game to end at all
shithead() {
  played_by_test aHostPlaysAGameOfShitheadToItsEndWithItsGuests 1
}

# A game of Hearts to its end. Its hands are the longest, and a guest is offered hundreds of passes to pick from
hearts() {
  played_by_test aHostPlaysAGameOfHeartsToItsEndWithItsGuests 1
}

# A game of Dominoes to its end
dominoes() {
  played_by_test aHostPlaysAGameOfDominoesToItsEndWithItsGuests 1
}

# A game of Mexican Train to its end
train() {
  played_by_test aHostPlaysAGameOfMexicanTrainToItsEndWithItsGuests 1
}

# A game of Uno to its end
uno() {
  played_by_test aHostPlaysAGameOfUnoToItsEndWithItsGuests 1
}

# A game of Phase 10 to its end
phase10() {
  played_by_test aHostPlaysAGameOfPhase10ToItsEndWithItsGuests 1
}

# A game of Flip 7 to its end
flip7() {
  played_by_test aHostPlaysAGameOfFlip7ToItsEndWithItsGuests 1
}

# A game dealt and played a while on the build that ships, then the table closed under it
smoke() {
  local turns=15 name played

  host_by_touch || return
  $LIMIT $ADB_WAIT scripts/screenshot.sh hosted-night-lobby > /dev/null
  tap_below Deal && turn_cards $turns || return
  $LIMIT $ADB_WAIT scripts/screenshot.sh hosted-night-game > /dev/null
  close_table || return

  for name in Bea Cy; do
    left $name ENDED || return

    # A guest sits out a war it is not in, so it turns a few cards fewer than the host
    played=$(grep -c '^Played' $LOGS/smoke-$name.log)
    (( played >= turns / 2 )) || fail "$name turned only $played cards while the host turned $turns" || return
  done
}

seat_browsers() {
  reach_table || return
  $PYTHON scripts/browser-night.py http://127.0.0.1:$PORT/ > $LOGS/browser-guests.log 2>&1 &
  RUNNING=$!
}

# Two guests without the app, on the page it serves, until the table closes under them
browser() {
  host_by_touch seat_browsers && tap_below Deal && turn_cards 15 && close_table || return

  within $LEAVE_WAIT exited $RUNNING || fail "the browsers were still at the table $LEAVE_WAIT s after it closed" || return
  wait $RUNNING || fail "the browsers' game went wrong: $(tail -1 $LOGS/browser-guests.log)" || return
  RUNNING=
}

# A guest that says nothing is cut off by the host, which shows it as away. The guest shows it too: had the host kept
# its line, it would wake and carry on playing
silent() {
  host_by_touch && tap_below Deal && turn_cards 3 || return

  kill -STOP $GUESTS[Cy]
  sleep $SILENCE
  await_screen Offline || return
  kill -CONT $GUESTS[Cy]
  # At once: a guest still at the table seconds after it woke was never cut off
  left Cy LOST 5 || return

  close_table && left Bea ENDED
}

# A host who leaves the app mid-game, as to answer a text and look something up, keeps its table: its guests are still
# there when it comes back, the game goes on, and nothing is left running once the table is closed. Meanwhile a reminder
# calls it back to its turn
away() {
  local action

  host_by_touch && tap_below Deal && turn_cards 3 || return
  tap Menu && tap Settings && tap '20 sec' && tap Back || return

  # Two other apps, since Android spares the app before the one on screen for its first minute
  adb shell input keyevent KEYCODE_HOME
  for action in android.settings.SETTINGS android.intent.action.DIAL; do
    [[ $(adb shell am start -W -a $action 2>&1) == *'Status: ok'* ]] || fail "nothing opened for $action, to put the app out of mind" || return
  done

  within $AWAY eval 'exited $GUESTS[Bea] || exited $GUESTS[Cy]'
  (( $? == 1 )) || fail "a guest lost the table, or the emulator went, while the host was out of the app: $(tail -n 1 $LOGS/away-{Bea,Cy}.log)" || return
  called || fail "nothing called the host back to its turn" || return

  # As its player comes back to it: the app as it was left
  adb shell am start -W -n $APP/.MainActivity > /dev/null
  within $SCREEN_WAIT eval '! called' || fail "the host was still called once it was back" || return
  turn_cards 3 && close_table && left Bea ENDED && left Cy ENDED || return
  within $LEAVE_WAIT unkept || fail "the app was still kept running $LEAVE_WAIT s after its table closed"
}

# Whether Android shows the app's notice that it is its player's turn
called() {
  adb shell dumpsys notification 2>/dev/null | grep -q "NotificationRecord.* pkg=$APP .* id=2 "
}

# Whether Android runs no service of the app: one left behind would say the app is at a table it has closed
unkept() {
  local services=$(adb shell dumpsys activity services $APP 2>/dev/null)

  # No answer is not the answer that nothing runs, and whichever service last hung is listed too, another app's as well
  [[ -n $services && $services != *ServiceRecord*$APP/* ]]
}

# Opens a table on this computer, and puts the port it opened on in OPENED
host_here() {
  local log=$LOGS/$SCENARIO-host.log opened

  $HOST Mac 2 $USUAL_PORT $SHORT_GAME > $log 2>&1 &
  RUNNING=$!

  within $OPEN_WAIT eval 'opened=$(grep -o "on port [0-9]*" $log) || exited $RUNNING'
  [[ -n $opened ]] || fail "no table was opened on this computer within $OPEN_WAIT s: $(tail -1 $log)" || return
  OPENED=${opened##* }
}

# A table hosted on this computer, which the app reaches as a guest does whose phone did not find it: by typing where
# it is. It plays its seat through both games of the host's night, and is told by name who closed the table.
visit() {
  local log=$LOGS/visit-host.log address=$HERE code

  host_here || return
  [[ $OPENED == $USUAL_PORT ]] || address+=.$OPENED

  open_app && tap 'Join a table' && give_name && tap 'Enter an address' && await_screen Join || return
  adb shell input text $address
  await_screen $address && tap Join || return

  # A new deal is 26 cards to each of two seats, which neither has left when this deal has been played out
  play_out && await_screen '*: Deck, 26 cards' && play_out && await_screen 'Mac closed the table.' || return

  within $LEAVE_WAIT exited $RUNNING || fail "the host was still at its table $LEAVE_WAIT s after the app was told it had closed" || return
  wait $RUNNING
  code=$?
  RUNNING=

  [[ $code == 0 && $(tail -1 $log) == 'Closed the table' ]] || fail "the host should have ended by closing its table, not with \"$(tail -1 $log)\" and an exit of $code" || return
  said 2 Result host
}

open_in_chrome() {
  allow_local_network $CHROME || return
  # Without the questions of a browser opened for the first time. It reads its flags only as the app being debugged
  adb shell "echo 'chrome --disable-fre --no-first-run' > $CHROME_FLAGS"
  adb shell am set-debug-app --persistent $CHROME
  adb shell am force-stop $CHROME
  adb shell am start -p $CHROME -a android.intent.action.VIEW -d "'$1'" > /dev/null
}

# A table hosted on this computer, whose code is scanned by a phone with the app: its browser brings the app to the front,
# untouched, which asks a new player's name and is seated
link() {
  host_here && clear_app || return

  open_in_chrome http://$HERE:$OPENED/join
  give_name && await_screen '*: Deck, 26 cards' && said 1 'At the table: Mac, Ann' host
}

# Rejoin is gray, and leads nowhere, until the app has reached the table
rejoined() {
  showing '*: Deck, *' && return
  spot 'Rejoin Mac*table' && adb shell input tap ${=AT}
  return 1
}

# The app killed twice in a game at a table hosted on this computer: it gets its seat back from home, then by the same link
killed() {
  link && turn_cards 1 || return

  adb shell am force-stop $APP
  adb shell am start -W -n $APP/.MainActivity > /dev/null
  within $SCREEN_WAIT rejoined || fail "the seat was not had back from home within $SCREEN_WAIT s" || return

  adb shell am force-stop $APP
  open_in_chrome http://$HERE:$OPENED/join
  await_screen '*: Deck, *'
}

# A table hosted on this computer, whose invite is opened by a phone with the app: its browser brings the app to the front
invited() {
  local invite

  host_here && clear_app || return
  invite=$(grep -o 'http://.*' $LOGS/invited-host.log)
  # An invite made here leads to this computer by the address it has for itself
  OPENED=${${invite#http://*:}%%/*}
  adb reverse tcp:$OPENED tcp:$OPENED > /dev/null || fail "port $OPENED could not be reversed" || return

  open_in_chrome $invite
  give_name && tap Join && await_screen '*: Deck, 26 cards' && said 1 'At the table: Mac, Ann' host
}

# Plays the app's seat to the end of the game it is in
play_out() {
  turn_cards $TURNS && await_screen 'Game over'
}

run() {
  local started=$SECONDS outcome=PASS

  SCENARIO=$1
  SINCE=$(device_time)
  if ! $1; then
    there || fail "the emulator has gone"
    outcome=FAIL
    FAILED+=($1)
  fi

  end_scenario
  there && adb logcat -d -T "$SINCE" -s LanNeighborhood:V AndroidRuntime:E TestRunner:V > $LOGS/$1-logcat.log 2>/dev/null
  SUMMARY+=("$outcome  ${(r:9:)1} $(( SECONDS - started )) s")
}

case $BUILD in
  debug)
    APKS=(app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk)
    SCENARIOS=(night shithead hearts dominoes train uno phase10 flip7 silent away visit link killed invited)
    need $APKS[1] assembleDebug
    need $APKS[2] assembleDebugAndroidTest
    ;;
  release)
    APKS=(app/build/outputs/apk/release/app-release.apk)
    SCENARIOS=(smoke silent away visit link killed invited)
    need $APKS[1] assembleRelease
    ;;
  *)
    print "Usage: $0 [debug|release] [scenario...]"
    exit 2
    ;;
esac
need $GUEST :tools:guest:installDist
need $HOST :tools:host:installDist

if (( $# > 1 )); then
  for scenario in ${@:2}; do
    [[ $scenario == browser && -n ${PYTHON:-} ]] || (( $SCENARIOS[(Ie)$scenario] )) || { print "The $BUILD build has no scenario \"$scenario\": it has $SCENARIOS"; exit 2 }
  done
  SCENARIOS=(${@:2})
fi

if ! there; then
  print "No device to host on. Run this through scripts/emulator-lock.sh, with ANDROID_SERIAL set."
  exit 2
fi

mkdir -p $LOGS
rm -f $LOGS/*(N)
trap clean_up EXIT
trap 'exit 130' INT TERM

# A build left by an earlier run would keep its player's name and what it was allowed
uninstall
for apk in $APKS; do
  $LIMIT $INSTALL_WAIT adb install -r $apk > /dev/null || { print "$apk could not be installed"; exit 1 }
done

for scenario in $SCENARIOS; do
  run $scenario
done

print
print -l -- "Hosted night, $BUILD build:" "  "$^SUMMARY "Logs: $LOGS"
(( $#FAILED == 0 ))
