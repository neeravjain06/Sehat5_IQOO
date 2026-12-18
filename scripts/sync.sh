#!/usr/bin/env bash
# SYNC.md is the shared notebook between Sahil's and Neerav's Claude sessions.
# It lives on `main` only, so neither side has to wait for a branch merge to see it.
# While you work on a feat/* branch, this script keeps a git-ignored worktree of
# `main` at .sync/ and edits SYNC.md there.
#
#   scripts/sync.sh pull          update main and print SYNC.md   (read-only, run at session start)
#   scripts/sync.sh path          print the SYNC.md path to edit
#   scripts/sync.sh push "msg"    commit ONLY SYNC.md on main and push it
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"

# On Sahil's Mac the /usr/bin/git shim is broken; fall back to the Command Line Tools git.
if git --version >/dev/null 2>&1; then GIT=git
elif [ -x /Library/Developer/CommandLineTools/usr/bin/git ]; then GIT=/Library/Developer/CommandLineTools/usr/bin/git
else echo "sync.sh: no working git found" >&2; exit 1; fi

branch="$($GIT -C "$ROOT" rev-parse --abbrev-ref HEAD)"
if [ "$branch" = "main" ]; then
  DIR="$ROOT"                     # already on main: edit SYNC.md in place
else
  DIR="$ROOT/.sync"
  if [ ! -e "$DIR/.git" ]; then
    $GIT -C "$ROOT" fetch -q origin main
    $GIT -C "$ROOT" show-ref -q --verify refs/heads/main || $GIT -C "$ROOT" branch -q main origin/main
    $GIT -C "$ROOT" worktree add -q "$DIR" main
  fi
fi

# Bring main up to date without ever flattening merge commits (a plain `pull --rebase` replays
# merged branches commit by commit; that broke on 18 Dec). Already ahead of origin: nothing to do.
# Both moved (e.g. the other side pushed a SYNC line): rebase with merges preserved.
update() {
  $GIT -C "$DIR" fetch -q origin main
  if $GIT -C "$DIR" merge-base --is-ancestor origin/main HEAD; then return; fi
  $GIT -C "$DIR" pull -q --rebase=merges --autostash origin main
}

case "${1:-pull}" in
  pull)
    update
    cat "$DIR/SYNC.md"
    echo; echo "(edit: $DIR/SYNC.md)"
    ;;
  path)
    echo "$DIR/SYNC.md"
    ;;
  push)
    msg="${2:?usage: scripts/sync.sh push \"what changed\"}"
    update
    if $GIT -C "$DIR" diff --quiet -- SYNC.md && $GIT -C "$DIR" diff --cached --quiet -- SYNC.md; then
      echo "SYNC.md has no changes"; exit 0
    fi
    $GIT -C "$DIR" add SYNC.md
    $GIT -C "$DIR" commit -q -m "sync: $msg" -- SYNC.md
    $GIT -C "$DIR" push -q origin main
    echo "SYNC.md pushed to main: $msg"
    ;;
  *)
    sed -n '2,10p' "$0"; exit 1
    ;;
esac
