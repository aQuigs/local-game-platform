#!/usr/bin/env bash
# Apps already out know what each version on main declares, so those lines stay as they are, and what is new goes under a later version.
set -e

WORDS=table/src/main/resources/wire-words.txt

git rev-parse -q --verify origin/main > /dev/null || git fetch -q --depth=1 origin main:refs/remotes/origin/main
git cat-file -e origin/main:$WORDS 2> /dev/null || exit 0

awk 'NR == FNR { declared[$0]; if ($1 > latest) latest = $1 + 0; next }
     !($0 in declared) && $1 <= latest { print "Declare this under " latest + 1 " or later, not a version that is out: " $0; wrong = 1 }
     END { exit wrong }' <(git show origin/main:$WORDS) $WORDS
