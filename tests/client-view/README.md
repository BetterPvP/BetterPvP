# Client view

A real Minecraft client, with no screen of its own, joins the [smoke server](../smoke-test/README.md), plays a scene and takes screenshots. It loads the server's resource pack, so menus, items and models look as they do for a player. It shows what something looks like and checks nothing. The scene starts about 15 seconds after joining, once the game's own notices are gone.

It is a Gradle build of its own. Nothing else in the repository fetches Fabric or the client's files, which are about 770 MB.

## In CI

```bash
gh workflow run smoke-test.yml --ref <branch> -f scene=tests/client-view/scenes/hub.txt
gh run download <run id> -n client-view
```

The run builds the server image from the branch and uploads the screenshots as `client-view`. `scene` is the path of a scene in the branch, or the steps themselves with semicolons between them, so trying one out needs no commit:

```bash
gh workflow run smoke-test.yml --ref <branch> -f scene="command build; wait 2; shot build-menu"
```

Such a run takes about 8 minutes and skips the bots, so a green one says nothing about the smoke tests.

## On your machine

With Docker and a server image as in the smoke test's README:

```bash
./gradlew :smoke-test:clientView -Pscene=tests/client-view/scenes/hub.txt
```

The screenshots land in `tests/client-view/build/screens`. Linux with `CI=true` and `xvfb` installed opens no window.

## Scenes

One step per line. Lines that start with `#` are comments.

| Step | What it does |
|---|---|
| `wait <seconds>` | Lets the game run |
| `shot <name>` | Saves `<name>.png` |
| `command <text>` | Runs a command, without the slash |
| `click <slot>`, `rightclick <slot>`, `hover <slot>` | Uses a slot of the open menu, counted from 0 |
| `press <label>` | Clicks the button with that text, such as one in a dialog |
| `look <yaw> <pitch>` | Turns the player |
| `key <key>` | Presses a key by its Minecraft name, such as `e`, `escape` or `1` |
| `hold <key> <seconds>` | Holds one, such as `w` to walk |

The player is called `Viewer` and is an operator, so `command minecraft:teleport @s 0 80 0` and the like set a scene up. When a step fails, `failed.png` shows the screen at that moment.
