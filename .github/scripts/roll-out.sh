#!/usr/bin/env bash
# Points deploy/network/image.yaml at SHA once every image the network runs is pushed for it, and pushes that commit.
# Both image workflows run it, so whichever finishes last rolls the commit out. An older commit never replaces a newer one.
set -euo pipefail
: "${SHA:?}" "${BRANCH:?}"
file=deploy/network/image.yaml

images=(server proxy)
for service in placement-service clans-service ledger-service sessions-service; do
  [[ -f $service/build.gradle.kts ]] && images+=("$service")
done
for image in "${images[@]}"; do
  if ! docker manifest inspect "ghcr.io/betterpvp/$image:$SHA" >/dev/null 2>&1; then
    echo "$image:$SHA is not pushed yet, the other workflow rolls it out"
    exit 0
  fi
done

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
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
  printf '# CI writes the commit whose images it pushed last on network/preview, and Argo CD rolls it out.\nimage:\n  tag: %s\n' "$SHA" > "$file"
  git commit -q -m "Roll out ${SHA:0:12}" "$file"
  if git push -q origin "HEAD:$BRANCH"; then
    echo "rolled out $SHA"
    exit 0
  fi
  sleep $((attempt * 5))
done
echo "could not push $file" >&2
exit 1
