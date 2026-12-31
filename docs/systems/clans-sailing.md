# Sailing

Places are core sites (`core/world/site/`). This package holds the navigators' map and the voyage between them.

- `WorldMap` is the map a navigator opens: `gui/map_painted.json` or `gui/map_chart.json`, whichever the player used last
  (the `NAVIGATION_MAP` client property, painted by default). The button beside OK switches and saves it.
  `/navigator` (`NavigatorCommand`) opens it for staff from anywhere, for the ship nearest
  to them. Its map has no clouds, and a place that no ship can take them to, for lack of a ship or under clouds, takes
  them straight there.
- `MapPlace` is what a player can pick: Camps, Spawn, Veloran and three tiers of resource islands. A tier is one place
  on the map, and `ShipDestinations` picks one of its islands at random, among those with room. The `tiers` of a site
  in `sites.yml` say which tiers it belongs to. Tiers 2 and 3 are under clouds until the clan has a Watchtower, which
  `courseTo` checks for the map, for its clicks and for the helm.
- A click on a place makes the player captain of a new crew on the navigator's ship, or changes the course of the crew
  they already gather there. Crews that are waiting stand on the
  map as their captain's head, and a click on one joins it. Several crews to one place share a numbered marker, which
  opens a box with a head for each. The ring of a crew that can be joined flashes softly. The box
  opens beside its marker, at a spot the screen file gives each place, because the client doesn't tell the server where
  the cursor is. While it's open only the box takes the mouse, and a click anywhere else closes it. The map is drawn again on each click, not while nobody touches it: the client
  doesn't tell the server that a dialog was closed, so drawing it unasked could open it again.
- `MapNameElement` writes a place's name in the map's own lettering, inside the edges its element gives. A language
  that needs a letter the lettering lacks gets the names in the menu font on a dark label.
- `ShipDestination` is the site a crew sails to, with its crossing time.
- `VoyageService` owns the voyage lifecycle and nothing else. A landing can finish on a network thread, so it goes back
  to the main thread before it gives effects and ends the crew.
- `Sailors` resolves a crew to online players and performs the teleports, including the guard that tells them apart
  from player-triggered teleports.
- `VoyageCues` shows titles, sounds, effects and messages during a voyage. It takes players and text, never a `Voyage`.
- `WorldSoundContent` holds the sounds of the clans worlds: the ship's in every ocean world, the water and gulls at each
  `dock` region, and Spawn's song.
- `WaterSplashes` makes the water splash at random near players, within 16 blocks of every `dock` region. A world without
  one splashes around its moored ships, which covers the ocean worlds, camps and islands. `SplashKind` lists the pack's
  splashes with their sounds, which are the game's own. Players who switched ambient sounds off only see them.
- `Ocean` is the staging world, cloned per voyage and deleted on arrival. It is not a site. It also returns players to
  the ship if they leave it. Spawn, resource and camp servers keep a spare one ready. Dungeon and event servers have no
  dock, so voyages don't run there and `docker/server/worlds.json` gives them no ocean template.
- `Landfall` is a voyage's destination and places the crew on arrival.

Veloran is the site `veloran`. Its picture is two files per map in the resource pack, `styles/map_<map>_veloran.png`
and its outline `hover/map_<map>_veloran.png`, so replacing them at the same size changes the land and nothing else.

A crossing takes the time in the destination's `voyage` block in `sites.yml`, or the time under `voyage.from` for the
site the crew's ship left. The clock starts once the whole crew is aboard in the staging world, and arrival is rolled
once a second from there. The clock on the action bar keeps counting until the player is out of the staging world, which
is later than the arrival when the destination's server is still starting.

The destination's server is asked for as the crew leaves (`Landfall.prepare`), so one that has to start does so during the
crossing. A crew that arrives before it is up waits in the staging world.

`world/ship/` holds hulls, berths and helms. A click on the helm by a waiting crew's captain starts the voyage to the
place the crew was mustered for, and the wheel glows for that captain alone (`ShipHelms`).
A berth holds the ship its `structure:` tag names, else the one assigned at runtime (`Ocean`), else the one
`ShipService.fill` gives the empty berths of its world, which is how every camp has a ship.

`ship/crew/` is who sails with whom. The roster rules are core's (`core/world/site/crew/`).

- `Boarding` puts players on deck and in a crew, and says which waiting crews a player sees: those of clanmates and
  allies in their world. `CrewListener` takes a player who walks off the hull or quits out of their crew.
- `CaptainHeads` draws captains from their own skins, as text with a player head in it, so the resource pack holds none.
- `navigation/Navigators` shows the crews a player can join as a row of heads above the navigator whose ship they are
  on, to players within 50 blocks. Each viewer has a text display of their own (`ViewerTagBehavior`).
  It marks a spot only. The pack's `core/text.vsh` lays the row out on the screen: above the navigator while they are in
  view, larger from far away, and otherwise at the edge of the screen on their side. The colour of each head carries its
  place in the row, the length of the row and the colour of its ring.
