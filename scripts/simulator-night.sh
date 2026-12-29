#!/bin/zsh

# Opens the app in the iPhone Simulator, on a Mac with Xcode, and has it join a table of each game named, hosted here, over the
# real network. First: ./gradlew :iphone:app:simulatorApp :tools:host:installDist
#   scripts/simulator-night.sh [game...]
# It exits 0 only when every table was dealt with the app at it. Pictures and logs go to build/simulator/.

set -u

cd "$(dirname "$0")/.."

APP=com.sqftware.gamenight
BUNDLE=iphone/app/build/GameNight.app
HOST=tools/host/build/install/host/bin/host
OUT=build/simulator
PORT=29452
# A link joins by itself only at an address such as a home network gives out, which 127.0.0.1 is not
ADDRESS=$(ipconfig getifaddr en0)
DEAL_WAIT=60

games=("$@")
(( $# )) || games=(war uno chess dominoes "8-ball pool" jenga "mouse trap")
# What each is for as read already, since that pops up over its table
read=()
for game in $games; do read+=("-shown.goal.${(C)game}" YES); done
failed=()
hosting=
device=
app=

rm -rf $OUT
mkdir -p $OUT

fail() {
  print -r -- "$*" >&2
  failed+=("$*")
}

shot() {
  xcrun simctl io $device screenshot $OUT/$1.png > /dev/null 2>&1
}

# By a name and with the notices seen to, which it otherwise asks its player about before anything else
start() {
  app=$(xcrun simctl launch --stdout="$PWD/$OUT/out.log" --stderr="$PWD/$OUT/err.log" $device $APP -player.name Bea -notices.asked YES $read) || return 1
  app=${app##* }
}

# As long as it is the one that was started, for a link opens the app anew when it is gone
check() {
  kill -0 $app 2>/dev/null && return

  fail "the app stopped $1"
  start
}

clean_up() {
  [[ -n $hosting ]] && kill $hosting 2>/dev/null
  xcrun simctl shutdown $device
}
trap clean_up EXIT

device=$(xcrun simctl list devices available | sed -n 's/^ *iPhone [^(]*(\([0-9A-F-]*\)).*/\1/p' | head -1)
xcrun simctl bootstatus $device -b > /dev/null || exit 1
# What only a newer iOS has must be weak, or the app would not open on an older one
xcrun nm -m $BUNDLE/GameNight | grep '(undefined).*BGContinuedProcessing' | grep -v weak && fail "BackgroundTasks is not linked weakly"
codesign --force --sign - $BUNDLE || exit 1
xcrun simctl install $device $BUNDLE || exit 1
# Or iOS asks its player whether the first link may open the app
xcrun simctl spawn $device defaults write com.apple.launchservices.schemeapproval "com.apple.CoreSimulator.CoreSimulatorBridge-->gamenight" $APP
start || exit 1
sleep 10
shot home
check "at home"

for game in $games; do
  log=$OUT/${game// /-}.log
  $HOST Ann 2 $PORT 7 "$game" > $log 2>&1 &
  hosting=$!

  deadline=$((SECONDS + DEAL_WAIT))
  until grep -q '^Hosting' $log || (( SECONDS > deadline )); do sleep 0.5; done
  xcrun simctl openurl $device "gamenight://$ADDRESS:$PORT"
  until grep -q '^Dealt' $log || (( SECONDS > deadline )); do sleep 0.5; done
  sleep 5
  shot ${game// /-}

  grep -q '^Dealt' $log || fail "$game was not dealt: $(tail -1 $log)"
  check "at $game"

  kill $hosting 2>/dev/null
  wait $hosting 2>/dev/null
  hosting=
  sleep 3
  check "after $game"
done

(( $#failed == 0 ))
