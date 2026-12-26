# Smoke tests

A real Paper server starts with every public plugin, and the tests check its log. The server is the [server image](../../docker/server/README.md) in the `all` role with a Postgres of its own. It has no proxy, NATS or services, so Core uses its local message bus.

| Test | What it checks |
|---|---|
| `StartupTest.everyPluginEnables` | No plugin fails to load or enable |
| `StartupTest.pluginEnabled` | Core, Clans, Champions, Shops and Progression enable, and so do both model plugins beside each other |
| `StartupTest.onlyTheOverworldLoads` | The nether and the end are off |
| `StartupTest.startupRegistersNoLessThanTheBaselineAndNoNewErrors` | What the server registers at startup, from the `Startup summary:` lines Core logs once every plugin has enabled. Each BetterPvP plugin's features, listeners and commands, and the items and recipes in each registry, may not drop below `startup-baseline.properties`, and dependency-injection errors, `relation "..." does not exist` lines (a table read before its migrations ran) and "already registered" warnings may not rise above it. A pull request that means to drop a count lowers it in the baseline in the same change |
| `StartupMeasureTest` | How `StartupTest` counts log lines, checked without a server |

`ClientViewTest` is not a test. It starts the server for the [client view](../client-view/README.md), and `smokeTest` leaves it out.

The server has no build assets, so it has no spawn, sites or islands. A scene that needs them has to set them up itself.

## Running them

The tests need Docker and an image built from your branch:

```bash
./gradlew shadowJar
PLUGIN_STORE_BUCKET=<bucket> docker/server/stage.sh build/image
docker build -t ghcr.io/betterpvp/server:local build/image
./gradlew :smoke-test:smokeTest
```

`SMOKE_IMAGE` picks another image. The server log lands in `tests/smoke-test/build/smoke-logs/server.log`.

`./gradlew test` never runs them.

## In CI

The `Smoke test` workflow runs them on pull requests into `camps/main`. When a pull request changes only docs, tests or other files the server never loads, the check passes without starting a server. The list is in the workflow's "Check what changed" step, and anything not on it starts one. The workflow builds the suite without the private modules, stages the image from the plugin store with the same secrets as the `Server image` workflow, and uploads the server log when a test fails. A pull request from a fork has no secrets, so the workflow skips the tests and says so.

Started by hand with a `scene`, the workflow takes screenshots of the server from a real client instead and doesn't run the tests.
