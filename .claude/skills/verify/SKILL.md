---
name: verify
description: >
  Checks that a change to BetterPvP works, by running the tests that fit what changed and reporting what they prove and
  what they don't. Use after finishing a change, before opening a pull request, or when asked to verify, test or prove
  that something works.
---

# /verify

1. List what changed against the base branch, uncommitted work included:
   `git fetch origin camps/main`, then `git diff --stat $(git merge-base origin/camps/main HEAD)` and `git status --short`.
2. Pick the checks from the table in `docs/TESTING.md`. Run what the change needs, not the whole suite. Nothing to run
   for a change to docs only: check that its links, paths and commands exist.
3. Run them. When something fails, fix the cause and re-run only what failed. Never disable a test, loosen its
   assertion, lower a floor or add to an allowlist to get a pass.
4. For a bug fix, confirm the new test fails without the fix.
5. When translations changed, list the keys a locale lacks. Every line printed is missing:

   ```bash
   for en in $({ git diff --name-only $(git merge-base origin/camps/main HEAD) -- '*/translations/*.properties'; git ls-files -o --exclude-standard -- '*/translations/*.properties'; } | sed 's/_[a-z]*\.properties$/_en.properties/' | sort -u); do
     for lang in es ar fr nl de pl ru zh ja ko ms; do
       comm -23 <(grep -oE '^[a-z][^=[:space:]]*' "$en" | sort -u) <(grep -oE '^[a-z][^=[:space:]]*' "${en%_en.properties}_$lang.properties" | sort -u) | sed "s/^/$lang /"
     done
   done
   ```

6. Report each check with its command and result, skipped tests included, then what they don't cover. Turn that into steps for a person: what to
   do in game, and what should happen. Don't join a server yourself, and don't call a check passed that did not run.

If Docker isn't running, start it. If it can't start, leave the cross-service tests to the pull request's checks and say
so.
