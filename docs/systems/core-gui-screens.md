# Core: GUI screens

Status: Approved · Last verified: 2026-10-06, 9d6e6bf6b

## Purpose

Full-screen dialog GUIs are written as JSON screen files, or built in Java, and run on the dialog canvas library
(`docs/systems/core-dialogs.md`). The plugin and the pack generator read the same files, so art, hover spots and animations
always match the code. PRD: Outline, "GUI: screen definition files".

## Files

Each plugin keeps its files in `src/main/resources/gui/`:

| Path | Holds | Schema |
| --- | --- | --- |
| `gui/<id>.json` | one screen, opened as `<namespace>:<id>` | `screen.schema.json` |
| `gui/components/*.json` | components shared by the namespace | `components.schema.json` |
| `gui/assets/*.json` | art for screens built in Java | `assets.schema.json` |

The schemas live in `plugins/core/src/main/resources/gui/schema/`. `.vscode/settings.json` maps the three folders to them, so
VS Code autocompletes and validates every file. Other editors pick them up from `"$schema"` at the top of a file.
`theme.schema.json` lists the styles, hover styles and sprites the pack can draw. The pack generator rewrites it with
`--schema-out`.

A plugin loads its files once at startup with `guiScreens.load("<namespace>", <PluginClass>.class)`. The namespace
is the module's folder name (`core`, `clans`, `champions`), since the pack generator finds the files by module folder.
Core loads `core`. On `ServerLoadEvent` every screen is checked and problems are logged with the screen and element named.

## A screen

```json
{
  "$schema": "schema/screen.schema.json",
  "canvas": { "width": 300, "height": 120 },
  "name": { "key": "shop.name" },
  "state": { "tab": "items", "items": [], "error": null },
  "actions": ["buy"],
  "backdrop": [ { "box": "panel", "width": 300, "height": 120 } ],
  "elements": [
    { "text": { "key": "shop.name" }, "y": 4, "width": 300, "align": "center", "style": "title" },
    { "column": { "x": 8, "y": 22, "cell": [64, 18], "gap": 5 }, "children": [
      { "button": "tab", "selected_style": "tab_selected", "selected": "{tab == 'items'}", "width": 64, "height": 18,
        "label": { "key": "shop.items" }, "on_click": { "set": { "tab": "items" } } } ] },
    { "switch": "{tab}", "cases": { "items": [
      { "repeat": "items", "max": 4, "layout": { "grid": { "x": 84, "y": 24, "cell": [100, 24], "gap": 4, "columns": 2 } },
        "children": [ { "button": "normal", "width": 100, "height": 24, "label": "{item.name}", "hover": "rim", "pressed": true,
                        "on_click": { "call": "buy", "args": { "id": "{item.id}" } } } ] } ] } },
    { "when": "{error}", "then": [ { "text": "{error}", "x": 84, "y": 100, "style": "error" } ] }
  ],
  "exit": { "label": { "key": "shop.close" }, "width": 80 }
}
```

Positions are GUI pixels from the canvas top-left, or from the cell a layout gives the element. A canvas of up to
460 x 290 fits a 640 x 360 screen (GUI scale 3 at 1080p, the design target) without scrolling, and 460 x 189 fits a
480 x 270 screen (GUI scale 4), with its art drawn as `box` elements, which
move with the canvas. Taller canvases scroll on small screens, where hover art stays hidden. A screen with a
`backdrop` stays within 174 px tall, since backdrop art only lines up while the body starts 63 px down.

A button's `"width": "auto"` is its label's width in the menu font plus `padding` on each side (6 by default) and the
outline. It needs a fixed label (a key without arguments, or literal text). With `"align": "center"` its `x` is the
middle of the button instead of its left edge. A row with `"cell": ["auto", h]` places
its children one after another, `gap` apart. The plugin and the pack generator resolve these per language, so each
player sees buttons sized to their own language, and the pack holds the art of every language.

## Elements

| Key | Draws | Notes |
| --- | --- | --- |
| `text` | text in a text style | `align` and `width` centre or right-align it. `"wrap": true` breaks it onto further lines within `width` (18 px apart for the large font, 9 otherwise), `max_lines` caps them. Lines end where the player's language allows it, so Japanese and Chinese wrap without spaces |
| `box` | style art at a size | in `backdrop` it draws in the title, behind the canvas |
| `button` | style art with a centred label | `selected`, `selected_style`, `label_style`, `selected_label_style`, `hover`, `selected_hover`, `pressed`, `tooltip`, `on_click` |
| `icon` | a sprite, of any width | `frames` and `fps` loop it on the client, up to 254 px wide. Takes `hover`, `tooltip` and `on_click`, and then each frame is a glyph of its own, because the client lets a strip take the mouse over its whole height |
| `row`, `column`, `grid` | children in cells | `cell`, `gap`, `columns` |
| `repeat` | children once per list entry | `max` copies at most, entry bound as `as` (default `item`) and `index` |
| `switch` | the case a binding names | `default` when none matches |
| `when` | `then` or `else` | |
| `use` | a component | `with` binds its params. `on_click_outside` makes it a card over the rest: nothing else on the canvas has a hover, tooltip or click, and a click anywhere but on the card runs that action |
| `custom` | a Java element type | `assets` declares the art it may draw |

Fields (`text_field`, `toggle`, `slider`, `choice`) sit below the canvas and write their value into the state key they
name. `label_style` gives a field's label a text style. `buttons` adds vanilla buttons in a grid, and `exit` is the footer button.
A single button sits in the footer, left of the exit. A screen without either gets the client's own OK button, which does
nothing here, so give every screen an `exit`.

## Bindings

`{...}` reads state: names, dotted paths, `list[0]`, literals, `+ - * /` (where `+` joins text), comparisons,
`&& || !`, and formatters such as `{coins | short}` or `{name | default:'Nobody'}`. A text that is exactly one binding
keeps the value's type. Translated text is `{"key": "...", "args": ["{coins}"]}`.

## Actions and results

`on_click` takes a string (calls that named action), an object, or an array (runs in order):

| Action | Does |
| --- | --- |
| `{"set": {"tab": "items"}}` | sets state, re-renders |
| `{"open": "detail", "state": {"id": "{item.id}"}}` | opens a screen on top |
| `{"back": true}` | returns to the screen below |
| `{"close": true}` | closes |
| `{"sound": "minecraft:ui.button.click"}` | plays a sound |
| `{"call": "buy", "args": {"id": "{item.id}"}}` | runs Java |

A Java handler returns an `ActionResult`: `update()` or `update(state -> ...)`, `open(screen, state)`, `back()`,
`close()`, `error(translationKey)` (sets `error` in state and plays the error sound) or `none()`.

A screen plays one sound for each click: `error`, `close` when it closes the screen, `open` when Java opens another with
`screens.open`, and `click` for everything else, opening a screen on top included.

## Java

Open a screen with its state and the actions it lists:

```java
screens.open(player, "shop:market", Map.of("items", items), Map.of(
        "buy", context -> {
            if (!economy.charge(context.getPlayer(), price(context.arg("id")))) {
                return ActionResult.error("shop.too_poor");
            }
            return ActionResult.update(state -> state.set("owned", owned(context.getPlayer())));
        }));
```

- Build a screen in code with `ScreenDefinition.builder()` and the `Node` builders, then `screens.register(screen)`.
- Extend a file screen with `screens.definition("shop:market").toBuilder()`, add or replace elements, and open the
  result with `screens.open(player, definition, state, bindings)`.
- `screens.state(player)` and `screens.refresh(player)` change a screen from outside an action.

`GuiRegistry` holds what every screen can use, namespaced by plugin. Bare names look in the screen's namespace, then
in `core`:

```java
registry.action("clans", "invite", handler);
registry.component("clans", "member_row", component);
registry.elementType("clans", "territory_map", new TerritoryMapElement());
registry.textStyle("clans", "ally", text -> text.color(NamedTextColor.AQUA));
registry.sound("clans", "open", "betterpvp:ui.open");
registry.formatter("percent", (value, args) -> ...);
```

Core registers `core:text_icons`: text followed by clickable icons placed wherever the text ends, such as a title and its
buttons (properties `text`, `style`, `text_y`, `gap`, `spacing`, `icons`; list its sprites in `assets`).

`core:portrait` draws the upper body of a player skin in 3D, through the pack's text shader. Its `texture` is a template
that names the skin's 64x64 texture, and its `size` is an even number from 8 to 64. It starts on a later 9 px row than the
art behind it. Its `tooltip` only covers the 8 px corner the client knows about, so an `armoury_clear` button below it
carries the same tooltip for the rest. Each render gives the head a random profile, because the client caches a head's
texture by profile and would draw a freed one after a resource pack reload.

An `ElementType` draws through its `RenderContext`: `art(asset, x, y)`, `glyph(asset)`, `text(...)`, `styled(...)`,
`click(action)` and `evaluate(binding)`. It can only draw art its node declared in `assets`.

## Pack generation

The pack must contain every piece of art before anyone opens a screen. The generator reads the screen folders:

```bash
python tools/gui/build_gui.py --screens core=../BetterPvP/core/src/main/resources --schema-out ../BetterPvP/core/src/main/resources/gui/schema/theme.schema.json --previews ../previews --vanilla ../client/assets
```

- It checks every file against the schemas, then writes glyphs to `textures/font/gui/<namespace>/`, the font
  `betterpvp:gui/<namespace>` and its `down_1..8` copies. All of it is gitignored.
- `pack_processor.py pack` runs it before packing, for every module of the BetterPvP checkout with a
  `src/main/resources/gui/` folder. It asks for the checkout once and keeps it in the pack repo's `.env`
  (`BETTERPVP_DIR`). `--betterpvp <folder>` or `--gui-screens <ns>=<folder>` override that. It does nothing when no
  input changed.
- Art sources live in the pack under `assets/betterpvp/textures/gui/`. Styles are `styles/<name>.png` (nine-slice,
  with `<name>.json` `{"border": 3}` and an optional `<name>.pressed.png`). The theme's styles are `panel`, `panel_header` (a panel with a 22 px header band), `header`,
  `well`, `raised`, `selected`, `normal`, `primary`, `disabled`, `tab`, `tab_selected`, `track` and `fill`, each
  stretched to the size a screen asks for. Hover styles are `hover/<name>.png`: the theme has `light` (a white ring,
  for normal buttons and tabs) and `rim` (a green ring, for primary buttons). Icons are
  `icons/<name>.png`, animated ones with their frames stacked top to bottom. Not `gui/sprites/`, which the game
  stitches into the GUI atlas.
- `--previews` writes a PNG of each screen at GUI scale 3 with English text, for review without logging in. It needs
  `--vanilla`, a folder the client jar's `assets` folder was extracted to, for the font.

The plugin and the generator assign glyph codes by the same rule (`ScreenAssets`, `build_gui.py`).
`plugins/core/src/test/resources/gui-golden/` holds a fixture and its expected glyphs, and both test suites check it.

## Gotchas

- A position is always a number, so every hover spot is known to the pack. A `repeat` declares `max` for the same
  reason.
- A screen built in Java with art must declare that art in `gui/assets/*.json`. Undeclared art fails validation and
  names the asset.
- After changing a screen's art, rerun the generator and redeploy the pack, or the client shows the wrong glyphs.
- Buttons are at most 254 px wide. Art is at most 256 px tall. Wider boxes split into glyphs automatically.
- An element can have hover art and a tooltip. The art travels in the tooltip, and the shader keeps it off the
  tooltip's text by the size that `DialogCompiler` writes into the art's colour. Clicks re-render the screen, which clears the focus outline. While a
  button shows its pressed art, its hover art is dropped so the press shows.
- An image inside a panel is an `icon` placed over a `box`. Tabs that show images put both in the tab's `switch` case.
- An `icon` can name its sprite with a binding, such as `"icon": "portraits/{role}"` or `"{skill.icon}"`. The pack and
  the plugin cannot list those sprites from the screen, so declare them in a `gui/assets/*.json` file at the same size
  and frames. `tools/gui/sprite_assets.py` writes one for every PNG in a folder, so rerun it when icons are added. A
  bound sprite that is not declared fails when the screen renders, not at validation, so check with
  `GuiScreens.hasSprite` before drawing a sprite that may be missing and fall back to one that exists.
- A sprite name is a path under `textures/gui/icons/`, or under `textures/` when the icons folder has no such file, so
  existing pack textures (skill icons, menu icons) work without copies. A PNG that is a whole multiple of the size a
  screen draws it at keeps its detail, up to 256 px a side.
- An animated `icon` whose frames stacked are taller than 256 px draws each frame as its own glyph, all at one spot,
  and the text shader shows only the frame the clock is on (`frames:` assets, frame data in the corner pixels).
- Arabic, Chinese, Japanese and Korean text snaps to 9 px rows.
- The client draws each 9 px row as one text run and batches its glyphs by texture, so pieces that overlap within one
  row draw in no fixed order. Lower rows draw over higher ones. Anything drawn over a box starts on a later row than
  the box, and backdrop boxes (one run) never overlap. `build_gui.py` fails the pack build on a layout that breaks this.
- Art glyphs draw without the text shadow, so styles look the same in game as in the Design System.
- The body is always as tall as the canvas, so hover art knows where the body sits. The pack's text shader works out the
  client's layout from the window size, the canvas width and the body height, all written in the hover glyph: centred, or
  against the left edge when the window is narrower than the canvas, and 63 px down or as low as fits above the footer.
  A body that scrolls hides its hover art, since the shader cannot know how far it scrolled. Hover spots on screens with
  inputs or a button grid below the canvas sit too low on small screens.
- The client starts each GUI draw at any vertex of one shared buffer, so a shader cannot tell a glyph's corners apart by
  `gl_VertexIndex`. `text.vsh` reads the corner from the texture coordinates.
