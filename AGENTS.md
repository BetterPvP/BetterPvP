# AGENTS.md

Guidance for AI agents (Claude Code, Codex, Junie and others) working in this repository. `CLAUDE.md` imports this file.

BetterPvP is a Minecraft network: Paper plugins for the game servers, a Velocity plugin for the proxies, and a few small Java services. They talk to each other over NATS and run on Kubernetes. [docs/NETWORK.md](docs/NETWORK.md) shows how it all fits together.

## Branches, commits and pull requests

- Work is tracked on [plan.brauw.dev](https://plan.brauw.dev/betterpvp). Pick up the ticket you were given, or create one for new work, and follow its acceptance criteria.
- Branch off `camps/main` and open the pull request back into `camps/main`, unless the ticket says otherwise.
- Name branches with Itsaplan's template: `camps/CLANS-123-short-description`. Work without a ticket uses `camps/short-description`.
- Never put an agent or tool name such as `claude`, `codex` or `junie` in a branch name.
- Never attribute a commit or pull request to an AI. Leave out `Co-Authored-By` trailers that name an agent, and never add "Generated with Claude Code" or a similar line. Commits use the git identity configured on the machine.
- Start the pull request title with the ticket key when there is one (`CLANS-123 Short summary`), then describe the outcome in plain words, not a list of files.
- Fill in `.github/pull_request_template.md`. Map each acceptance criterion to the test that checks it, or say it needs a playtest.
- Before opening a pull request, have the branch reviewed against these rules. Claude Code has the `slop-reviewer` agent for it in `.claude/agents/`.
- Keep a pull request under 400 changed lines outside tests. Split bigger work into slices that each work end to end (see `.github/ISSUE_TEMPLATE/slice.md`).
- Squash-merge, and write the commit message yourself so GitHub doesn't copy co-author trailers from the branch.
- Don't merge, push to `camps/main` directly, or roll anything out unless you were asked to.

## Layout

Modules are grouped by kind. Each keeps its Gradle name wherever its folder is, so `./gradlew :clans:test` and `project(":core")` don't name the group. Below, `<module>` means a module's folder, such as `plugins/core`.

| Folder | Module | What it is |
|---|---|---|
| `plugins/` | `core` | The shared Paper plugin every server runs: clients, chat, commands, items, menus, translations, database, stats, the message bus and Agones integration |
| | `clans` | The Clans game mode: clans, camps, islands, voyages, world content |
| | `champions` | Classes, skills and builds |
| | `progression` | Professions such as mining and woodcutting |
| | `shops` | Shops, shopkeeper NPCs and the auction house |
| | `game` | Minigame framework used by Champions |
| | `proxy` | The Velocity plugin: placement on join, maintenance, resource packs, `/server` |
| `services/` | `placement-service` | Decides which server each player and camp goes to, and allocates servers through Agones |
| | `sessions-service` | Keeps the lease on which server owns each player |
| | `clans-service` | Applies clan changes in order. Runs as a single replica |
| | `ledger-service` | Balances and postings, each call all or nothing |
| | `files-service` | The files page: browse and download the files of the network's pods |
| `protocol/` | `network-protocol`, `clans-protocol`, `sessions`, `ledger` | Message types and topics shared between plugins and services |
| `libs/` | `structure-format` | Schematic capture and loading |
| | `metrics` | Prometheus exporter and NATS metrics |
| | `service-lease` | The lease a service holds so only one instance does the work |
| | `hotswap-agent` | The Java agent that swaps changed classes into a test box server for `deploy/dev.sh` |
| `tests/` | `smoke-test` | Bots join a real server and play through the basics, and its startup is checked against `startup-baseline.properties` |
| `deploy/` | | Helm charts, Argo CD apps and scripts for the cluster. Read `deploy/README.md` and `deploy/NODES.md` before changing anything there |
| `docker/` | | The server and proxy images |
| `private/` | | Paid and private modules (dungeons, events, store). Only present when that repository is checked out there |

`plugins/clans/shelved/` holds features that are parked. Don't build on it.

[docs/systems/](docs/systems/README.md) has a write-up for each larger subsystem, such as sites, settlers, construction and the network layer. Read the one for a subsystem before changing it, and update it in the same pull request.

## Build and test

- Java 25 toolchain, Gradle wrapper. The Paper API version and every library are in `settings.gradle.kts`.
- Build everything: `./gradlew build`. Plugin jars: `./gradlew shadowJar`.
- Unit tests: `./gradlew test`, or one module with `./gradlew :clans:test`. They use JUnit 5 and MockBukkit.
- To test a flow through a plugin, boot its real Dagger component with `PluginHarness` from core's test fixtures, fire a Bukkit event and assert on the service it reaches. It runs in MockBukkit over an embedded Postgres, so it needs no Docker. `ShopsHarness` and `ProgressionHarness` show the setup.
- Cross-service tests run real NATS, Postgres and the services in Docker: `./gradlew :core:networkTest :clans:networkTest`. They live in the `networkTest` source set, not `test`.
- CI runs both on every pull request (`.github/workflows/test.yml`), and both have to pass.
- Public CI builds without `private/`. The `Private modules` check checks out BetterPvP-Private (the same-named branch, or camps/main) on pull requests into camps/main, compiles its modules and runs `NoGuiceTest` with them. Its log shows only what failed, never private source.
- Run the tests for the modules you touched before opening a pull request. Add a unit test for each `[auto]` acceptance criterion.
- Check line coverage with `./gradlew test coverageFloors`. It prints each module's coverage and fails if one is below its floor in `<module>/coverage-floor`. CI counts the cross-service tests too, so with Docker running use `./gradlew test :core:networkTest :clans:networkTest coverageFloors` to see the same numbers. Generated jOOQ and Lombok code don't count.
- `<module>/coverage-target` holds where the module's floor is heading, shown in the table's Target column. Money and player placement aim above the 80% services bar, game modules at 40%. A key like `core.framework.economy` is a package of a module, with its own floor and target, kept in that module's files.
- Each module keeps its floor and target in files of its own, so pull requests for different modules don't conflict. A file may only name its own module's keys.
- New code is held to more than its module's average: once a pull request adds or edits 100 counted lines, tests have to run 60% of them, or the `coverage` job fails. Give a new feature a test that boots its plugin with the harness and plays its flow. Check it locally with `./gradlew test newCodeCoverage`, which compares with `origin/camps/main` and lists the files with the most untested new lines. Lines moved from elsewhere in the same change don't count, and a module without tests counts as untested. The minimum is in `NewCodeCoverage`. Changing it needs a reason in the pull request description, like a floor.
- Floors only rise. When the table says a floor can rise, raise it in the same pull request. Lowering a floor needs a reason in the pull request description.
- `./gradlew diAllowlist` fails when a main source imports `com.google.inject` or `org.reflections`, calls `getInjector()`, or looks services up as a locator (`getPlugin(X.class).getServices()`, a static field set from `getServices()`, or a plugin's Dagger component read outside its main class, such as `getPlugin(X.class).getComponent()`), and isn't listed in `di-allowlist` at the repository root. Pass services through constructors instead. A plugin uses another plugin through its `<Plugin>Services` interface, which the main class passes into its component's factory. The list holds only the proxy's Velocity entry point: never add to it. It also fails when a main source other than a plugin's main class looks a plugin up with `getPlugin(X.class)` or `JavaPlugin.getPlugin(...)` and isn't listed in `plugin-lookup-allowlist`. Take the plugin through the constructor. That list only shrinks. CI runs it on every pull request.
- On Windows, git needs `core.longpaths` set to check out the whole tree.
- In a new git worktree, run `bash scripts/setup-worktree.sh` once. It copies the main checkout's `.claude/settings.local.json` and checks out `private/` when the main checkout has it. Tools that create worktrees can run it as their setup command.
- For Claude Code, `.claude/settings.json` adds a Stop hook that compiles the source sets you changed. It needs only bash, which Git for Windows provides.

## Code conventions

- **Dependency injection is Dagger.** Core and every plugin build their services with it, and Guice is not on the classpath (`NoGuiceTest`). Classes are jakarta `@Singleton` and take dependencies through an `@Inject` constructor. Don't reach for static singletons or look services up.
- **Assisted injection** is for a class that needs services and also values only known when it is built, such as a skill override built for an augment tier from the behaviour it rewrites. Mark its constructor `@AssistedInject` and those values `@Assisted` (`@Assisted("name")` when two share a type), give it a nested `@AssistedFactory interface Factory`, and inject the factory instead of the services. A class built only from such values keeps a plain constructor. Tests can pass a lambda as the factory.
- **A plugin** has:
  - a `<Plugin>Component` that depends on `CoreServices`. It can only use the core services listed there. To offer one more, add it to `CoreServices`, in alphabetical order.
  - a `<Plugin>Module` that puts each feature into the feature map with `@Binds @IntoMap @ClassKey(SomeFeature.class)`.
  - one class per feature that extends `BaseFeature`. Its injected constructor takes everything the feature registers and hands it over with `listen(...)`, `command(...)`, `tick(...)`, `reload(...)` and `provide()` (items, leaderboards, tips, achievements), so the constructor is the feature's manifest. `enable()` and `disable()` handle anything else. `FeatureRegistry` builds a feature only when its `@RunsOn` and `@PluginAdapter` allow it on this server. A feature that runs everywhere has no `@RunsOn` at all. `@RunsOn(ServerRole.ALL)` only widens a class inside a narrower package, and the roles tests reject a list of every role. `onAll = false` keeps a feature off the all-in-one `all` server, and `@RunsOn({})` puts it only there. [docs/features-by-role.md](docs/features-by-role.md) lists where each feature runs. After changing either annotation, rewrite it with `./gradlew test -PupdateFeatureDocs`.
  - no classpath scanning. Write injected constructors out and keep them package-private, not Lombok-generated.
  - sub-commands wired explicitly. A small, fixed set is constructor parameters of the parent command. A large or open-ended set, such as `/clan`'s, goes in a module with one `@Binds @IntoSet` per sub-command. The parent sorts the set by name once in its constructor, because set order is not guaranteed. A test then asserts that every sub-command class is bound exactly once.
  - two tests built on core's test fixtures (`testImplementation(testFixtures(project(":core")))`). A binding test asserts `FeatureChecks.unboundHandlers("<package>")` is empty. A roles test compares `featuresPerRole(featuresIn(<Plugin>Module.class))` with a table of which features run on each role. See Shops' tests.
- **Core** is built the same way. `CoreComponent` is the `CoreServices` plugins get, and core's own features sit in `Core{Item,World,System}Features`.
- **Config** for new code is a typed class per feature: a Lombok `@Value` class with a static `read(ExtendedYamlConfiguration)` that reads each value with a `getOrSave` method, so missing defaults get written to the file. Provide it as a `@Singleton` `TypedConfig<X>` from `TypedConfig.of(plugin, X::read)`, which reads `config.yml`. Callers hold the `TypedConfig` and call `get()` each time they need a value, and the plugin's reload re-reads it. `FishingConfig` in Progression is the example.
- **Logging** uses Lombok's `@CustomLog`. Lombok is used throughout (`@Getter`, `@Builder`, and so on).
- **Database** access is Postgres through jOOQ. Schema changes are Flyway migrations under `<module>/src/main/resources/<module>-migrations/postgres/<area>/`, named `V<yyyyMMdd>_<n>__<Description>.sql`. Never edit a migration that has shipped. Add a new one.
- **Don't block the main thread** with database or network calls. Do them async and come back to the main thread to touch the world or a player.
- **Talking between servers** goes through `MessageBus` in `plugins/core/.../framework/net`: `publish` to tell every server something, `request` or `ask` when an answer has to come back. Handlers run off the main thread. Payloads are flat string maps. Put the topic and message keys in the matching protocol module so plugins and services share them. Tests use `LocalMessageBus` or `RecordingMessageBus`, not NATS.
- **Anything a player could trigger repeatedly**, such as tab completion or chat, must not make a network call each time. Answer from a cache kept warm in the background, and cap the results.
- Comments explain why, in plain sentences. Keep them short, and don't narrate what the code already says.

## Player-facing text

All text a player sees is translated. Never hard-code English in a message, item, menu or command reply.

- Text lives in `<module>/src/main/resources/translations/<module>_<lang>.properties`. Use `Translations.component(key, args...)` for one line and `Translations.componentLines(key, args...)` for multi-line lore.
- Keys look like `<module>.<area>.<thing>.<part>`, for example `clans.menu.camp.title`, `core.item.<id>.name` and `champions.skill.<role>.<skill>.description`.
- Twelve locales ship: `en`, `es`, `ar`, `fr`, `nl`, `de`, `pl`, `ru`, `zh`, `ja`, `ko` and `ms`. Add every new key to all twelve files. A missing key falls back to English at runtime, but a pull request isn't done until all twelve have it.
- Values are plain `MessageFormat`: `{0}` placeholders, apostrophes doubled (`can''t`), no MiniMessage tags. Style and colour arguments in Java with Adventure components.
- Keep components unresolved until they're sent. Item names and lore are translated per player at the packet boundary, and menu titles through Paper's `GlobalTranslator`. Don't bake English into an item or a stored component.

## House rules

Code:

- Every log call ends in `.submit()`, or nothing is emitted.
- `@UpdateEvent` methods are public and live in a registered listener. The executor finds them with `getMethods()`, so a non-public one never runs.
- Imports, not fully qualified names, unless two imported types share a simple name.
- Lombok `@Value` or `@Data`, never `record`.
- Composition over inheritance. Capabilities are components (`ItemComponent`, `addBaseComponent`), not abstract base classes, and base classes hide no wiring.
- A class earns its file by holding state or owning a decision that varies. No interface with two implementations for a choice you control. Split long classes by responsibility.
- Stores, orchestration and transfer sit behind an interface bound in the plugin's Dagger module. No registry or config key picks the implementation.
- Inline a literal used in fewer than three places. Font keys are always inline, except menu text, which always uses `Resources.Font.UI`.
- No loops over throwaway arrays (`for (x : new double[]{a, b})`).
- Leave shared listeners alone. Make new code fit through Bukkit events instead of editing an existing listener.
- Don't build on `PlayerDelayedActionEvent`, which is being retired. Own the controller, the tick and the interrupts.
- In-world features are managed in-world, through an NPC or prop with nested menus. Commands are for staff.
- Boss bars track their viewers in a `Set<Player>` of their own. Never iterate `BossBar.viewers()` to remove them.

Writing:

- Javadocs describe the end state in the present tense, never what a class replaced. Not every type needs one.
- Describe the mechanism, not the game fiction, log messages included.
- Docs use no em-dashes or semicolons, and don't explain a design decision unless asked.

## Network and deployment

- Every server and service runs in the `bpvp` namespace, and Argo CD syncs it from `camps/main`.
- A merge only builds images. Nothing reaches the cluster until someone runs the "Roll out the network" action. The exception is a change to `deploy/` on its own, which applies as soon as it's merged.
- Server roles are `spawn`, `resource`, `camp`, `dungeon` and `event`, set in `deploy/network/values.yaml`. Every server shares the `network` realm and the NATS prefix `bpvp`.
- Don't run `kubectl`, `deploy/up.sh`, `deploy/down.sh` or the rollout action against a shared cluster unless you were asked to.
- To check a commit on a box, pin the whole commit with `deploy/pin.sh <commit>`, never `BPVP_TAG` alone from another checkout: the images, the charts Argo CD renders and the check scripts then all come from that commit. Pins take the full SHA (`git rev-parse <commit>`), since short ones are refused. `deploy/pin.sh ci` puts the box back.
- Staging is the `STAGING` server of the playtest service (BetterPvP/playtest). Each Itsaplan issue gets its own playtest server when it moves to the Playtest column. ClansTest-1 is retired.
- Playtesting is done by people. Agents don't join a server or run in-game tests.

## Secrets

Nothing secret goes in the repository: no tokens, passwords, database credentials or private keys. `deploy/up.sh` turns logins into Kubernetes secrets at install time, and `.claude/settings.local.json` stays local.
