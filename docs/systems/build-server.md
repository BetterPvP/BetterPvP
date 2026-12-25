# The build server

Builders work on a server of its own, apart from the ones players are on. It runs `plugins/buildserver` and none of the
other BetterPvP plugins, so it holds no player data and has no game rules. `plugins/buildserver` depends on nothing but
Paper, and carries Dagger in its own jar, since Core is not there to load it.

## Who gets in

The proxies only let someone through who has `betterpvp.build.join`, or who an administrator sent. The server reads
the same permission through Bukkit, so whichever permission plugin runs there answers it. `Builders` is the one place
that asks.

- A builder arrives in creative.
- Anyone else was sent to look around, and arrives as a spectator. Operators count as visitors too.

Everyone arrives and respawns in `lobby`, an empty world with a small platform that `Lobby` makes at every start.

## Starting and stopping

`ServerLifecycle` tells the Agones sidecar that the server is ready once Paper has loaded, which lets Placement hand it
out. The server image sends the health pings.

`IdleStop` stops the server when no builder has been on for `idle-minutes`, 10 by default, in
`plugins/BuildServer/config.yml`. Visitors don't keep it on. The time also runs from the start, so a server that nobody
reaches stops again.

However the server stops, the plugin first kicks everyone with `ServerKicks.CLOSING`, which has the proxy move them on
instead of disconnecting them. Then it saves every world, and only then tells Agones that the server is done, since
Agones may end it right away.
