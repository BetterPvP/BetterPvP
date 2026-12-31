#!/usr/bin/env bash
# Tries this checkout's plugins on one role of a k3d box, with no commit, no CI image and no other server restarted.
#   deploy/dev.sh push <role>    builds, sends the jars that differ from the running ones and replaces the role's server
#   deploy/dev.sh swap <role>    builds and swaps the changed classes into the server a push started, with no restart
#   deploy/dev.sh reset <role>   puts the role back on the jars of its image
#   deploy/dev.sh status         what each role runs
# BPVP_BOX is the box's ssh name (default: testbox). deploy/local.sh sets it to local. See deploy/README.md.
set -euo pipefail
usage="usage: deploy/dev.sh push <role> | swap <role> | reset <role> | status"
command=${1:?$usage}
role=${2:-}
box=${BPVP_BOX:-testbox}
cd "$(dirname "$0")/.."
[[ " push swap reset status " == *" $command "* ]] || { echo "$usage" >&2; exit 1; }
[[ $command == status || $role =~ ^[a-z]+$ ]] || { echo "$usage" >&2; exit 1; }

work=$(mktemp -d)
# Runs a command in a shell on the box
on() { if [[ $box == local ]]; then bash -c "$*"; else ssh "$box" "$@"; fi; }
remote=$(on mktemp -d /tmp/bpvp-dev.XXXXXXXX)
trap 'rm -rf "$work"; [[ -n ${handed_over:-} ]] || on rm -rf "$remote"' EXIT
tar -C deploy/dev -cf - box.sh JarSync.java | on tar -C "$remote" -xf -
# The box's shell splits its arguments again, so they are quoted for it
on_box() { on "bash $(printf '%q ' "$remote/box.sh" "$@")"; }

if [[ $command == reset || $command == status ]]; then
  on_box "$command" ${role:+"$role"}
  exit
fi

started=$SECONDS
# Gradle skips every module that did not change
./gradlew clansJars :hotswap-agent:shadowJar --console=plain -q
on_box digests "$role" $(cd build/clans && ls -- *.jar) > "$work/running"
# Only jars the role already runs count, since its image leaves out the ones other roles need
mkdir "$work/cut"
java deploy/dev/JarSync.java cut build/clans "$work/running" "$work/cut" | tr -d '\r' > "$work/changed"
changed=$(cd "$work/cut" && ls)

# With no changes, a push still gives a server its hot swap agent, and either command takes back an earlier swap
if [[ -z $changed ]] && ! grep -q '^swapped ' "$work/running" && { [[ $command == swap ]] || grep -qx pushed "$work/running"; }; then
  echo "$role already runs these plugins"
  exit 0
fi
# Every role shares the box's database, and reset does not take a migration back
if [[ $command == push && ${ALLOW_MIGRATIONS:-} != 1 ]] && grep -E -- '-migrations/.*\.sql$' "$work/changed" >&2; then
  echo "These migrations would change the database every server on the box shares. ALLOW_MIGRATIONS=1 pushes anyway." >&2
  exit 1
fi

label=$(git rev-parse --abbrev-ref HEAD)@$(git rev-parse --short HEAD)
changes=$(git status --porcelain)
[[ ! -e private/.git ]] || changes+=$(git -C private status --porcelain)
[[ -z $changes ]] || label+=+changes
echo "sending $(wc -l < "$work/changed") changed files, in: $(echo ${changed:-no plugins}) ($(( SECONDS - started ))s)"
[[ $command == swap ]] || cp build/hotswap-agent.jar "$work/"
tar -C "$work" -czf - --exclude=running --exclude=changed . | on tar -C "$remote" -xzf -
if [[ $command == swap ]]; then
  on_box swap "$role"
  echo "done in $(( SECONDS - started ))s. A restart runs the jars of the last push again."
else
  # A push finishes or rolls back on the box even when this ends early, and removes the folder itself
  handed_over=1
  on_box push "$role" "$label"
  echo "done in $(( SECONDS - started ))s. A reset of $role goes back to the image."
fi
