#!/usr/bin/env bash
# Points deploy/network/image.yaml at the newest commit on BRANCH whose images are all pushed, and pushes that commit.
# SHA picks a commit instead. An older commit never replaces a newer one.
set -euo pipefail
: "${BRANCH:?}"
file=deploy/network/image.yaml

images=(server proxy)
for service in placement-service clans-service ledger-service sessions-service files-service; do
  [[ -f services/$service/build.gradle.kts ]] && images+=("$service")
done
pushed() {
  local image
  for image in "${images[@]}"; do
    docker manifest inspect "ghcr.io/betterpvp/$image:$1" >/dev/null 2>&1 || return 1
  done
}

git fetch -q origin "$BRANCH"
if [[ -n ${SHA:-} ]]; then
  pushed "$SHA" || { echo "not every image is pushed for $SHA" >&2; exit 1; }
else
  # Roll-out commits get no images of their own, so the search passes over them.
  for candidate in $(git rev-list --first-parent -n 50 "origin/$BRANCH"); do
    if pushed "$candidate"; then
      SHA=$candidate
      break
    fi
  done
  [[ -n ${SHA:-} ]] || { echo "no commit among the last 50 on $BRANCH has every image pushed" >&2; exit 1; }
fi
echo "images are pushed for $(git log -1 --format='%h %s' "$SHA")"

# Env vars rather than git config, so a local run doesn't change the repo's identity.
export GIT_AUTHOR_NAME="github-actions[bot]" GIT_AUTHOR_EMAIL="41898282+github-actions[bot]@users.noreply.github.com"
export GIT_COMMITTER_NAME=$GIT_AUTHOR_NAME GIT_COMMITTER_EMAIL=$GIT_AUTHOR_EMAIL
for attempt in 1 2 3 4 5; do
  git fetch -q origin "$BRANCH"
  git reset -q --hard "origin/$BRANCH"
  current=$(sed -n 's/^  tag: *//p' "$file")
  if [[ $current == "$SHA" ]]; then
    echo "$file already has $SHA"
    exit 0
  fi
  if git cat-file -e "$current^{commit}" 2>/dev/null && ! git merge-base --is-ancestor "$current" "$SHA"; then
    echo "$file has $current, which is newer than $SHA"
    exit 0
  fi
  printf '# The Roll out workflow writes the commit to run here, and Argo CD rolls it out.\nimage:\n  tag: %s\n' "$SHA" > "$file"
  git commit -q -m "Roll out ${SHA:0:12}" "$file"
  if git push -q origin "HEAD:$BRANCH"; then
    echo "rolled out $SHA"
    exit 0
  fi
  sleep $((attempt * 5))
done
echo "could not push $file" >&2
exit 1
