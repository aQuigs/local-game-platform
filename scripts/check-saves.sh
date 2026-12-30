#!/usr/bin/env bash
# Some player may have a game paused that is just as any save here, so none is changed or taken away once it is on this branch. One that has to end is named in ended.txt, with why.
set -e

SAVES=tools/saves/src/main/resources/saves

# CI has only the last commit. The others come whole, since git 2.56 crashes on fetching them without what was in them (--filter) once a branch has taken in another
if [ "$(git rev-parse --is-shallow-repository)" = true ]; then
    git fetch -q --unshallow origin +refs/heads/unbranded:refs/remotes/origin/unbranded
fi

changed=$(git diff --name-only --no-renames --diff-filter=a --merge-base origin/unbranded -- "$SAVES")
[ -z "$changed" ] || { printf "%s\n" "Put these back as they were, and mend what reads them, as the KDoc of Stand says:" "$changed"; exit 1; }
