# System docs

One write-up per larger subsystem: how it works, and the traps. Read the one for a subsystem before changing it, and
update it in the same pull request when the code changes. `AGENTS.md` covers the repository as a whole, and
[`../NETWORK.md`](../NETWORK.md) how the network fits together.

| Doc | Covers |
|---|---|
| [core-dependency-injection.md](core-dependency-injection.md) | Dagger components, `CoreServices`, features, content sets and typed config |
| [core-network.md](core-network.md) | Roles, NATS, the Placement, Sessions, Clans and Ledger services, drains, the image and the cluster |
| [build-server.md](build-server.md) | The server builders work on: who gets in, and when it starts and stops |
| [core-sites.md](core-sites.md) | Sites, instances, residency, crews and owned sites |
| [core-construction.md](core-construction.md) | Structures, jobs, checks, blueprints and structure views |
| [core-settlers.md](core-settlers.md) | Settlers: rosters, rolling, crews, recruiting and bodies |
| [core-models.md](core-models.md) | Models on entities and in the world, and which plugin draws them |
| [core-cutscenes.md](core-cutscenes.md) | Camera and dialogue cutscenes |
| [core-dialogs.md](core-dialogs.md) | Full-screen custom dialogs: the dialog canvas library |
| [core-gui-screens.md](core-gui-screens.md) | GUI screen files: the schema, the runtime and pack generation |
| [core-hud.md](core-hud.md) | The HUD: the frame around the hotbar and the skill slots |
| [core-item-access.md](core-item-access.md) | Item capability gating by scope |
| [clans-camps.md](clans-camps.md) | Camps: records, structures and settlers |
| [clans-sailing.md](clans-sailing.md) | Voyages, ships and crews |
| [clans-props.md](clans-props.md) | Authoring data-driven props |
| [clans-resource-nodes.md](clans-resource-nodes.md) | Authoring resource nodes: ores, trees and fishing |

## Small traps with no doc of their own

- Custom events extend `CustomEvent`, with `@Data @EqualsAndHashCode(callSuper = true)`, or `@Getter` and an explicit
  constructor when `@Data` doesn't fit.
- jOOQ fields always name their type, `field(name("column"), Long.class)`, or jOOQ picks an ambiguous overload.
- A gamer's `BossBarOverlay` and `BossBarQueue` are cleared on quit, but the `Gamer` can outlive a quick rejoin. Re-add
  per-player overlays on `ClientJoinEvent`, not `AsyncClientLoadEvent`, and reuse one `DisplayObject` per feature
  (remove, then add) so a double join still leaves one.
- `WorldSounds.add` starts sounds for each player who enters a world. The client drops every sound on a world change, so
  it starts them again there. An ambience loop's file runs a second longer than the loop, fading in and out over
  that second.
- An inventory menu plays the lute by itself when it opens or closes, and a click when it follows another menu. A button
  that does something else plays `SoundEffect.MENU_CLICK`, and one that pays or is paid plays `SoundTakes.COINS`.
- A `ModeledNPC` speaks when it's clicked, and now and then in the background. `NpcVoice` lists which skins have which
  voice, so add a new skin there. One it doesn't list sounds like a townsman.
