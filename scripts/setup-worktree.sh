#!/usr/bin/env bash
# Prepares a new git worktree of this repository for work: brings over the main checkout's local agent settings and
# checks out private/ when the main checkout has it. Run it from inside the new worktree. Safe to run again.
set -euo pipefail

here="$(git rev-parse --show-toplevel)"
main="$(dirname "$(git rev-parse --path-format=absolute --git-common-dir)")"
cd "$here"

if [ "$(cd "$main" && pwd -P)" = "$(pwd -P)" ]; then
  echo "This is the main checkout. Run the script from a worktree."
  exit 0
fi

# Local permissions are personal, so they are never tracked: each worktree takes the main checkout's copy.
if [ -f "$main/.claude/settings.local.json" ] && [ ! -f .claude/settings.local.json ]; then
  mkdir -p .claude
  cp "$main/.claude/settings.local.json" .claude/
  echo "copied  .claude/settings.local.json"
fi

# private/ is its own repository. The worktree gets a worktree of it on the branch of the same name, which is the one
# the Private modules check builds. Without one it stays detached on camps/main, the branch that check falls back to.
if [ -d "$main/private/.git" ] || [ -f "$main/private/.git" ]; then
  if [ -e private ]; then
    echo "skipped private/: already there"
  else
    branch="$(git branch --show-current)"
    git -C "$main/private" fetch -q origin || echo "warning: could not fetch private/, using what is local"
    if [ -n "$branch" ] && { git -C "$main/private" show-ref -q --verify "refs/heads/$branch" \
        || git -C "$main/private" show-ref -q --verify "refs/remotes/origin/$branch"; }; then
      git -C "$main/private" worktree add -q "$here/private" "$branch"
      echo "added   private/ on $branch"
    else
      git -C "$main/private" worktree add -q --detach "$here/private" origin/camps/main
      echo "added   private/ at camps/main (detached; run git switch -c $branch in private/ before changing it)"
    fi
  fi
fi

if git check-ignore -q --no-index .claude/settings.json; then
  echo "warning: .claude/ is ignored by a local rule, most likely a **/.claude/ line in"
  echo "         $(git rev-parse --path-format=absolute --git-common-dir)/info/exclude left by the old ai-tooling install."
  echo "         Remove it so new files under .claude/ show up in git."
fi
