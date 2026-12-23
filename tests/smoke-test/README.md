# Smoke tests

Bots join a real Paper server and play through the basics. The server is the [server image](../../docker/server/README.md) in the `all` role with a Postgres of its own. It has no proxy, NATS or services, so Core uses its local message bus.

The bots use [MCProtocolLib](https://github.com/GeyserMC/MCProtocolLib), which speaks the server's protocol (26.3, protocol 777). They join in offline mode, so the test server sets `online-mode=false`.

| Test | What it checks |
|---|---|
| `JoinTest.everyPluginEnables` | No plugin fails to load or enable |
| `JoinTest.pluginEnabled` | Core, Clans, Champions, Shops and Progression enable |
| `JoinTest.newPlayerGetsAClientAndLeavesCleanly` | A new player gets the `New>` join message and a `clients` row, stays connected for a few seconds and leaves without a server error |
| `ClanTest.playerCreatesAClanAndClaimsLand` | `/clan create` makes the clan and its leader row, and `/clan claim` in the main world saves the chunk |
| `StartupTest` | What the server registers at startup, from the `Startup summary:` lines Core logs once every plugin has enabled. Each BetterPvP plugin's features, listeners and commands, and the items and recipes in each registry, may not drop below `startup-baseline.properties`, and dependency-injection errors, `relation "..." does not exist` lines (a table read before its migrations ran) and "already registered" warnings may not rise above it. A pull request that means to drop a count lowers it in the baseline in the same change |
| `StartupMeasureTest` | How `StartupTest` counts log lines, checked without a server |
| `BlockBreakTest` | Core's block-break framework answers real dig packets. Dirt by hand takes its time and then breaks and is acknowledged. A tap leaves the block. A block with no hardness and creative digging break at once |

`ClientViewTest` is not a test. It starts the server for the [client view](../client-view/README.md), and `smokeTest` leaves it out.

New players start in the travel hub (the `void` world). A test that needs the main world moves its bot there over RCON with `SmokeServer.console`. Use the namespaced `minecraft:teleport`, because Core's `/tp` shadows the vanilla one and does nothing from the console.

The server has no build assets, so it has no spawn, sites or islands. A flow that needs them has to set them up itself.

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

The `Smoke test` workflow runs them on every pull request into `camps/main`. It builds the suite without the private modules, stages the image from the plugin store with the same secrets as the `Server image` workflow, and uploads the server log when a test fails. A pull request from a fork has no secrets, so the workflow skips the tests and says so.

Started by hand with a `scene`, the workflow takes screenshots of the server from a real client instead and doesn't run the bots.
