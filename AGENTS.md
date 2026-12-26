# AGENTS.md

Guidance for AI agents (Claude Code, Codex, Junie and others) working in this repository. `CLAUDE.md` imports this file.

BetterPvP is a Minecraft network: Paper plugins for the game servers, a Velocity plugin for the proxies, and a few small Java services. They talk to each other over NATS and run on Kubernetes. [docs/NETWORK.md](docs/NETWORK.md) shows how it all fits together.

## Branches, commits and pull requests

- Work is tracked on [plan.brauw.dev](https://plan.brauw.dev/betterpvp). Pick up the ticket you were given, or create one for new work, and follow its acceptance criteria.
- `camps/main` is the source of truth. Branch off it and open the pull request back into it, unless the ticket says otherwise.
- GitHub's default branch is still `master`, so name `camps/main` yourself wherever a tool would assume the default. When the camps update merges into `master`, `master` becomes the main branch again. `git grep camps/main` finds what has to change then.
- Name branches with Itsaplan's template: `camps/CLANS-123-short-description`. Work without a ticket uses `camps/short-description`.
- Never put an agent or tool name such as `claude`, `codex` or `junie` in a branch name.
- Never attribute a commit or pull request to an AI. Leave out `Co-Authored-By` trailers that name an agent, and never add "Generated with Claude Code" or a similar line. Commits use the git identity configured on the machine.
- Start the pull request title with the ticket key when there is one (`CLANS-123 Short summary`), then describe the outcome in plain words, not a list of files.
- Fill in `.github/pull_request_template.md`. Map each acceptance criterion to the test that checks it, or say it needs a playtest.
- List the decisions and assumptions you made in the pull request, so a reviewer can question them.
- Before opening a pull request, have the branch reviewed against this file, in a fresh context. In Claude Code run `/code-review medium origin/camps/main...HEAD`. Without the target it compares with `master`, and `low` doesn't check these rules.
- Keep a pull request under 400 changed lines outside tests. Split bigger work into slices that each work end to end (see `.github/ISSUE_TEMPLATE/slice.md`).
- A big pull request of your own also gets a short private deck that explains its intent and decisions instead of its code, made with the `intent-review` skill. Big means over that limit, a whole initiative landing at once, or a change of any size that alters how money or player placement works, drops or rewrites stored data, or changes how the network is deployed. Never make one for a pull request someone else opened, unless you were asked to. Hand the deck over in the conversation, and never link it in the repository, a pull request or a ticket.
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
| | `buildserver` | The plugin the build server runs. It uses none of the others, Core included |
| `services/` | `placement-service` | Decides which server each player and camp goes to, and allocates servers through Agones |
| | `sessions-service` | Keeps the lease on which server owns each player |
| | `clans-service` | Applies clan changes in order. Runs as a single replica |
| | `ledger-service` | Balances and postings, each call all or nothing |
| | `files-service` | The files page: browse and download the files of the network's pods |
| `protocol/` | `network-protocol`, `clans-protocol`, `sessions`, `ledger` | Message types and topics shared between plugins and services |
| | `build-mod-protocol` | What the build mod says to the proxies and the build server |
| `libs/` | `structure-format` | Schematic capture and loading |
| | `datapoint-types` | What a type of datapoint is: its shapes, name and properties |
| | `datapoints` | The datapoints of a world: their shapes, and reading and writing the files that hold them |
| | `placed-models` | The models that stand in worlds like blocks, saved as markers |
| | `metrics` | Prometheus exporter and NATS metrics |
| | `service-lease` | The lease a service holds so only one instance does the work |
| | `hotswap-agent` | The Java agent that swaps changed classes into a test box server for `deploy/dev.sh` |
| `tests/` | `smoke-test` | Starts a real server with every public plugin and checks its startup against `startup-baseline.properties` |
| | `client-view` | A real client that plays a scene on the smoke server and takes screenshots. A Gradle build of its own |
| `mods/` | `build-mod` | The Fabric mod builders use. A Gradle build of its own |
| `deploy/` | | Helm charts, Argo CD apps and scripts for the cluster. Read `deploy/README.md` and `deploy/NODES.md` before changing anything there |
| `docker/` | | The server and proxy images |
| `private/` | | Paid and private modules (dungeons, events, store). Only present when that repository is checked out there |

`plugins/clans/shelved/` holds features that are parked. Don't build on it.

[docs/systems/](docs/systems/README.md) has a write-up for each larger subsystem, such as sites, settlers, construction and the network layer. Read the one for a subsystem before changing it, and update it in the same pull request.

## Build and test

[docs/TESTING.md](docs/TESTING.md) has the detail: which tests a change needs, coverage floors and what CI runs. In Claude Code, the `verify` skill walks through it.

- Java 25 toolchain, Gradle wrapper. The Paper API version and every library are in `settings.gradle.kts`.
- Build everything: `./gradlew build`. Plugin jars: `./gradlew shadowJar`.
- Unit tests: `./gradlew test`, or one module with `./gradlew :clans:test`. Cross-service tests need Docker: `./gradlew :core:networkTest :clans:networkTest`.
- Run the tests for the modules you touched before opening a pull request. Add a unit test for each `[auto]` acceptance criterion, and give a new feature a test that boots its plugin with `PluginHarness` and plays its flow.
- Coverage floors only rise. Lowering one, or the minimum for new code, needs a reason in the pull request description.
- Never add to `di-allowlist` or `plugin-lookup-allowlist`. `./gradlew diAllowlist` checks both.
- In a new git worktree, run `bash scripts/setup-worktree.sh` once. On Windows, git needs `core.longpaths` set.

## Code conventions

- **Dependency injection is Dagger**, in core and every plugin. Classes are jakarta `@Singleton` and take dependencies through an `@Inject` constructor that is written out and package-private, not Lombok-generated. No static singletons, service lookups or classpath scanning. A plugin uses another plugin through its `<Plugin>Services` interface.
- **A feature** is one class that extends `BaseFeature`, bound in its plugin's module. Its constructor hands over everything the feature registers. `@RunsOn` and `@PluginAdapter` decide which servers build it.
- Read [docs/systems/core-dependency-injection.md](docs/systems/core-dependency-injection.md) before adding a plugin, feature, sub-command, config class or assisted injection. Every core service a plugin injects has to be listed in `CoreServices`, or Dagger silently builds a second copy.
- **Config** for new code is a typed class per feature behind a `TypedConfig<X>`. Call `get()` each time a value is needed, so a reload takes effect. `FishingConfig` in Progression is the example.
- **Logging** uses Lombok's `@CustomLog`. Lombok is used throughout (`@Getter`, `@Builder`, and so on).
- **Database** access is Postgres through jOOQ. Schema changes are Flyway migrations under `<module>/src/main/resources/<module>-migrations/postgres/<area>/`, named `V<yyyyMMdd>_<n>__<Description>.sql`. Never edit a migration that has shipped. Add a new one.
- **Don't block the main thread** with database or network calls. Do them async and come back to the main thread to touch the world or a player.
- **Talking between servers** goes through `MessageBus` in `plugins/core/.../framework/net`: `publish` to tell every server something, `request` or `ask` when an answer has to come back. Handlers run off the main thread. Payloads are flat string maps. Put the topic and message keys in the matching protocol module. Tests use `LocalMessageBus` or `RecordingMessageBus`, not NATS.
- **Anything a player could trigger repeatedly**, such as tab completion or chat, must not make a network call each time. Answer from a cache kept warm in the background, and cap the results.
- Comments explain why, in plain sentences. Keep them short, and don't narrate what the code already says. No banners or dividers.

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

Slop, which is code that compiles but shouldn't exist. If you can't say in one sentence why a class exists, remove it:

- Code nothing calls, or that only tests call.
- Interfaces, factories, registries or config keys nobody asked for, and classes that only forward calls.
- Null checks, `Optional` wrapping and try/catch for cases that can't happen, or a `catch (Exception e)` that logs and carries on.
- Helpers that duplicate an existing util.
- Magic numbers that should be config, or config that should be a literal.
- Tests that assert nothing real, or only that a mock was called.

Writing:

- Comments and Javadocs describe the end state in the present tense, never what the code replaced or used to do. Not every type needs a Javadoc.
- Describe the mechanism, not the game fiction, log messages included.
- Docs describe the code as it is. They use no em-dashes or semicolons, and don't explain a design decision unless asked.

## Network and deployment

- Every server and service runs in the `bpvp` namespace, and Argo CD syncs it from `camps/main`.
- A merge only builds images. Nothing reaches the cluster until someone runs the "Roll out the network" action. The exception is a change to `deploy/` on its own, which applies as soon as it's merged.
- Server roles are `spawn`, `resource`, `camp`, `dungeon`, `event` and `build`, set in `deploy/network/values.yaml`. Every server shares the `network` realm and the NATS prefix `bpvp`.
- Don't run `kubectl`, `deploy/up.sh`, `deploy/down.sh` or the rollout action against a shared cluster unless you were asked to.
- To try local plugin changes on one role of the test box without a CI image, run `deploy/dev.sh push <role>`, then `deploy/dev.sh swap <role>` for small edits, when you were asked to test there. See `deploy/README.md`.
- To check a commit on a box, pin the full SHA with `deploy/pin.sh <commit>`, never `BPVP_TAG` alone. `deploy/README.md` explains why, and `deploy/pin.sh ci` puts the box back.
- To see what a menu, item or model looks like in a real client, start the `Smoke test` workflow on your branch with a scene and download its screenshots. It joins a server of its own, and it does not replace a playtest. See `tests/client-view/README.md`.
- Playtesting is done by people, on the test box, from the pull request's own branch before it merges. CI builds no images for a pull request, so run the `Server image` and `Service images` workflows on the branch, then pin that commit. Agents don't join a server or run in-game tests.
- Never move an Itsaplan issue to the Playtest column. It starts a paid server.

## Secrets

This repository is public. No code from `private/` goes in it, its pull requests or its comments. Nothing secret does either: no tokens, passwords, database credentials or private keys. `deploy/up.sh` turns logins into Kubernetes secrets at install time, and `.claude/settings.local.json` stays local.
