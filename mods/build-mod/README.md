# Build mod

The Fabric mod builders use on Minecraft 26.3. It adds buttons below Disconnect in the escape menu, with the list of builds and the uploads behind two of them. It needs Fabric API.

The mod holds no list of buttons and no rules. It says hello to every server it joins. When the player may build, our proxy answers with the Build server button, and the build server answers with its own buttons. Anywhere else nothing answers, so the mod shows nothing. A pressed button goes back as its action, and whoever receives it checks the permission again.

In a build, B swaps the hotbar for a bar with the five shapes of a datapoint. N flies through blocks, Z and X stand in the middle of a block, and C lists every datapoint. H and J show or hide the models and structures that stand at them. All keys can be changed under Controls.

The messages are in [`protocol/build-mod-protocol`](../../protocol/build-mod-protocol), whose sources the mod compiles itself. [The build server](../../docs/systems/build-server.md) has the other side.

It is a Gradle build of its own, so nothing else in the repository fetches Fabric or the client's files. From the root of the repository:

```bash
./gradlew -p mods/build-mod build              # the jar, in mods/build-mod/build/libs
./gradlew -p mods/build-mod runClientGameTest  # starts the game with the mod and uses its buttons
```

The `Build mod` workflow runs both for every pull request that changes the mod or its messages, and keeps the jar and the test's screenshots. After a merge it puts the jar on the [`build-mod` release](https://github.com/BetterPvP/BetterPvP/releases/tag/build-mod), which always has the newest one, with a signed file that names its number. The mod checks that file when one of our servers answers it, warns when it is old, and can update itself from the escape menu. Only the workflow gives a jar a number, so one that you build yourself never looks for updates. With `CI=true` and `xvfb` installed on Linux, the test opens no window.
