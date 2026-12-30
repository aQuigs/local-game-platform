#!/usr/bin/env bash
# Apps already out know what each version on this branch declares, so those lines stay as they are, and what is new goes under a later version.
set -e

WORDS=table/src/main/resources/wire-words.txt
WIRE=platform/src/main/kotlin/com/sqftware/gamenight/platform/Wire.kt

git rev-parse -q --verify origin/unbranded > /dev/null || git fetch -q --depth=1 origin unbranded:refs/remotes/origin/unbranded
git cat-file -e origin/unbranded:$WORDS 2> /dev/null || exit 0

# A raised PROTOCOL shuts every older app out, so anything goes
[ "$(git show origin/unbranded:$WIRE | grep '^const val PROTOCOL')" = "$(grep '^const val PROTOCOL' $WIRE)" ] || exit 0

awk 'NR == FNR { declared[$0]; if ($1 > latest) latest = $1 + 0; next }
     !($0 in declared) && $1 <= latest { print "Declare this under " latest + 1 " or later, not a version that is out: " $0; wrong = 1 }
     { for (i = 3; i <= NF; i++) {
         split($i, field, ":"); name = $2 "." field[1]
         if (!($0 in declared) && name in shape && shape[name] !~ /=$/ && field[2] ~ /=$/) { print "An older app fails without " name ", so raise PROTOCOL to leave it out"; wrong = 1 }
         shape[name] = field[2]
     } }
     END { exit wrong }' <(git show origin/unbranded:$WORDS) $WORDS
