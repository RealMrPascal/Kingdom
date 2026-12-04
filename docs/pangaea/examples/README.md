# Pangaea examples

`pangaea_showcase/` is a datapack (Minecraft 1.21.1, `pack_format` 48) that uses every Pangaea option at least once.
It is meant to be read, not played: the biomes are valid, but deliberately overloaded.

| File | Shows |
|---|---|
| `pangaea/biome/everything.json` | every biome key, each as a list mixing preset ids and inline values |
| `pangaea/biome/minimal.json` | the smallest useful biome: a template plus the climate axes the template leaves open |
| `pangaea/biome/placed.json` | drops the template's `parameters` box with `null`, then `placement` in words: a preset, a range, an or-list, `exclude`, `rarity`, and a second rule mixing words with raw `weirdness`, `priority` and `offset` |
| `pangaea/biome/plains_variant.json` | a rare variant of vanilla plains with `inside` |
| `pangaea/biome/vanilla_style.json` | a plain vanilla biome JSON with `parameters`, no Pangaea extras |
| `pangaea/template/base.json` | a full template built only from presets, fixing `temperature` for every biome using it |
| `pangaea/template/forest_base.json` | a template building on another template |
| `pangaea/modifier/worldgen/minimal_lake.json` | a standalone terrain file using a preset, both modifier types and all common fields |
| `pangaea/modifier/feature/plains_and_forests.json` | a feature preset added to plains (skipped, plains already has those features) and a feature removed from a biome tag |
| `pangaea/modifier/carver/no_canyons.json` | a carver removed from every overworld biome |
| `pangaea/modifier/creature/foxes_in_birch.json` | a mob spawn added to a list of biomes and one removed from a single biome |
| `pangaea/modifier/spawn_cost/calm_desert.json` | spawn costs from a preset |
| `pangaea/modifier/effect/quiet_ocean.json`, `color/*`, `ambience/*` | music removed with `null`, recolored grass, a particle added |
| `pangaea/modifier/climate/snowy_taiga.json` | climate fields changed |
| `pangaea/modifier/structure/village_everywhere.json` | a structure's `biomes` replaced |
| `pangaea/modifier/noise_settings/low_sea.json` | the overworld sea level changed |
| `pangaea/modifier/placed_feature/rare_diamonds.json` | the placement of two vanilla placed features replaced |
| `pangaea/preset/feature/ores.json` | features keyed by step name |
| `pangaea/preset/feature/vanilla_style.json` | features as a vanilla list of lists |
| `pangaea/preset/feature/forest_floor.json` | a preset made from another preset plus an inline value |
| `pangaea/preset/carver/*` | carvers for both carving steps |
| `pangaea/preset/effect/full.json` | every effect field |
| `pangaea/preset/color/*` | every color field and the grass color modifier |
| `pangaea/preset/creature/every_category.json` | every mob category |
| `pangaea/preset/spawn_cost/endermen.json` | spawn costs |
| `pangaea/preset/climate/*` | every climate field, including `temperature_modifier` |
| `pangaea/preset/placement/coastal.json` | a placement preset: sets `distance` and `depth` on every placement |
| `pangaea/preset/parameters/cold_band.json` | an object preset: sets one axis on every box |
| `pangaea/preset/parameters/two_islands.json` | a list preset: adds boxes, using every box field |
| `pangaea/preset/terrain/plateau.json` | a terrain entry with `height`, `noise_settings`, `blend`, `falloff` and `variation` |
| `pangaea/preset/terrain/everything.json` | every operation, `shape` inline and by reference, `blend_mode`, every kind of area setting (masks, falloff curves, `strength` ranges, `min_y` / `max_y`, `variation` on and off), a natural-looking crater, scattered lava pits (`scatter` mask with a matching masked `fluid` of a custom block) |
| `worldgen/density_function/mesa_shape.json` | the vanilla density function used as a `shape` |

How `biome/everything.json` resolves:

1. `template: showcase:forest_base` → which starts from `showcase:base`
2. `climate`: frozen preset, then `downfall: 0.6`; the plain `temperature: -0.2` wins over both
3. `effects` and `colors` override the template's (so the autumn grass from `forest_base` is replaced by `full`'s colors)
4. `features`, `carvers`, `spawners` are appended to the template's (duplicates are skipped)
5. `parameters`: the template's single box gets `cold_band`'s temperature and the inline humidity and
   continentalness, then `two_islands` adds two more boxes (three in total)
6. `terrain`: the nine entries of `showcase:everything` (one of which is itself the `plateau` preset), plus a water fluid layer
