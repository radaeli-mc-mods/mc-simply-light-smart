# Changelog

All notable changes to Simply Light - Smart! are documented in this file.

## [0.7.3] - 2026-12-11

### Fixed

- The shader patcher creates the `SLSmart` variant again with Euphoria Patches
  1.11.6 (Complementary r5.10.1).
- A failed shader patch no longer leaves a half-built folder in the shader
  menu, and leftovers from earlier versions are removed on startup.

## [0.7.2] - 2026-12-03

### Changed

- Eliminated unnecessary chunk attachment allocation, NBT serialization, and
  deferred chunk-load queuing on chunks that do not contain Simply Light blocks, reducing impact on server's TPS.
- Switched deferred light queues to primitive FastUtil maps and added cleanup on
  chunk unload to reduce server-thread CPU and memory overhead, reducing impact on server's TPS.

## [0.7.1] - 2026-10-15

### Fixed

- Fixed clients being rejected when joining a dedicated server running the addon.

## [0.7.0] - 2026-10-12

### Added

- Holding the Smart Linker now draws lines between selected lights and their
  controlling switches when they are within 120 blocks. The lines follow the
  visible shape of partial blocks.

### Changed

- The Smart Switch and Smart Linker now have updated models and textures.

### Fixed

- Colored light remains visible as linked lights dim in supported Euphoria
  shader packs.

## [0.6.0] - 2026-09-04

### Added

- Added shader-patcher support for Complementary Reimagined and Unbound r5.9
  with Euphoria Patches 1.10.0.

### Changed

- Generated Euphoria shader variants now use the shorter `SLSmart` name.
- The shader patcher now creates variants only for Euphoria Patches folders,
  leaving base Complementary packs unchanged.

## [0.5.2] - 2026-08-17

### Fixed

- Smart Debugger now reports unavailable and mismatched Smart Switch links
  without changing saved links while inspecting them.
- Fully dimmed lights now appear turned off in supported shader packs,
  including Euphoria Patches.

## [0.5.1] - 2026-08-13

### Fixed

- Smart Switches no longer pass their received redstone signal to neighboring
  blocks, so multiple switches can be placed together without controlling one
  another.

## [0.5.0] - 2026-08-11

### Added

- Added initial shader support for compatible Complementary packs, including
  Euphoria Patches. The client creates a Simply Light - Smart! version that
  can be selected from the shader menu.

### Changed

- Light textures now dim with their redstone-controlled brightness while
  preserving colored lighting in supported shader packs.

## [0.4.0] - 2026-08-10

### Added

- Added the Smart Debugger, an item that shows a light's active control and
  brightness information in chat.

### Fixed

- Linked lights now return to their normal local redstone behavior when their
  Smart Switch is removed.

## [0.3.3] - 2026-08-07

### Fixed

- Fixed a server crash that could occur while loading Sable contraptions.

## [0.3.2] - 2026-08-07

### Fixed

- Smart Switch links now restore safely for original Simply Light lights in
  Sable contraptions that existed before the addon was installed.
- Smart Switch control now remains reliable between the main level and Sable
  sublevels.
- Smart Linker selections saved by earlier addon versions now migrate safely
  to the current link format.
- Original Simply Light lights now start from the appropriate smart dimming
  state when first managed by the addon.

## [0.3.1] - 2026-08-06

### Fixed

- Loading a Sable contraption with pre-existing Simply Light blocks now defers
  light and Smart Switch updates until chunk restoration has completed.

## [0.3.0] - 2026-08-06

### Added

- Original Simply Light Bulbs, Illuminant Blocks, Slabs, Panels, Fixtures,
  Rods, Edges, Top Edges, and Columns now support full redstone dimming and
  Smart Switch control without replacing the placed block.
- Smart Linker selections now target original Simply Light lights directly and
  retain their complete shapes, including Illuminant Columns.
- Smart Switch received a refreshed industrial texture.

### Changed

- The Smart Switch and Smart Linker now control the original Simply Light
  catalogue instead of separate addon copies of each light.
- Linker messages and the creative tab now describe lights rather than dimmer
  variants.

### Fixed

- Linked lights now restore safely as chunks load, without waiting on remote
  chunks or stalling world loading.

### Removed

- Removed the separate dimmer blocks, their item variants, conversion recipes,
  models, textures, translations, and creative-tab entries.

## [0.2.0] - 2026-08-05

### Added

- Redstone-dimmable Illuminant Blocks in every dye color, with normal and
  inverted variants that support Smart Switch linking.

### Changed

- Dimmer visuals now use seven brightness stages across every lighting family.
- Smart Linker selections now remain available after applying them to a Smart
  Switch, until cleared manually.

## [0.1.0] - Initial release

### Added

- Redstone-dimmable variants of Simply Light Bulbs, Illuminant Slabs,
  Illuminant Panels, and Fixtures in every dye color.
- Normal and inverted dimmer variants with 16 redstone-controlled brightness
  levels.
- Conversion recipes for all supported Simply Light lighting families:
  redstone creates normal dimmers, and redstone torches create inverted
  dimmers.
- A dedicated creative-mode tab for Simply Light - Smart! content.
- Smart Switch, a redstone relay that controls up to 64 linked dimmers within
  a 128-block physical range.
- Smart Linker for selecting dimmers, applying the selection to a Smart Switch,
  and clearing selections with Shift + left-click in the air.
- Green selection outlines, persistent links, safe unlinking, unloaded-chunk
  refreshes, and optional Sable sublevel-aware range handling.
- Smart Switch and Smart Linker crafting recipes, translations, models,
  textures, loot table, and mining tag.
### Compatibility

- Minecraft 1.21.1
- NeoForge 21.1.234
- Simply Light 1.5.3+1.21.1-b4
- Optional Sable 2.0.3 support
