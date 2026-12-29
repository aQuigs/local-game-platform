#!/bin/zsh

# Opens the app in the iPhone Simulator, on a Mac with Xcode, and has it join a table of each game named, by itself or by its module,
# or of every game, hosted here, over the real network. First: ./gradlew :iphone:app:simulatorApp :tools:host:installDist :tools:guest:installDist
#   scripts/simulator-night.sh [game...]
# It exits 0 only when every table was dealt with the app at it. Pictures and logs go to build/simulator/.

set -u
setopt extendedglob

cd "$(dirname "$0")/.."

APP=com.sqftware.gamenight
BUNDLE=iphone/app/build/iphonesimulator/GameNight.app
HOST=tools/host/build/install/host/bin/host
GUEST=tools/guest/build/install/guest/bin/guest
OUT=build/simulator
PORT=29452
# A link joins by itself only at an address such as a home network gives out, which 127.0.0.1 is not
ADDRESS=$(ipconfig getifaddr en0)
DEAL_WAIT=60
# Who sits down beside Ann, who hosts, and Bea on the iPhone
OTHERS="Cy Dee Eve Fay Gus Hal Ida Jo Kit Lou"

# Each after how many it takes
tables=("${(@f)$($HOST --tables "$@")}")
[[ -n $tables ]] || { print -r -- "no such game: $*" >&2; exit 1 }
# What each is for as read already, since that pops up over its table
read=()
for table in $tables; do read+=("-shown.goal.${table#* }" YES); done
failed=()
playing=()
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
  (( $#playing )) && kill $playing 2>/dev/null
  xcrun simctl shutdown $device
}
trap clean_up EXIT

device=$(xcrun simctl list devices available | sed -n 's/^ *iPhone [^(]*(\([0-9A-F-]*\)).*/\1/p' | head -1)
xcrun simctl bootstatus $device -b > /dev/null || exit 1
# What only a newer iOS has must be weak, or the app would not open on an older one
xcrun nm -m $BUNDLE/GameNight | grep '(undefined).*BGContinuedProcessing' | grep -v weak && fail "BackgroundTasks is not linked weakly"
codesign --force --sign - $BUNDLE || exit 1
xcrun simctl install $device $BUNDLE || exit 1
# Among the phone's other apps, with its icon
sleep 5
shot installed
# Or iOS asks its player whether the first link may open the app
xcrun simctl spawn $device defaults write com.apple.launchservices.schemeapproval "com.apple.CoreSimulator.CoreSimulatorBridge-->gamenight" $APP
start || exit 1
sleep 10
shot home
check "at home"

# Whether the app sits at this table once it is dealt
sits() {
  local players=${1%% *} game=${1#* }
  local name=${${(L)game}//[^a-z0-9]##/-}
  local log=$OUT/$name.log

  $HOST Ann $players $PORT 7 "${(L)game}" > $log 2>&1 &
  playing=($!)

  local deadline=$((SECONDS + DEAL_WAIT))
  until grep -q '^Hosting' $log || (( SECONDS > deadline )); do sleep 0.5; done
  xcrun simctl openurl $device "gamenight://$ADDRESS:$PORT"
  for other in ${${(s: :)OTHERS}[1,players-2]}; do
    $GUEST 127.0.0.1 $PORT $other > $OUT/$name-$other.log 2>&1 &
    playing+=($!)
  done
  until grep -q '^Dealt' $log || (( SECONDS > deadline )); do sleep 0.5; done
  sleep 5
  shot $name

  grep -q '^Dealt' $log && ! grep -q '^Away: .*Bea' $log
  local sat=$?
  check "at $game"

  kill $playing 2>/dev/null
  wait $playing 2>/dev/null
  playing=()
  sleep 3
  check "after $game"

  return $sat
}

for table in $tables; do
  # Once more, since an app that hears nothing for a while asks anew, and is too late where the host, unlike a person, has dealt at once
  sits $table || sits $table || fail "the app did not get to sit at ${table#* }"
done

(( $#failed == 0 ))
