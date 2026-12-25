# HUD

What a player sees around the hotbar while they can fight. The art is in the resource pack, drawn by
`tools/gui/hud_art.py` there, and the plugin decides what it shows.

## The frame around the hotbar

`StatusBar` is every player's action bar. While combat features are active for them it reads their health, mana and
skill slots into a `StatusBarView`, and `StatusBarFrame` draws that as one line of glyphs. Otherwise it shows only the
message the action bar had queued.

- Every position in `StatusBarFrame` is in GUI pixels from the hotbar's left edge. The client centres an action bar on
  its width, so the line always ends 182 pixels after its start, the width of the hotbar. A piece whose width is wrong
  moves the whole frame sideways.
- All glyphs are in the font `betterpvp:hud_bar`, which also has the spaces that move the cursor. Glyphs of one line draw
  in the order they were written, so later ones cover earlier ones.
- The codes in `StatusBarFrame` and `SkillSlot` are the ones `hud_art.py` writes. Change them together.
- The client draws the action bar over the hotbar, the held item's name and the off hand slot. The frame leaves the
  hotbar open, its plate stays below the item's name, and its left side covers the shield of a blocking skill.
- `HealthTrail` keeps the health that was just lost on the bar for a moment. Bonus health and a mana boost lie over the
  end of their bar, because they are used up first.
- An effect that implements `HealthBarTint` recolours the health. The pack darkens the tint for the lower rows.

## Skill slots

Core knows nothing about skills. A plugin that has them gives `StatusBarController.setSkills` a function from a player to
their `SkillSlots`. Champions does so in `BuildsFeature` with `BuildSkillSlots`: sword and axe on the left, with bow
outside them for a class that uses one, and both passives and the global on the right. A side has no slots, two or three,
because those are the widths the pack draws.

A slot is shaded while its skill cools down. A skill with charges stays clear as long as one is left, whether the charges
are its own (`Skill.getChargeWait`) or come from an item (`SkillCharges.hasChargeLeft`).

A skill's icon is a translatable component, `hud.skill.<icon>`, which the pack's language file turns into a glyph. A new
icon in `src/textures/menu/gui/classes/skills/` only needs `hud_art.py` to run again. Until then its slot shows the sign
of an empty one.
