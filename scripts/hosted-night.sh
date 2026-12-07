#!/bin/zsh

# Checks that the app really hosts a game for players on other devices: it hosts on the emulator, and two guests play
# from this computer over the real network adapter, through the forwarded port of the table it opens. And the other way
# around: that it sits down at a table hosted on this computer, reached by typing where the table is.
#
#   scripts/hosted-night.sh            the debug build. HostedNightTest plays the host through two games of War, back
#                                      to the lobby and closing the table, and then through a game of Shithead to its
#                                      end; the guests must agree on every result. Then the app is played by touch: a
#                                      guest that goes silent mid-game must be cut off, a host who leaves the app for
#                                      others mid-game must keep every guest, and as a guest the app types its way to
#                                      a table here, plays its seat through both of the host's games and is told when
#                                      the table closes.
#   scripts/hosted-night.sh release    the minified build, which is what ships and which no test can drive, played by
#                                      touch: a game is dealt and played a while, and closing the table sends both
#                                      guests home. Then the silent guest, the host who looks away and the guest who
#                                      types its way in again.
#   scripts/hosted-night.sh debug away only the scenarios named after the build
#
# Run it holding the emulator: ANDROID_SERIAL=emulator-5554 scripts/emulator-lock.sh scripts/hosted-night.sh [release]
# It builds nothing, so that nothing slow happens while the emulator is held. Build first:
#   ./gradlew assembleDebug assembleDebugAndroidTest :tools:guest:installDist :tools:host:installDist
#   (assembleRelease in place of the first two for release)
# Its logs are kept under build/logs/hosted-night-<build>/, and it exits 0 only when every scenario passed.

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

# A deal of two-player War that its guest plays out in 29 turns, so that two whole games played by touch take minutes
# and not half an hour. The app is given twice that before its game is given up on.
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
SCREEN=()
RUNNING=
SCENARIO=
FAILED=()
SUMMARY=()

# What went wrong, kept apart from what a function answers with
say() {
  print -r -- "$SCENARIO: $*" >&2
}

# Put before a number of seconds and a command, kills the command if it outlives them
WITHIN=(perl -e 'alarm shift; exec @ARGV')

# Every word with the emulator has a deadline. Some of them wait for a device for as long as there is none, and a script
# left waiting holds the one emulator from every other session on the machine.
adb() {
  $WITHIN $ADB_WAIT adb "$@"
}

# Whether there is still an emulator to talk to, asked before anything that would wait for one
there() {
  [[ $(adb get-state 2>/dev/null) == device ]]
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
  adb shell am force-stop $APP > /dev/null 2>&1
}

# Leaves the computer and the emulator as they were found, however the script ends
clean_up() {
  end_scenario
  uninstall
}

# The emulator's clock, as its log is asked for everything since
device_time() {
  adb shell "date '+%m-%d %H:%M:%S.000'"
}

# Forwards the port of the table the app has opened since the scenario began, as its network adapter logs it
await_table() {
  local deadline=$(( SECONDS + OPEN_WAIT )) opened

  while (( SECONDS < deadline )); do
    if ! there; then
      say "the emulator has gone"
      return 1
    fi
    opened=$(adb logcat -d -T "$SINCE" -s LanNeighborhood:I 2>/dev/null | grep -o 'A table is open on port [0-9]*' | tail -1)

    if [[ -n $opened ]]; then
      PORT=${opened##* }
      adb forward tcp:$PORT tcp:$PORT > /dev/null && return
      say "port $PORT could not be forwarded"
      return 1
    fi
    sleep 0.5
  done

  say "no table was opened within $OPEN_WAIT s"
  return 1
}

start_guest() {
  local pid

  $GUEST 127.0.0.1 $PORT $1 0 > $LOGS/$SCENARIO-$1.log 2>&1 &
  # By way of a variable: zsh keeps "$!" as it is written when it is assigned straight to an element
  pid=$!
  GUESTS[$1]=$pid
}

# Waits for a process to exit, which is the one sign that it has
await_exit() {
  local deadline=$(( SECONDS + $2 ))

  while kill -0 $1 2>/dev/null; do
    (( SECONDS < deadline )) || return 1
    sleep 0.2
  done
}

# Holds a guest to how it should have left, and how soon: its last word, and an exit of 0 for a table that ended and
# for nothing else
left() {
  local name=$1 word=$2 within=${3:-$LEAVE_WAIT} log=$LOGS/$SCENARIO-$1.log code

  if ! await_exit $GUESTS[$name] $within; then
    say "$name was still at the table $within s on: $(tail -1 $log)"
    return 1
  fi
  wait $GUESTS[$name]
  code=$?

  if [[ $(tail -1 $log) != "Left: $word" ]]; then
    say "$name should have ended with \"Left: $word\", not \"$(tail -1 $log)\""
    return 1
  fi
  if [[ $word == ENDED && $code != 0 || $word != ENDED && $code == 0 ]]; then
    say "$name exited $code after \"Left: $word\""
    return 1
  fi
}

# Takes in the screen as it now is: each thing on it with its text, its description and where it is. A screen in motion
# can come back empty and is looked at again, but not one there is no longer an emulator to show.
look() {
  local dump=$(adb exec-out uiautomator dump /dev/tty 2>/dev/null)

  SCREEN=(${(s:<node :)dump})
  [[ -n $dump ]] || there
}

# The middle of the first thing on the screen last looked at whose text or description matches, as "x y". With
# "offered", only if it can be touched.
spot() {
  local thing place

  for thing in $SCREEN; do
    [[ $thing == *(text|content-desc)=\"${~1}\"* && $thing =~ 'bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"' ]] || continue
    place=$MATCH
    # Whether it can be touched is said of the box a thing sits in, which is told apart only by lying in the same place
    [[ ${2:-} != offered || -n ${(M)SCREEN:#*clickable=\"true\"*$place*} ]] || continue

    print $(( (match[1] + match[3]) / 2 )) $(( (match[2] + match[4]) / 2 ))
    return
  done

  return 1
}

# Looks at the screen until something shows on it, and says where. Each look takes a second or two, so nothing sleeps.
await_screen() {
  local deadline=$(( SECONDS + SCREEN_WAIT ))

  while look; do
    spot "$@" && return
    if (( SECONDS >= deadline )); then
      say "\"$1\" was not on screen within $SCREEN_WAIT s"
      return 1
    fi
  done

  say "the emulator went away while \"$1\" was looked for"
  return 1
}

tap() {
  local at

  at=$(await_screen "$@") || return 1
  adb shell input tap ${=at}
}

# The app as its player launches it for the first time, already allowed onto the local network
open_app() {
  adb shell pm clear $APP > /dev/null
  if (( $(adb shell getprop ro.build.version.sdk) >= 37 )); then
    adb shell pm grant $APP android.permission.ACCESS_LOCAL_NETWORK || { say "the local network could not be allowed"; return 1 }
  fi
  adb shell am start -W -n $APP/.MainActivity > /dev/null
}

# Answers what the app asks on the way to the first thing tapped in it. The field has the focus already.
give_name() {
  await_screen 'What should friends call you?' > /dev/null || return 1
  adb shell input text Ann
  tap Save
}

# The app hosting War for two guests who have sat down
host_by_touch() {
  open_app && tap War && give_name && tap 'Open a table' && await_table || return 1
  start_guest Bea
  start_guest Cy
  await_screen Bea > /dev/null && await_screen Cy > /dev/null
}

# Turns the app's card as often as asked, each once its deck is offered again: in War nothing moves until every seat
# has. Fewer if the game ends first: a seat that runs out of cards is offered none, and the others play on to the end at once.
turn_cards() {
  local turned=0 deadline=$(( SECONDS + SCREEN_WAIT )) at

  while (( turned < $1 )); do
    if ! look; then
      say "the emulator went away mid-game"
      return 1
    fi
    spot 'Game over' > /dev/null && return

    if at=$(spot '*: Deck, *' offered); then
      adb shell input tap ${=at}
      (( turned++ ))
      deadline=$(( SECONDS + SCREEN_WAIT ))
    elif (( SECONDS >= deadline )); then
      say "the app was offered no card within $SCREEN_WAIT s, and the game is not over"
      return 1
    fi
  done
}

# Closes the table from its game, as far as home. Back from a game under way asks what to end. From one that is over,
# the way is through the lobby, where closing asks.
close_table() {
  look

  if spot 'Game over' > /dev/null; then
    tap 'Back to the lobby' && tap 'Close table' && await_screen 'Close this table?' > /dev/null || return 1
  else
    adb shell input keyevent KEYCODE_BACK
    await_screen 'End this game?' > /dev/null || return 1
  fi

  tap 'Close table' && await_screen 'Host a game' > /dev/null
}

# A table whose host is played by one of HostedNightTest's tests, which opens it, plays as many games as said and closes
# it. The guests sit down once it opens, and must each have been shown every result, and the same ones.
played_by_test() {
  local test=$1 games=$2 name

  # Not through the function, so that what is waited for and stopped is adb itself. Its own deadline is a last resort,
  # for when this script is no longer there to stop it.
  $WITHIN $(( NIGHT_WAIT + 60 )) adb shell am instrument -w -e hostedNight true -e class $APP.HostedNightTest#$test \
    $APP.test/androidx.test.runner.AndroidJUnitRunner > $LOGS/$SCENARIO-instrument.log 2>&1 &
  RUNNING=$!

  await_table || return 1
  start_guest Bea
  start_guest Cy

  if ! await_exit $RUNNING $NIGHT_WAIT; then
    say "the host was still playing after $NIGHT_WAIT s"
    return 1
  fi
  RUNNING=

  if ! grep -q '^OK (1 test)' $LOGS/$SCENARIO-instrument.log; then
    say "HostedNightTest did not pass, see $LOGS/$SCENARIO-instrument.log"
    return 1
  fi

  for name in Bea Cy; do
    left $name ENDED || return 1

    if (( $(grep -c '^Result:' $LOGS/$SCENARIO-$name.log) != games )); then
      say "$name should have seen $games results, not $(grep -c '^Result:' $LOGS/$SCENARIO-$name.log)"
      return 1
    fi
  done

  if [[ $(grep '^Result:' $LOGS/$SCENARIO-Bea.log) != $(grep '^Result:' $LOGS/$SCENARIO-Cy.log) ]]; then
    say "the guests were shown different results"
    return 1
  fi
}

# Two games of War, the lobby between them and the table closed
night() {
  played_by_test aHostOpensATablePlaysTwoGamesWithItsGuestsAndClosesIt 2
}

# A game of Shithead to its end. Its moves name cards, some of them cards nobody has seen, and a guest has to shed its
# own with some sense for the game to end at all
shithead() {
  played_by_test aHostPlaysAGameOfShitheadToItsEndWithItsGuests 1
}

# A game dealt and played a while on the build that ships, then the table closed under it
smoke() {
  local turns=15 name

  host_by_touch || return 1
  $WITHIN $ADB_WAIT scripts/screenshot.sh hosted-night-lobby > /dev/null
  tap Deal && turn_cards $turns || return 1
  $WITHIN $ADB_WAIT scripts/screenshot.sh hosted-night-game > /dev/null
  close_table || return 1

  for name in Bea Cy; do
    left $name ENDED || return 1

    # A guest sits out a war it is not in, so it turns a few cards fewer than the host
    if (( $(grep -c '^Played' $LOGS/smoke-$name.log) < turns / 2 )); then
      say "$name turned only $(grep -c '^Played' $LOGS/smoke-$name.log) cards while the host turned $turns"
      return 1
    fi
  done
}

# A guest that says nothing is cut off by the host, which shows it as away. The guest shows it too: had the host kept
# its line, it would wake and carry on playing
silent() {
  host_by_touch && tap Deal && turn_cards 3 || return 1

  kill -STOP $GUESTS[Cy]
  sleep $SILENCE
  await_screen Offline > /dev/null || return 1
  kill -CONT $GUESTS[Cy]
  # At once: a guest still at the table seconds after it woke was never cut off
  left Cy LOST 5 || return 1

  close_table && left Bea ENDED
}

# A host who leaves the app mid-game, as to answer a text and look something up, keeps its table: its guests are still
# there when it comes back, the game goes on, and nothing is left running once the table is closed
away() {
  local name action left_at

  host_by_touch && tap Deal && turn_cards 3 || return 1

  # Two other apps, since Android spares the app before the one on screen for its first minute
  adb shell input keyevent KEYCODE_HOME
  left_at=$SECONDS
  for action in android.settings.SETTINGS android.intent.action.DIAL; do
    if [[ $(adb shell am start -W -a $action 2>&1) != *'Status: ok'* ]]; then
      say "nothing opened for $action, to put the app out of mind"
      return 1
    fi
  done

  while (( SECONDS < left_at + AWAY )); do
    for name in Bea Cy; do
      if ! kill -0 $GUESTS[$name] 2>/dev/null; then
        say "$name lost the table $(( SECONDS - left_at )) s after its host left the app: $(tail -1 $LOGS/away-$name.log)"
        return 1
      fi
    done
    sleep 1
  done

  # As its player comes back to it: the app as it was left
  adb shell am start -W -n $APP/.MainActivity > /dev/null
  turn_cards 3 && close_table && left Bea ENDED && left Cy ENDED || return 1

  if ! await_unkept; then
    say "the app was still kept running $LEAVE_WAIT s after its table closed"
    return 1
  fi
}

# A table hosted on this computer, which the app reaches as a guest does whose phone did not find it: by typing where
# it is. It plays its seat through both games of the host's night, and is told by name who closed the table.
visit() {
  local log=$LOGS/visit-host.log deadline=$(( SECONDS + OPEN_WAIT )) address=$HERE opened code

  $HOST Mac 2 $USUAL_PORT $SHORT_GAME > $log 2>&1 &
  RUNNING=$!

  until opened=$(grep -o 'on port [0-9]*' $log); do
    if (( SECONDS >= deadline )) || ! kill -0 $RUNNING 2>/dev/null; then
      say "no table was opened on this computer within $OPEN_WAIT s: $(tail -1 $log)"
      return 1
    fi
    sleep 0.2
  done
  [[ ${opened##* } == $USUAL_PORT ]] || address+=.${opened##* }

  open_app && tap 'Join a table nearby' && give_name && tap 'Enter an address' && await_screen Join > /dev/null || return 1
  adb shell input text $address
  await_screen $address > /dev/null && tap Join || return 1

  # A new deal is 26 cards to each of two seats, which neither has left when this deal has been played out
  play_out && await_screen '*: Deck, 26 cards' > /dev/null && play_out && await_screen 'Mac closed the table.' > /dev/null || return 1

  if ! await_exit $RUNNING $LEAVE_WAIT; then
    say "the host was still at its table $LEAVE_WAIT s after the app was told it had closed"
    return 1
  fi
  wait $RUNNING
  code=$?
  RUNNING=

  if [[ $code != 0 || $(tail -1 $log) != 'Closed the table' ]]; then
    say "the host should have ended by closing its table, not with \"$(tail -1 $log)\" and an exit of $code"
    return 1
  fi
  if (( $(grep -c '^Result:' $log) != 2 )); then
    say "the host should have seen two results, not $(grep -c '^Result:' $log)"
    return 1
  fi
}

# Plays the app's seat to the end of the game it is in
play_out() {
  turn_cards $TURNS && await_screen 'Game over' > /dev/null
}

# Waits for Android to be running no service of the app: one left behind would say the app is at a table it has closed
await_unkept() {
  local deadline=$(( SECONDS + LEAVE_WAIT )) services

  # No answer is not the answer that nothing runs, and whichever service last hung is listed too, another app's as well
  while services=$(adb shell dumpsys activity services $APP 2>/dev/null); [[ -z $services || $services == *ServiceRecord*$APP/* ]]; do
    (( SECONDS < deadline )) && there || return 1
    sleep 1
  done
}

run() {
  local started=$SECONDS outcome=PASS

  SCENARIO=$1
  SINCE=$(device_time)
  if ! there; then
    say "there is no emulator to host on"
    outcome=FAIL
  elif ! $1; then
    outcome=FAIL
  fi
  [[ $outcome == PASS ]] || FAILED+=($1)

  end_scenario
  there && adb logcat -d -T "$SINCE" -s LanNeighborhood:V AndroidRuntime:E TestRunner:V > $LOGS/$1-logcat.log 2>/dev/null
  SUMMARY+=("$outcome  ${(r:9:)1} $(( SECONDS - started )) s")
}

case $BUILD in
  debug)
    APKS=(app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk)
    SCENARIOS=(night shithead silent away visit)
    need $APKS[1] assembleDebug
    need $APKS[2] assembleDebugAndroidTest
    ;;
  release)
    APKS=(app/build/outputs/apk/release/app-release.apk)
    SCENARIOS=(smoke silent away visit)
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
    (( $SCENARIOS[(Ie)$scenario] )) || { print "The $BUILD build has no scenario \"$scenario\": it has $SCENARIOS"; exit 2 }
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
  $WITHIN $INSTALL_WAIT adb install -r $apk > /dev/null || { print "$apk could not be installed"; exit 1 }
done

for scenario in $SCENARIOS; do
  run $scenario
done

print
print -l -- "Hosted night, $BUILD build:" "  "$^SUMMARY "Logs: $LOGS"
(( $#FAILED == 0 ))
