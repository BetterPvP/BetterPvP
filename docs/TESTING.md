# Testing

How to check a change before it goes in a pull request, and what CI checks after.

## Which tests a change needs

| Change | Run | Needs |
|---|---|---|
| Logic in one module | `./gradlew :<module>:test` | Docker for some tests in core, proxy and the services |
| A listener, command, feature or menu | A test that boots the plugin with `PluginHarness`, then `./gradlew :<module>:test` | |
| `@RunsOn`, `@PluginAdapter`, or a new feature | The same, then `./gradlew test -PupdateFeatureDocs` to rewrite `docs/features-by-role.md` | |
| Messages, a service, a protocol module, sessions or placement | `./gradlew :<service>:test` for each service involved, then `./gradlew :core:networkTest :clans:networkTest` | Docker |
| A migration | The tests of the module that owns it, which run it against Postgres | Docker for the services |
| Constructors, modules or plugin lookups | `./gradlew diAllowlist` | |
| What a server registers at startup | The `Smoke test` workflow on the pull request | CI secrets |
| What a menu, item or model looks like | The `Smoke test` workflow with a scene, see [client view](../tests/client-view/README.md) | CI secrets |
| The build mod | `./gradlew -p mods/build-mod build runClientGameTest`, see [its README](../mods/build-mod/README.md) | `xvfb` and a Vulkan driver on Linux |
| How something looks, feels or plays | A person, on the test box | |

Without Docker, some of these tests fail and others are skipped while the build still passes. Read the skipped count in
`<module>/build/test-results/test/` before you say something was tested.

A change in `core` or a shared library also runs the tests of the modules that use it: `./gradlew test`.

## Writing tests

- Unit tests use JUnit 5 and MockBukkit.
- To test a flow through a plugin, boot its real Dagger component with `PluginHarness` from core's test fixtures, fire a
  Bukkit event and assert on the service it reaches. It runs in MockBukkit over an embedded Postgres, so it needs no
  Docker. `ShopsHarness` and `ProgressionHarness` show the setup.
- Cross-service tests run real NATS, Postgres and the services in Docker. They live in the `networkTest` source set, not
  `test`.
- [tests/smoke-test](../tests/smoke-test/README.md) starts a real server and checks that every plugin enables.
  `./gradlew test` never runs it.

## Coverage

- `./gradlew test coverageFloors` prints each module's line coverage and fails if one is below its floor in
  `<module>/coverage-floor`. CI counts the cross-service tests too, so with Docker running use
  `./gradlew test :core:networkTest :clans:networkTest coverageFloors` to see the same numbers. Generated jOOQ and
  Lombok code don't count.
- When the table says a floor can rise, raise it in the same pull request. Lowering a floor needs a reason in the pull
  request description.
- `<module>/coverage-target` holds where the floor is heading, shown in the Target column. Money and player placement
  aim above the 80% services bar, game modules at 40%.
- A key like `core.framework.economy` is a package of a module, with its own floor and target. Each module keeps its
  floors and targets in files of its own, which may only name its own keys, so pull requests for different modules don't
  conflict.
- Once a pull request adds or edits 100 counted lines, tests have to run 60% of them, or the `coverage` job fails. Check
  it with `./gradlew test newCodeCoverage`, which compares with `origin/camps/main` and lists the files with the most
  untested new lines. Lines moved from elsewhere in the same change don't count, and a module without tests counts as
  untested. The minimum is in `NewCodeCoverage`. Changing it needs a reason in the pull request description.

## What CI runs

- `test.yml` runs the unit tests, the cross-service tests, coverage and `diAllowlist` on every pull request.
- The `Smoke test` workflow starts a real server on pull requests into `camps/main`. A pull request that changes only
  docs, tests or other files the server never loads passes the check without starting one.
- `build-mod.yml` builds the build mod and starts the game with it when the mod or its messages change.
- The public build has no `private/`. On pull requests into `camps/main`, the `Private modules` check checks out
  BetterPvP-Private (the same-named branch, or `camps/main`), compiles its modules and runs `NoGuiceTest` with them. Its
  log shows only what failed, never private source.
- In a local Claude Code session, the Stop hook in `.claude/settings.json` compiles the source sets you changed. It needs
  only bash, which Git for Windows provides. Claude Code project threads in the cloud
  don't load it, so compile there yourself.
