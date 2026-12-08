# Lumen Client (Minecraft 1.21.11, Fabric)

A small, modular, client-side mod with a minimal animated GUI and twenty-five modules.

## Build

Requirements: JDK 21 and Gradle 9.2+ (or the Gradle wrapper from the
[Fabric example mod](https://github.com/FabricMC/fabric-example-mod)).

```
gradle build          # or ./gradlew build with the wrapper copied in
```

The jar is written to `build/libs/lumen-client-1.0.0.jar`. Drop it into `mods/` together with
Fabric API 0.141.1+1.21.11 (or newer for 1.21.11) on Fabric Loader 0.17.3 or newer.
For development use `gradle runClient`. A GitHub Actions workflow (`.github/workflows/build.yml`)
builds the jar in the cloud on every push.

Pinned versions live in `gradle.properties` (Minecraft 1.21.11, Yarn `1.21.11+build.4`).

## Use

- **Right Shift** opens and closes the GUI (rebindable under Controls > Lumen).
- Tabs along the bottom: **Modules, Client, HUD, Background, Theme, Config**. Friends now live in the Client tab.
- **Modules:** draggable panels (Combat, Movement, Player, Render, Base, Misc). Left-click a module to toggle it,
  right-click it to expand its settings and key bind, right-click a panel header to collapse the panel.
  Just start typing to search; Esc clears the search, then closes the GUI.
- **Bind:** expand a module, click "Bind", press a key. Backspace/Delete or right-click clears it, Esc cancels.
  Binds are also listed under Options > Controls > Lumen and saved by Minecraft. Zoom is bound to C (hold) by default.
- **Theme:** a 16-colour palette plus Rainbow and Custom RGB for the accent, a second colour with an optional Gradient
  that blends down every panel and the HUD, panel opacity, corner radius, panel width, row height, background dim,
  enabled-module style (fill / bar / text), text shadow, header line, animation speed and more.
- **HUD:** a live editor. Every element (watermark, module list, FPS, ping, speed, coordinates, totem count, clock)
  can be switched on or off and **dragged anywhere on screen**; right-click an element to reset it. Style options:
  background (dark / glass / none), follow the accent or use a separate colour, edge bar, rounding, scale.
- **Client:** click sounds, tooltips, show binds in rows, toggle messages.
- **Friends:** names that Auto Clicker never attacks. Add by typing a name or by aiming at a player.
- **Quick themes:** the Theme tab has one-click looks (Neon, Ocean, Sunset, Toxic, Candy, Mono).
- **Popups:** turning a module on or off shows a small slide-in popup (switch off with Client > Toggle messages).
- **Background:** animated backdrops for the GUI (Aurora, Stars, Grid, Night drive).
- **Block pickers** (Block ESP / Radar) have a search box and small icons.
- **Config:** save the current module states and settings as a named profile, load or delete profiles.
- Everything (module states and settings, panel positions, Theme/HUD/Client settings, friends) is saved to
  `config/lumen.json` when the GUI closes and at shutdown, written on a background thread.
  Profiles live in `config/lumen/profiles/`.

## Modules

| Panel | Module | What it does |
| --- | --- | --- |
| Combat | Crystal Aura | Reacts to end crystals appearing and hits each once after a configurable delay if in range. "Only my crystals" limits it to ones you placed. |
| Combat | Hover Totem | Hovering a Totem of Undying in any container swaps it to the offhand. |
| Combat | Auto Clicker | Left (attack) or right (use/place) clicks at a set rate while you hold the button. |
| Combat | Aim Assist | Gently turns your aim toward the best target inside a cone (range, FOV, max speed, strength, aim point, targets, line of sight, ignore friends, optional FOV circle). |
| Combat | Target Info | Hit a player and a small card shows their name, health and gear (armor and held items; servers do not send the rest). |
| Movement | Flight | Velocity-based flight with speed, vertical speed and smooth acceleration. |
| Movement | Auto Sprint | Holds sprint for you while walking forward. |
| Movement | Free Look | Hold Left Alt: the mouse turns the camera, not your character. The camera floats behind you and passes through walls. |
| Player | Auto Crafter | Syncs a crafter's slots to your saved 3x3 pattern when its GUI opens. |
| Player | Tree Farmer | Look at soil, enable: plants, bone-meals (or waits), chops, repeats. |
| Player | Auto Eat | Eats hotbar food when hunger drops to the level you choose, then switches back. |
| Player | Auto Tool | Switches to the fastest hotbar tool while you mine, then back. |
| Player | Auto Fish | Hold a rod: reels in on a bite and recasts. |
| Render | Freecam | Detached camera; your character stays still and visible. |
| Render | Fullbright | Full brightness everywhere (client-side Night Vision, no icon). |
| Render | Zoom | Hold to zoom (smooth, adjustable factor). |
| Render | Wings | Angel wings made of particles (colour, size, flap speed, density). Only you see them. |
| Render | Aura | Halo, ring, spiral or orbs of particles around you. Only you see it. |
| Render | Entity ESP | Boxes through walls around players, hostile mobs, animals, villagers, water mobs, items and end crystals. Pick which kinds, box style, names, health, distance, tracers. Friends show green. |
| Base | Block ESP | Boxes through walls around the blocks you pick (ores, chests, spawners, shulkers, ...). A scanner checks a few thousand positions per tick, so it never stalls the game. |
| Base | Block Radar | Scans around you for the blocks you pick and shows a round radar (turns with you) plus a "what is near" list on your HUD. Movable in the HUD tab. |
| Base | Stash Finder | Finds loaded chunks packed with chests, barrels and shulker boxes; lists the biggest and labels them in the world. |
| Misc | Anti AFK | After idling, makes a small jump/turn/swing so you are not kicked. |
| Misc | Staff Watch | Lists online staff (by rank words in the tab list) and warns when a spectator is near you. |
| Misc | Fake Stats | Shows a stats card (balance, shards, kills, deaths, playtime) with the numbers you choose, on your own screen only. |

ESP modules draw a 2D overlay from the camera, so they work in first person and in Freecam, not in third person.
Tree Farmer supports single-sapling species only (oak, spruce, birch, jungle, acacia, cherry).
Dark oak and pale oak need a 2x2 of saplings.

## Architecture

```
dev.lumen
  LumenClient            entrypoint: registers modules, events and the keybind once
  module/Module          base class: settings + optional hooks (onPreTick, onTick, ...)
  module/ModuleManager   keeps a cached array of ENABLED modules; dispatches events to them only
  module/impl/*          the twenty-five modules, fully independent of each other
  setting/*              Bool / Number / Mode / Grid settings (primitive fields, no per-tick allocation)
  config/ConfigStore     JSON persistence, async writes, tolerant of bad values
  gui/*                  tabbed floating-panel ClickGuiScreen, Theme, GuiSettings (all customisation), Hud; idle while closed
  mixin/                 Camera + Entity (Freecam), GameRenderer (Zoom), hovered-slot accessor (Hover Totem)
```

Performance and robustness choices:

- Disabled modules receive no events, so they cost nothing. Enabled ones use early-outs
  (for example Hover Totem returns immediately unless a container screen is open).
- Crystal Aura is entity-load driven; it does not scan the world.
- Every module call is wrapped: an exception disables only that module and reports it in chat.
- `onDisable` clears queues, targets and cached state.
- Adding a module: extend `Module`, add settings with `add(...)`, override the hooks you need,
  then add one `modules.register(...)` line in `LumenClient`.

## Notes

- Freecam: clicks still act from your real character's position and facing, so don't mine or attack while it is on. With Flight enabled, your character hovers in place during Freecam.

- Written against Yarn 1.21.11 names (checked against the Fabric docs). It was not compiled in the environment
  it was written in (no network), so a mapping name may need a small tweak on first build.
- Flight, Crystal Aura and the other modules are rejected by most public servers and their
  anti-cheat, and using them there can get you banned. Use them in singleplayer or on servers
  where they are allowed.
