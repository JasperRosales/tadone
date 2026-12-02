# Design

Tadone's look is called **golden hour**: warm late-afternoon light on paper and wood. It was built from one constraint, a
four-colour palette from colorhunt ([CE7F20 / EEDFC7 / 607938 / 533416](https://colorhunt.co/palette/ce7f20eedfc7607938533416)),
and one goal: use it to the fullest. Everything here lives in `src/main/kotlin/com/tadone/ui/`.

## Colour: four colours, four jobs

Every colour on screen is mixed from the palette (`Palette` in `Theme.kt`). Screens never use a raw hex value. They ask
the semantic `Tone` object for a role:

| Colour | Role | Used for |
|---|---|---|
| **Amber** `#CE7F20` | *now* | Primary buttons, things due soon, today's progress, the focus timer, the current-time line |
| **Olive** `#607938` | *done* | Completed tasks, progress bars, the deep "grove" Today panel |
| **Bark** `#533416` | *structure* | The navigation rail, ink (text), dark chips, toasts |
| **Cream** `#EEDFC7` | *paper* | Every surface everything sits on |

A fifth colour, **Rust** `#B3401E`, is derived from amber for overdue items and errors, so warnings stay inside the
palette. The six schedule colours (Amber, Olive, Clay, Bark, Honey, Moss) are mixes of the same four.

Surfaces are layered from back to front: `canvas` → `sheet` → `raised`, with `sunk` for wells such as inputs and
tracks. Each is cream mixed with white by Day and bark mixed with black by Night.

## Themes

- **Day:** cream paper with bark ink.
- **Night:** warm dark brown, not black. The same roles, lifted for contrast.
- **Auto:** switches at 6 PM and 6 AM. The reminder loop re-checks every minute.

`Tone.dark` is snapshot state, so flipping it recomposes the whole UI at once. Ctrl+Shift+L toggles it.

## Type

**Bricolage Grotesque** (SIL Open Font License, bundled in `src/main/resources/fonts/` with its licence). The display cut
(96 pt optical size) is used for headings and the wordmark, with tight negative tracking. The text cut (14 pt) is used
for everything else.

## Depth and surfaces

The original brief asked for "3D minimalist", which is done with light rather than with heavy 3D:

- **`clay`**: raised cards with a top-lit gradient, a soft rim and a warm two-layer shadow, used for primary actions and
  hero moments.
- **`sheet`** and **`well`**: quiet flat surfaces with a hairline edge, used for content and inputs.
- **`softShadow`**: a hand-drawn blurred shadow (a wide ambient layer plus a tight contact layer). It replaced Compose's
  `Modifier.shadow`, whose Skia spot-shadow cut-out showed as a light rectangle beside large cards. Use `softShadow` for
  big cards.
- **`Tilt3D`**: cards tilt a few degrees toward the cursor and lift on hover.
- **`Backdrop`**: a static golden-hour glow behind everything, amber top-right and olive bottom-left. It has no motion,
  so it costs nothing.

## Motion

Motion marks moments rather than decorating idle screens:

- **Finishing a task:** the 3D sphere checkbox (`MagicCheck`) pops, draws its tick and throws palette-coloured confetti.
- **Navigation:** the amber thumb on the bark rail springs to the open screen. Screens fade and slide in.
- **The window opening:** the app scales from 97% with a spring.
- **The assistant:** the bubble grows out of its corner, pulses gently while Gemini is replying, and shows a red dot if a
  reply arrives while it's closed.

## Logo

A lowercase **t** whose stem sweeps up into a **check**: "t" for Tadone, ✓ for done. It's drawn in cream on an amber
rounded tile, flat, with no gloss.

- The geometry is defined once in `Logo.kt` (`LogoGeometry`) and drawn by `drawMark` / `drawLogoTile`.
- `./gradlew icons` renders `src/main/resources/tadone.png`, `packaging/tadone.ico` (nine sizes, 16–256 px),
  `packaging/tadone-512.png` and `packaging/tadone-logo.svg` from that geometry. Change the shape there and regenerate;
  don't edit the image files by hand.
- It was tuned down to 16 px. A sharp V at the bottom read as "tv", and a short top made the t look like a plus sign.
  The current shape avoids both.

## Splash

A 520×360 bark card with a low amber glow. The tile settles in, then the mark writes itself (stem, then check, then
crossbar), then the **tadone** wordmark and "Your magic task helper" fade in. A thin amber line along the bottom tracks
loading, with a status message on the left. The installed app also shows its version there (read from
`jpackage.app-version`).

## Writing

- **No emojis**, in the UI or in AI output.
- Labels are short and plain ("Done today", "Coming up", "Not opened yet").
- Errors say what happened and what to do next, for example "Add a Gemini key in Settings to get suggested steps."
