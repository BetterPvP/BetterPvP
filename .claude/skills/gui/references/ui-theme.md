# UI theme

New menus use Armoury. Limestone, further down, describes the menus drawn before it, which keep their look until each is
redesigned.

# Armoury

Status: Approved
Reference: the `/build` screens as they are in the game. https://claude.ai/artifact/L8jQYGfsbtt9s58NAkspd9 shows the
design they started from, and the screens win where the two differ.

Black iron frames on a timber wall, lit by a forge. The theme is the look only. Every menu gets a layout of its own,
worked out from what players do there.

`tools/gui/armoury.py` in the Resourcepack holds the palette and draws every piece. For a screen's background call
`background()` with the light aimed at what players look at first, add scenery (`footer`, `cabinet`, `alcove`, `bar`,
`ribbon`), then the `header()` and `bottom_strip()` of `menu_frame.py`, and put the page in its frame with `top()`.
`build_menu_art.py` beside it does this for `/build`. Everything players click is a style on top.

## Palette

| Family | Dark to light | Use |
| --- | --- | --- |
| Iron | `0C0A0A` `171313` `231D1B` `352C28` `4A3E37` `6B5A4E` | Outlines, frame, header band, panels, buttons |
| Timber | `1B120D` `241811` `2E1F16` `3A281C`, lit edges `4E382A` `5E4530` `6A4E38` | The wall, shelves, popup header |
| Ember | `4A1A0C` `8A3510` `C8601C` `F0A040` `FFD98A`, deepest `35120A` | What is chosen, the main action, names |

Ember is the only accent. Skill and item icons keep their own colours. A class may tint the light behind its fighter, and
nothing else on the screen takes that tint.

## Pieces

| Piece | Style | States |
| --- | --- | --- |
| Button | `armoury_button`, label `armoury_text` | pressed, hover `armoury_light` |
| Button that can't be used now | `armoury_disabled`, label `armoury_empty` | none, its tooltip says why |
| Main action, one per screen | `armoury_primary`, label `armoury_primary` | pressed, hover `armoury_ember` |
| Card with a riveted top bar | `armoury_card` | `armoury_card_chosen`, hover `armoury_light` |
| Progress step | `armoury_step` | `armoury_step_chosen`, hover `armoury_light` |
| Hanging plate, 132x184 or 98x184 | `skill_banner`, `skill_banner_narrow` | `_chosen` of each, hover of the same name |
| Popup, 27 px header with the title at y 8 | `armoury_popup`, in `backdrop` when fields and buttons sit inside it | |
| Shelf of a cabinet, 132x56 | `armoury_clear` | hover `cabinet_shelf`, a line around the opening and a slightly lighter edge |
| Button to the previous page | `armoury_button`, its text starts with `←` (`→` in Arabic) | same as button |
| Click area over drawn art | `armoury_clear` | hover `armoury_light` |
| Numbered switch, up to four | sprites `armoury/coin_<n>_on`, `_set`, `_empty` | `armoury/coin_ring` around the one being looked at |
| Passive trait or status | `badge()` around a 16 px icon | 22 px, or 16 px where space is short |

## Text styles

Every menu draws its text in the vanilla Minecraft font, numbers included. The title is the same font at twice the
size.

| Style | Use |
| --- | --- |
| `armoury_title` | The screen's title, large |
| `armoury_text` | Descriptions and button labels |
| `armoury_name` | The name of a skill or item |
| `armoury_ribbon` | A name on the ember ribbon |
| `armoury_muted` | Labels, slot types, counters |
| `armoury_quiet` | Tags under a name |
| `armoury_empty` | Empty slots |
| `armoury_error` | Refusals |
| `armoury_title_error` | A large number past its limit |
| `armoury_own` | Text that keeps its own colour, such as a name in its rarity's |

## Rules

- Every menu stands in the same frame, `menu_frame.py`: a straight top line, corners that step in 9 px, a torch on each
  side, and feet and a gem under the bottom piece. A small popup has the stepped corners only.
- A page is 416 px wide in a 460 px canvas, with 22 px on each side for the torches and 19 px below for the feet and the
  gem. A wider canvas runs off the right of a 1080p screen at GUI scale 4. The part below the page is a sprite of its
  own, `hall/frame_bottom`, which fits any page 416 px wide. Nothing but the header reaches into a corner's 14 px.
- The iron frame is 5 px. The header band is 23 px inside, from y 5 to 27, with the title large at y 9, Back on the left
  and one secondary button or a counter on the right. Buttons there are 15 px tall at y 9, and a counter's text is at
  y 13. Content starts at y 35 or lower.
- Every menu leaves 15 px empty between the frame and the header's outer buttons and counter, on both sides. On the 460 px
  canvas the left button starts at x 42 and the right one ends at x 418.
- A title with its shadow has the same space above and below it in its header. The shadow adds 1 px at the bottom.
- Light comes from the top left, in flat steps. No smooth gradients, blur or noise.
- One art pixel is one GUI pixel. Icons scale by whole steps.
- Pieces stand on or hang from something, such as a shelf, a plate or a bar. Nothing floats on the wall.
- No flavour text. An input shows only its limits. Tags are one or two plain words, shared between things that are alike.
- Descriptions are one short sentence, on the screen where the player chooses. The full text is on hover.
- Hover is a thin line, 1 px and one flat colour, that traces everything the click covers. No glow, no second ring and
  no tinted fill. The board that carries the name may turn a shade lighter. The line is pale on iron pieces and ember on
  the main action, a class arch and a shelf.
- Hover art hides while a menu scrolls. A 256 px canvas scrolls in windows under about 335 GUI px tall, 1080p at GUI
  scale 4 included, so a menu has to read and work without it.
- An icon and the single name beside it share one vertical middle. In a shelf, row, button or header that is the exact
  middle of the opening, arrows included, so a 32 px icon in a 38 px opening has 3 px above and below. Rows of one set
  are all the same height.
- A button to the previous page starts with an arrow, in the header and in a popup.
- A small dialog is one framed popup that holds its title, text, fields and buttons. Nothing is drawn behind it, neither
  the wall nor a dimmed copy of the menu it came from. A background is drawn whole or left out, never cropped.
- An element has hover art or a tooltip, not both. Where a piece needs both, its icon has the tooltip and the rest of
  the piece the hover art. Overlapping elements start on different 9 px rows (`y // 9`), the one on top on the later
  row. `build_gui.py` reports breaks.
- Not used: square tabs, icons floating on the wall, long descriptions on an overview, many icons shown at once, coloured
  backgrounds behind tags, glowing outlines.

# Limestone

Status: Approved
Design System: https://claude.ai/artifact/UQNMB1NX9DdJz5DRxdqjdb
Directions canvas: https://claude.ai/artifact/3qMGQDvkzRP1s6VARyzoR2 (the Limestone kit and layouts are the last row)
Last verified: 2026-10-06

Limestone. Pale stone panels with a dark 1 GUI px outline and bevels, a header band one step darker than the panel,
white buttons and one green accent for the primary action. Stylised Minecraft that is light and calm, and fills the
screen. It replaces Gilded Vigil and the wood and parchment menu art over time.

## Rules

- Design in GUI px. Screens target GUI scale 3 on a 1080p screen (640 x 360 GUI px). At GUI scale 4 (480 x 270, what
  Auto picks) tall screens scroll.
  Design System previews draw at GUI scale 3.
- Full-screen dialogs use a canvas of up to 460 x 290 GUI px, centred, with the native Close button in the footer.
  Screens fill most of the height. The
  art is `box` elements in the canvas, starting with a `panel_header` box and the title in its header band. In-game
  sizes are the mockup sizes plus 2, since the outline sits inside a box in game and outside it in the mockups.
- Tabs and buttons size to their label (`"width": "auto"`), per language.
- Every panel, button, tab, well, bar and tooltip has a 1 GUI px outline. Raised things get a bevel, wells get the
  reverse bevel, pressed flips it.
- The header band is one step darker than the panel, with dark text. Never a dark title bar.
- Green marks the one primary action and the selected tab. The lighter green outlines the selection and fills progress.
  One primary action per screen.
- Gold is only the coin. Violet is only magic content (spells, enchantments, attunement, runes). Neither is chrome.
- Sizes are free per screen. Every style is a nine-slice, so buttons, tabs, arrows and panels take any size.
- There is no default layout. Each screen picks from the components (list and card, card grid, showcase, table, action
  bar) or adds its own built from these rules.
- Every text colour passes 4.5:1 on its surface.
- Align everything to a pivot (top left, top right, left centre, centre) and to its neighbours. Text and icons centre
  vertically on the controls and rows beside them, a row's contents centre in the row, and a set of tiles spreads
  evenly across its card. An icon that belongs to a title sits level with it, pinned to the opposite corner.
- Selections must be obvious. Rows and cards with text select with `selected` (tint inside a light green outline). A
  small tile among many selects with the `primary` face (`"selected_style": "primary"`).
- Bars, continuous or split into steps, have the outline and a bevel: `accent` fill with `accent-hi` top and left and
  `accent-lo` bottom and right, and a `well-shade` track with the reverse bevel. A partly filled bar has no outline
  between its fill and its track (styles `fill_open` beside `track_open`).
- Titles use the heading size (`heading` text style, `betterpvp:vanilla_large`) wherever they have room, and drop to the
  menu size when a translation would not fit.
- Use colour when the thing has one: a class name in its class colour, bold, with a shadow in a dark shade of that
  colour. Chrome stays in the theme's tokens.
- Long reading, such as skill descriptions, goes in tooltips, not on the page.
- The thing a card is about gets a larger icon, at a whole multiple of its pixel size (the generator scales sprites up
  by whole multiples).
- Text that can run long wraps (`"wrap": true`, `"max_lines"`) instead of being cut off or overflowing.
- No gradients, soft shadows or rounded corners.
- Menu art lives in the resource pack, never Nexo.

## Type

Every menu, in both themes, uses the vanilla Minecraft font for letters and numbers alike. Menu text uses
`Resources.Font.UI`, which is `betterpvp:vanilla`. Titles use `Resources.Font.UI_LARGE` (`betterpvp:vanilla_large`, the
same font at twice the size, text styles `heading` and `armoury_title`). Below that, hierarchy comes from colour and
placement.

- The two fonts draw the client's own glyph sheets (Latin, accented Latin, Cyrillic, numbers). They are copies because
  the pack needs versions shifted down 1 to 8 px, and `minecraft:default` can't be shifted.
- Anything else falls back to `minecraft:default` (Arabic, Japanese, Korean, Chinese) and snaps to 9 px rows.
- Capitals and digits are 7 px tall from the top of the line, 14 px in a title. Centre those pixels, not the line.

`UtilFont` measures `betterpvp:vanilla` as the default font and `betterpvp:vanilla_large` with
`font/vanilla_large_advances.bin`. Regenerate that table with `plugins/core/tools/pack_font_advances.py` when a
Minecraft update changes its font sheets.

## Coins, tags and portraits

- An amount is the number, then the coin texture `betterpvp:font/hud/coin.png` (14 x 13), centred
  on each other and never split. Never the word "coins".
- Rarity tags use the `ItemRarity` colours and names, all six. Small caps on a flat fill, 7 GUI px tall. Dark text on
  Common, Uncommon and Legendary, white on Rare, Epic and Mythical. They need new tag art in the pack. The existing
  `font/tags/*.png` glyphs stay for item lore.
- Portrait slots are sizes only (16, 14, 12 GUI px, or a picture frame). The fill is not fixed: placeholders now, shader
  heads or 3D rigs later.

## Palette

| Token | Hex | Use |
| --- | --- | --- |
| outline | `#1F2124` | Outline of everything |
| panel / panel-hi / panel-lo | `#D9D7D2` / `#F2F1EE` / `#ABA8A1` | Panel body and bevel |
| header / header-hi / header-lo | `#C6C3BC` / `#D6D3CD` / `#A6A39C` | Header band |
| well / well-shade / well-light | `#C4C1BA` / `#A6A39C` / `#E2E0DB` | Lists, tables, action bars, slots, progress track |
| raised / raised-hi / raised-lo | `#E8E6E1` / `#FFFFFF` / `#B9B6AF` | Rows, cards, tabs, frames |
| button / button-hover / button-pressed | `#F2F1EE` / `#FFFFFF` / `#D6D3CD` | Normal button |
| disabled | `#B9B6AF` | Disabled button face |
| placeholder | `#8E8B85` | Dashed empty slot |
| ink / ink-muted / ink-disabled / ink-on-accent | `#2A2C30` / `#4A4C51` / `#6E6B65` / `#FFFFFF` | Text |
| accent / accent-hi / accent-lo | `#3C8423` / `#5FA83A` / `#2A5E16` | Primary button, selected tab, selection outline, progress |
| accent-rim / accent-pressed / accent-tint | `#86CC5E` / `#2E6E1A` / `#D9EBC9` | Primary hover and pressed, selected ground |
| coin / coin-hi / coin-lo | `#F2B33D` / `#FFD36B` / `#C2611A` | Coin art only |
| danger / arcane | `#A61B1B` / `#5B2FC0` | Refusals, magic content |
| rarity common / uncommon / rare / epic / legendary / mythical | `#76D134` / `#4D9E15` / `#4A67FF` / `#8714B4` / `#EDA909` / `#E60B00` | Tags |

The full set with usage notes is in the Design System tokens.

## Sounds

Custom sounds in the pack, not made yet: open, close, click, confirm, error, page turn. Use vanilla stand-ins until then
and list them here.

## Components

Dialog styles are nine-slice PNGs in `Resourcepack/pack/assets/betterpvp/textures/gui/styles/` (hover styles in
`gui/hover/`), drawn from the tokens above. `build_gui.py` stretches each to the size a screen asks for, so one PNG
serves every size.

| Component | Texture | Font and codepoint | Code |
| --- | --- | --- | --- |
| Panel | style `panel`, `panel_header` (22 px header band) | generated per screen | `"box": "panel_header"` at y 5 |
| Header band | style `header` | generated per screen | `"box": "header"` |
| Well | style `well` | generated per screen | `"box": "well"` |
| Raised (row, card, frame) | style `raised` | generated per screen | `"box": "raised"` |
| Selected (row, card, slot) | style `selected` | generated per screen | `"box": "selected"` |
| Button, normal | style `normal`, `normal.pressed` | generated per screen | `"button": "normal"` |
| Button, primary | style `primary`, `primary.pressed` | generated per screen | `"button": "primary"`, `"label_style": "on_primary"` |
| Button, disabled | style `disabled` | generated per screen | `"button": "disabled"` |
| Hover | hover styles `light` (normal buttons, tabs) and `rim` (primary) | generated per spot | `"hover": "light"`, `"hover": "rim"` |
| Tab | styles `tab`, `tab_selected` with pressed art | generated per screen | `"selected_style": "tab_selected"`, `"selected_label_style": "on_primary"`, `"hover": "light"`, `"selected_hover": "rim"` |
| Progress bar | styles `track`, `fill`, `track_open`, `fill_open` | generated per screen | a full bar is one `fill` or `track`; a partial bar is `fill_open` then `track_open` side by side. Make them buttons with the label's tooltip |
| Header band, tall | style `panel_header_tall` (26 px band) | generated per screen | `"box": "panel_header_tall"` at y 8, header controls at y 9 to 33 |
| Text with icons after it | | | `"custom": "core:text_icons"`: a title followed by clickable icons, wherever it ends |
| Button, native | `minecraft:textures/gui/sprites/widget/button*.png` from `theme_art.py`, a darker stone so vanilla white labels read | | `"exit"`, `"buttons"`, white label |
| Amount (coin) | `betterpvp:font/hud/coin.png` | `betterpvp:hud/center` `U+E001` | |
| Text styles | | | `GuiRegistry`: `body`, `muted`, `value`, `title`, `error`, `on_primary` |
| Tag | not built (needs a small tag font) | | |
| Placeholder | sprite `button/unknown` (32 px dashed outline, grey question mark) | generated per screen | `"icon": "button/unknown"` where a picked item's icon would show |
| Selected tile | style `primary` | generated per screen | `"selected_style": "primary"` on a small tile button |
| Tooltip | not built | | |

`theme_art.py` holds no theme art. It writes the vanilla button and tooltip sprites and encodes hover glyphs.
Hand-placed `betterpvp:ui` glyphs `U+E000` to `U+E008` are retired.

## Screens

| Screen | Canvas | Status |
| --- | --- | --- |
| Skill menus (`/build`: class page, skill pages, build page, rename) | https://claude.ai/artifact/L8jQYGfsbtt9s58NAkspd9 | Built in Armoury (`champions:classes`, `build_pick`, `build`, `build_rename`) |
