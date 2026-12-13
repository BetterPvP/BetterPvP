#!/usr/bin/env bash
# Runs a box on one commit as a whole: its images, the charts Argo CD renders from it, and its own check scripts.
#   deploy/pin.sh <commit>   pins the box to <commit>, with a worktree of it beside this checkout for its checks
#   deploy/pin.sh ci         goes back to the images CI pushed last and the charts the box followed before
# The commit has to be pushed, since Argo CD fetches the charts from GitHub, and CI has to have built its images.
set -euo pipefail

repo=$(git -C "$(dirname "$0")" rev-parse --show-toplevel)
target=${1:?usage: deploy/pin.sh <commit> | ci}

if [[ $target == ci ]]; then
  BPVP_TAG=ci "$repo/deploy/up.sh"
  # Worktrees of earlier pins are no longer needed
  git -C "$repo" worktree list --porcelain | sed -n 's/^worktree //p' | grep '/pin-[0-9a-f]\{40\}$' |
    while read -r pinned; do git -C "$repo" worktree remove --force "$pinned" && echo "removed $pinned"; done
  exit 0
fi

git -C "$repo" fetch --quiet origin
# The full SHA, since image tags and Argo CD revisions are both full commits
commit=$(git -C "$repo" rev-parse --verify "$target^{commit}")
worktree=${BPVP_PIN_DIR:-$(dirname "$repo")}/pin-$commit
if [[ ! -d $worktree ]]; then
  # Its own worktree, so the shared checkout others use stays where it is
  git -C "$repo" worktree add --detach "$worktree" "$commit" >/dev/null
fi
# This checkout's up.sh pins the charts with the images and remembers what to go back to, which an older commit's
# would not. The charts themselves come from git at the commit.
BPVP_TAG=$commit "$repo/deploy/up.sh"
echo
echo "box pinned to $commit"
echo "Check it with that commit's scripts: $worktree/deploy/check.sh"
echo "Go back with: $repo/deploy/pin.sh ci"
