# Sailing

Places are core sites (`core/world/site/`). This package holds the map at the helm and the voyage between them.

- `WorldMap` opens the helm's map: `gui/map_painted.json` or `gui/map_chart.json`, whichever the player used last
  (the `NAVIGATION_MAP` client property, painted by default). The button beside OK switches and saves it.
- `MapPlace` is what a player can pick: Camps, Spawn, Veloran and three tiers of resource islands. A tier is one place
  on the map, and `ShipDestinations` picks one of its islands at random, among those with room. The `tiers` of a site
  in `sites.yml` say which tiers it belongs to. Tiers 2 and 3 are under clouds until the clan has a Watchtower, which
  `WorldMap` checks again when the player sets sail.
- `MapNameElement` writes a place's name in the map's own lettering, inside the edges its element gives. A language
  that needs a letter the lettering lacks gets the names in the menu font on a dark label.
- `ShipDestination` is the site a helm sails to, with its crossing time.
- `VoyageService` owns the voyage lifecycle and nothing else. A landing can finish on a network thread, so it goes back
  to the main thread before it gives effects and ends the crew.
- `Sailors` resolves a crew to online players and performs the teleports, including the guard that tells them apart
  from player-triggered teleports.
- `VoyageCues` shows titles, sounds, effects and messages during a voyage. It takes players and text, never a `Voyage`.
- `Ocean` is the staging world, cloned per voyage and deleted on arrival. It is not a site. It also returns players to
  the ship if they leave it. Spawn, resource and camp servers keep a spare one ready. Dungeon and event servers have no
  dock, so voyages don't run there and `docker/server/worlds.json` gives them no ocean template.
- `Landfall` is a voyage's destination and places the crew on arrival.

Veloran is the site `aldenmark`. Its picture is two files per map in the resource pack, `styles/map_<map>_veloran.png`
and its outline `hover/map_<map>_veloran.png`, so replacing them at the same size changes the land and nothing else.

A crossing takes the time in the destination's `voyage` block in `sites.yml`, or the time under `voyage.from` for the
site the crew's ship left. The clock starts once the whole crew is aboard in the staging world, and arrival is rolled
once a second from there.

`world/ship/` holds hulls, berths and helms. `ship/crew/CrewListener` turns walking on and off the hull into joining and
leaving a crew, and clicking a captain into asking to join. The crew rules themselves are core's
(`core/world/site/crew/`). Clanmates and allies skip the asking.
