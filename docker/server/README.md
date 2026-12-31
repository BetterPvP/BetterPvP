# Server image

`ghcr.io/betterpvp/server` is the one Paper image every server runs. `BPVP_ROLE` picks the role when the container starts.

The `Server image` workflow builds it on every push to `camps/main`, or on any branch when run by hand, and pushes three tags:

| Tag | Example |
|---|---|
| The full commit | `ghcr.io/betterpvp/server:10de0408d2c1...` |
| The short commit | `ghcr.io/betterpvp/server:10de0408d2c1` |
| The branch | `ghcr.io/betterpvp/server:camps-main` |

The image holds paid plugins and Minecraft's own server, which may not be shared, so its package stays private.

## What is in it

| Path | What it is |
|---|---|
| `/opt/java/openjdk/` | Java, with [one change](#java) that lets the startup cache hold a whole server |
| `/opt/bpvp/paper/` | The Paper that `docker/server/plugins.json` pins, already patched, with its libraries. `classpath` lists its files |
| `/opt/bpvp/libraries/` | The libraries plugins ask Paper to download, from the [practice start](#the-practice-start) |
| `/opt/bpvp/startup.aot` | What Java learned in the practice start |
| `/opt/bpvp/plugins/` | The BetterPvP jars, and every other plugin `plugins.json` pins, [prepared](#prepared-jars) |
| `/opt/bpvp/roles.json` | The jars each role leaves out |
| `/opt/bpvp/models.json`, `worlds.json`, `role-assets.sh` | The models and the worlds each role loads, and the script that picks them out of a release |
| `/opt/bpvp/used-models.sh` | The script that adds the models placed in a server's worlds and structures |
| `/opt/bpvp/assets-tool.sh` | The script that downloads the `assets` tool, once for each machine |
| `/opt/bpvp/pull-assets.sh` | The script that downloads those assets, or copies them from the folder the machine's servers share |
| `/opt/bpvp/default-worlds.json`, `default-world.sh`, `void-spawn.dat` | The world each role starts on, the script that sets it up, and the spawn of the empty world |
| `/opt/bpvp/assets`, `assets-release.json` | The `assets` tool and the build asset versions this image pins, when the build could read the build-assets bucket |

## Starting

The entrypoint prepares `/data` and starts Paper:

1. Installs the plugin jars, minus the ones `roles.json` drops for the role.
2. Copies every file mounted under `/config` over `/data`. `${CFG_NAME}` in a text file becomes the value of `CFG_NAME`. A `server.properties` that runtime commands such as `whitelist off` changed is replaced on every start.
3. Adds `white-list=false` to `server.properties` when it has no `white-list` line.
4. Writes the database, server name and realm into `plugins/Core/config.yml`.
5. Turns the nether and the end off, and lets mobs have more than 1024 health. `BPVP_CONFIG_SET` can change both.
6. Turns on Golem's mobs for the roles `all`, `dungeon`, `event` and `camp`. With `GOLEM_WEBSITE_KEY` set, Golem gets mobs and models from its website, and with `ASSETS_CACHE` set too, it keeps copies of them in that folder.
7. Pulls the build assets when `ASSETS_BUCKET` is set: every structure, and the models and worlds `models.json` and `worlds.json` list for the role. Then the models that are placed in those worlds and structures. Models go into `plugins/Golem/models`. With `ASSETS_CACHE` set, see [Shared downloads](#shared-downloads).
8. Moves `worlds/templates` to `templates/`, so the server can copy templates but never lists or loads them.
9. Makes the world `default-worlds.json` names for the role the one Paper starts on.
10. Copies the plugin libraries and starts Paper with `--world-container worlds` and the startup cache. Paper doesn't rewrite plugins that use an old API, since the image's are [prepared](#prepared-jars). The console takes commands, but has no colours or tab completion.

Under Agones (`AGONES_SDK_HTTP_PORT` is set) the entrypoint also reports health every 5 seconds while Paper runs.

| Variable | Default | What it is |
|---|---|---|
| `BPVP_ROLE` | `all` | `all`, `spawn`, `resource`, `camp`, `dungeon`, `event` or `build` |
| `BPVP_SERVER_NAME` | the pod or host name | `core.info.server` |
| `BPVP_REALM` | `network` | `core.info.realm`. Servers with the same realm share clans, stats and achievements for the season |
| `BPVP_DB_HOST` | | Postgres as `host` or `host:port`. Unset, the database settings are left as they are |
| `BPVP_DB_PORT` | | Added to `BPVP_DB_HOST` as `host:port` |
| `BPVP_DB_NAME` | `betterpvp` | |
| `BPVP_DB_USER` | `betterpvp` | |
| `BPVP_DB_PASSWORD` or `BPVP_DB_PASSWORD_FILE` | | |
| `BPVP_DB_POOL` | `10` | |
| `BPVP_DB_PARAMS` | | JDBC parameters added to the URL, e.g. `sslmode=require&prepareThreshold=0` |
| `GOLEM_WEBSITE_ADDRESS`, `GOLEM_WEBSITE_KEY` | | The address of Golem's website and a key for our network on it. Unset, Golem only has the mobs and models of the server itself |
| `BPVP_CONFIG_SET` | | More settings, one per line: `<file> <yq path> <value>` |
| `BPVP_CONFIG_DIR` | `/config` | Files copied over the server folder |
| `BPVP_SERVER_DIR` | `/data` | The server folder |
| `ASSETS_BUCKET`, `ASSETS_REGION` | | The build-assets bucket. Unset, no assets are pulled |
| `ASSETS_AWS_ACCESS_KEY_ID`, `ASSETS_AWS_SECRET_ACCESS_KEY`, `ASSETS_RESTIC_PASSWORD` | | Read-only credentials for it |
| `ASSETS_RELEASE` | the image's pinned release | A release manifest path, or `latest` for the newest assets |
| `ASSETS_CACHE` | | A folder the machine's servers share, so each asset version, the `assets` tool and the list of versions are downloaded once. Unset, or when the server can't write to it, every start downloads its assets |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+UseCompactObjectHeaders` | With another collector, or without compact headers, Java ignores the startup cache |
| `SERVER_ARGS` | | More Paper arguments |

```bash
BPVP_CONFIG_SET='plugins/Core/config.yml .core.network.bus nats
plugins/Clans/config.yml .clans.example 5'
```

Configs come from the environment and mounted files. The image holds no secrets.

## Building it locally

```bash
./gradlew shadowJar
PLUGIN_STORE_BUCKET=<bucket> docker/server/stage.sh build/image
docker build -t bpvp-server:unpracticed build/image
docker/server/practice.sh bpvp-server:unpracticed ghcr.io/betterpvp/server:local
docker/server/check.sh ghcr.io/betterpvp/server:local
```

`stage.sh` takes the paid and url-less jars from `PLUGIN_DIR`, a local folder it only reads, or else needs AWS credentials that can read the plugin store (`plugins/<sha256>/<file>` in the playtest bucket, see BetterPvP/playtest `docs/plugins.md`). A jar with a url is downloaded from there, and the store is only read when that fails. Golem's url is in our private Maven repository, so it needs a login for that in `REPO_BRAUW_READ_USER` and `REPO_BRAUW_READ_PASSWORD`. Its `api` is the version of `golem-api` that has the API of that jar, which has to be the one in `settings.gradle.kts`. Every jar is checked against its sha256.

`check.sh` starts the image as `all` against the docker-compose Postgres in a database of its own and waits for `Done`. It then checks a `camp` server has no Dungeons jar.

## The practice start

`practice.sh` starts a new image once as `all`, with a Postgres of its own, and builds the image that servers run from it. It adds two things:

- The libraries plugins ask Paper for at a start, such as the ones `CoreLoader` names. A plugin that asks for another one still gets it from the internet, and so does LuckPerms on the build server, which downloads its libraries itself.
- Java's startup cache: the classes of Paper, its libraries and the plugins, already read, the lambdas of Paper and its libraries, and which methods are worth compiling. Java compares a plugin's class with the one in the cache and only uses it when they are the same, so new plugin jars from `deploy/dev.sh` work with it.

The script then starts the finished image with no internet and with a Java that stops when it can't use the cache. The image build fails when either start does, or when a plugin fails in it. An image that skipped the script still works and starts more slowly.

The cache only fits the exact Java and Paper files it was made with, so it is never carried over to another image. The collector and the compact headers in `practice.sh` have to match `JAVA_OPTS` in `deploy/network/templates/servers.yaml`. Java starts without the cache when they don't.

## Prepared jars

The image build runs `PrepareJars.java` over the jars, so no server repeats this work at every start:

- Java's startup cache can't hold a class from before Java 6, nor a class that implements or extends one. `javax.inject.Provider` is that old, and thousands of our classes implement it. The old classes in Paper's libraries become Java 8 classes.
- The cache can't hold a class from a signed jar either. The signatures of Paper and its libraries are removed.
- Paper can rewrite each class of a plugin with a `plugin.yml` as it loads, for plugins that use an old API. The build does that with Paper's own code, and servers run with `-Dpaper.disableOldApiSupport=true`. A plugin that is added to a running server's folder by hand isn't rewritten.

## Java

Java's startup cache can't hold an object over 256 KB. Java keeps all method types in one table, which grows to exactly that with the lambdas of a whole server, so no lambda could go in the cache. `java/` makes that table 16 small ones:

- `ShardedMap.java` is the table.
- `PatchMethodTypes.java` makes Java use it. It stops the build when the code it changes is no longer there.
- `build.sh` puts the change in Java's modules file, the only file of the runtime that differs from Eclipse Temurin's.

The Dockerfile pins the exact version of Java, and the jmods of that version with their checksum. Raise them together. If a new version of Java no longer needs the change, the `java` stage and that folder can go.

## Shared downloads

A server's folder is empty every time one starts, and its worlds can be hundreds of megabytes. `ASSETS_CACHE` names a folder that every server on the machine mounts. `pull-assets.sh` downloads an asset into it once, and each server copies it from there.

- The folder holds one version of each asset. A server that needs another version downloads it over the old one, so a publish is downloaded once per machine.
- An asset is locked while it is downloaded and copied, so servers that start together wait for one download, for up to 2 minutes.
- A download that is cut off is started again by the next server.
- A server that can't use the folder for an asset downloads that asset for itself.
- Servers never run on the shared files, because Paper changes a world while it runs.
- `.assets-<version>` in it is the `assets` tool, and `.restic` is restic's cache. restic keeps the record of every published version there, so a start only downloads the ones it hasn't seen.
- Deleting what is in the folder is safe. The next server downloads what it needs.
- `golem-website` in it is Golem's own. It holds the mobs and models that Golem's website gave last, and a server that starts while that website is down takes them from there.

The folder has to be writable by user 1000. The network's servers get theirs from `deploy/network/files/fleet-sync.sh`, and `deploy/network/templates/assets-cache.yaml` makes it writable on every node.

## Changing what a role runs

`roles.json` lists, per role, globs of jars to leave out. Case is ignored.

A jar that hard-depends on a dropped one goes too, or Paper refuses to load it.

The `build` role is the server builders work on. It runs `buildserver.jar` and the building plugins, and none of our other jars. Every other role leaves out `buildserver.jar` and LuckPerms. Only `build` and `all` run VoxelSniper, and only `all` runs Apollo, ProtocolLib and Simple Voice Chat, since nothing of ours uses them. A new plugin in the image has to be added to the `build` list unless builders need it, and `RoleJarsTest` fails until that is decided. LuckPerms takes its database from `LUCKPERMS_STORAGE_METHOD`, `LUCKPERMS_DATA_ADDRESS`, `LUCKPERMS_DATA_DATABASE`, `LUCKPERMS_DATA_USERNAME` and `LUCKPERMS_DATA_PASSWORD`.

A `camp` server sets its own player limit when it starts: `core.agones.campSlots` (6) times `clans.members.max` (8) plus `clans.camp.visitors` (4), which is 72. Every other role keeps the limit in `server.properties`, which `maxPlayers` in `deploy/network/templates/servers.yaml` sets to 100.

## Changing a mob

Mobs are code, in the plugin that spawns them. A mob with a model also needs that model on the roles that spawn it, see the next section.

## Changing which models a role loads

Every model a server loads takes memory, and all of them together do not fit in a network server. `models.json` lists the model assets each role loads, and `shared` the ones every role loads. Role `all` loads the models of every role, and `build` the newest version of every model there is, since builders can place any of them. It has none of the game plugins, and 300 models take Golem about 65 MB. A model that builders placed in a world or a structure needs no entry. What the build server publishes comes with a list of the model assets it needs, and `used-models.sh` adds those a role doesn't have. Every role has all structures, so it also loads the models of all of them.

Assets no list names are still versioned in build-assets, and playtest servers get them.

To add a model:

1. Put its `.bbmodel` files in a folder with the models it is used with, and publish it with the `assets` tool from [BetterPvP/build-assets](https://github.com/BetterPvP/build-assets):

   ```bash
   ./assets publish scenes/market model ./market -m "Add the fishmonger" --author <name>
   ```

2. Add the asset's name to the roles whose code or worlds use it, unless it is listed already. Code that every role runs, such as an item's effect, belongs in `shared`.
3. Deploy an image with the new list. An image that pins assets pins the newest models when it is built, and one that does not pulls the newest at every start.
4. Add the model to the resource pack, since players see it from there.

An image build that pins assets fails when `models.json` names a model that is not published, and prints the published models no role loads. A server names the unpublished ones in its log when it starts. A server logs `Unknown model: <id>` when it needs a model its role does not load.

## Changing which worlds a role has

`worlds.json` lists the world assets each role downloads. A template counts as a world, and a role that builds a place from one needs it. Role `all` downloads every world. A role with an empty list downloads none, and a role that is not in the file does not start.

To add a world, publish it with the `assets` tool, add its name to the roles that open it, and deploy an image with the new list. A site in `sites.yml` runs on the role in its `role` line, so its template belongs to that role. A dungeon is published as `dungeons/<name>` with its `config.yml` inside, since a dungeon server finds its dungeons by that file.

An image build that pins assets fails when `worlds.json` names a world that is not published, and prints the published worlds no role loads. A server names the unpublished ones in its log when it starts.

## Changing the world a role starts on

`default-worlds.json` names the world Paper starts on for each role, which is where players are while nothing else has placed them. It is always loaded and can't be unloaded, so a role that runs one map starts on that map: a spawn server on `spawn`, an event server on `bossworld`. The other roles open their worlds as they are needed and start on `void`, an empty world. Roles `all` and `build` start on `world`. A role that is not in the file does not start.

`default-world.sh` writes the name to `level-name` in `server.properties`. A map in the older folder layout is converted by Paper on its first start, and the script first copies the files Paper would leave behind, such as `dataPoints.json`, to where the converted map is. It also removes the map's `datapacks` folder, since the game only loads datapacks from the world it starts on and an outdated one stops the server. Paper generates terrain for a map that is not there, so a role that starts on a published map needs it in `worlds.json` too.

A new `void` gets `void-spawn.dat`, the `level_overrides.dat` that Paper writes for such a world. With it Paper doesn't look for a spawn, which takes about half a second. If a Minecraft update can no longer read the file, the server logs `Failed to parse saved data` and picks the spawn itself. Then start a camp server without the file, and copy its `worlds/void/dimensions/minecraft/overworld/data/paper/level_overrides.dat` here.

A player who ends up in the void, because the world they were in closed, is sent to the spawn after 15 seconds.

## Setup

The workflow needs these in the repository settings. Save each key with the team's secrets.

| Name | Kind | What it is |
|---|---|---|
| `PRIVATE_DEPLOY_KEY` | secret | A read-only deploy key for BetterPvP/BetterPvP-Private |
| `PLUGIN_STORE_BUCKET` | variable | The playtest bucket holding the plugin store |
| `PLUGIN_STORE_AWS_ACCESS_KEY_ID`, `PLUGIN_STORE_AWS_SECRET_ACCESS_KEY` | secret | A key that can read `plugins/` in it |
| `ASSETS_BUCKET` | variable | Optional. The build-assets bucket, to pin assets in the image |
| `ASSETS_AWS_ACCESS_KEY_ID`, `ASSETS_AWS_SECRET_ACCESS_KEY`, `ASSETS_RESTIC_PASSWORD` | secret | Optional. Its read-only key and repository password |

```bash
R=BetterPvP/BetterPvP
gh secret set PRIVATE_DEPLOY_KEY -R $R < deploy_key
gh variable set PLUGIN_STORE_BUCKET -R $R --body <bucket>
gh secret set PLUGIN_STORE_AWS_ACCESS_KEY_ID -R $R
gh secret set PLUGIN_STORE_AWS_SECRET_ACCESS_KEY -R $R
```
