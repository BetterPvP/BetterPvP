#!/usr/bin/env bash
# Claude Code Stop hook: compiles the source sets whose Java or Kotlin files changed and hands errors back to the agent.
# A turn that changed no code, or the same code as the last good compile, costs nothing.
set -u

root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel)}"
cd "$root" || exit 0
input="$(cat)"
stamp=".claude/.compile-stamp"

# The client view is a Gradle build of its own, and compiling it would download Minecraft.
files="$( { git diff --name-only HEAD; git ls-files --others --exclude-standard; } 2>/dev/null \
  | grep -E '^(plugins|services|protocol|libs|tests)/[^/]+/src/[^/]+/.*\.(java|kt)$' | grep -v '^tests/client-view/' | sort -u)"
[ -z "$files" ] && exit 0

fingerprint="$(for f in $files; do printf '%s %s\n' "$f" "$( [ -f "$f" ] && git hash-object "$f" 2>/dev/null)"; done | git hash-object --stdin)"
[ -f "$stamp" ] && [ "$(cat "$stamp")" = "$fingerprint" ] && exit 0

# plugins/core/src/main/... is the Gradle project :core, and the source set "main" compiles with "classes",
# any other set ("test", "networkTest") with "<set>Classes".
tasks="$(for f in $files; do
  IFS=/ read -r _ module _ set _ <<< "$f"
  if [ "$set" = main ]; then echo ":$module:classes"; else echo ":$module:${set}Classes"; fi
done | sort -u)"

if output="$(./gradlew $tasks -q --console=plain 2>&1)"; then
  echo "$fingerprint" > "$stamp"
  exit 0
fi

# Already blocked once this turn: let the agent stop instead of looping.
echo "$input" | grep -qE '"stop_hook_active"[[:space:]]*:[[:space:]]*true' && exit 0

# Gradle prints the compiler errors, then repeats them under "FAILURE:". Keep the first copy, or the failure report
# itself when the build broke before compiling.
output="$(echo "$output" | tr -d '\r')"
errors="$(echo "$output" | sed '/^FAILURE:/,$d' | grep -E -A2 ': error:|^e: ')"
{
  echo "Compile failed for $(echo $tasks):"
  echo "${errors:-$(echo "$output" | sed -n '/What went wrong/,/^\* Try/p')}" | tail -n 60
} >&2
exit 2
