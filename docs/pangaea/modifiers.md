# Modifiers

Modifiers change worldgen you don't own: vanilla biomes, other packs' and mods' biomes, structures, noise settings,
placed features and any other data pack registry entry. They live in `data/<namespace>/pangaea/modifier/<kind>/`,
one folder per kind of change:

| Folder | Changes | Entry fields |
|---|---|---|
| `worldgen/` | terrain and fluids of a Pangaea biome | `biome`, `modifiers`, see [terrain.md](terrain.md#where-to-put-them) |
| `feature/` | a biome's placed features | `biomes`, `features` |
| `carver/` | a biome's carvers | `biomes`, `carvers` |
| `creature/` | a biome's mob spawns | `biomes`, `spawners` |
| `spawn_cost/` | a biome's spawn costs | `biomes`, `spawn_costs` |
| `effect/` | a biome's sky, fog, water, sounds, music, particles | `biomes`, `effects` |
| `color/` | a biome's colors | `biomes`, `colors` |
| `ambience/` | a biome's sounds, music and particles | `biomes`, `ambience` |
| `climate/` | a biome's temperature, downfall, precipitation | `biomes`, `climate` |
| `<registry>/` | any other data pack registry entry, for example `structure/`, `structure_set/`, `noise_settings/`, `noise/`, `density_function/`, `placed_feature/`, `configured_feature/`, `configured_carver/`, `template_pool/`, `processor_list/`, `world_preset/`, `multi_noise_biome_source_parameter_list/`, `dimension_type/`, `dimension/` | `targets`, `patch` |

The `<registry>` folder is the registry's folder under `data/<namespace>/` without `worldgen/`: the file
`worldgen/structure/village_plains.json` is changed from `pangaea/modifier/structure/`. This works for every
registry loaded from data packs, including mods' own.

A modifier file is one entry or a list of entries. Sub-folders are allowed.

## Choosing what to change

`biomes` and `targets` take:

- an id: `"minecraft:plains"`
- a tag: `"#minecraft:is_overworld"` (tags of that registry, including other packs' and mods' additions)
- a list of both: `["minecraft:plains", "#minecraft:is_forest"]`
- `"*"`: every entry of the registry

Prefer **tags**: other packs and mods can then add their own biomes or structures to your change. Unknown tags are
logged and match nothing; unknown ids simply never match.

## Biome modifiers

The value is written exactly like the same key in a [biome](biomes.md#keys) and merges with the same rules: preset
ids, inline values and lists of both all work, lists append (duplicates skipped), `{ "remove": "<id>" }` deletes
entries, `{ "add": ... }` forces a duplicate, objects merge field by field and `null` deletes a field.

```json
[
  { "biomes": "#minecraft:is_overworld", "features": { "vegetal_decoration": ["mypack:wild_herbs"] } },
  { "biomes": ["minecraft:plains", "minecraft:meadow"], "features": "mypack:meadow_flowers" },
  { "biomes": "#minecraft:is_forest", "features": { "vegetal_decoration": [{ "remove": "minecraft:flower_default" }] } }
]
```

```json
{ "biomes": "minecraft:plains", "spawners": { "creature": [{ "remove": "minecraft:horse" }, { "type": "minecraft:fox", "weight": 8, "minCount": 2, "maxCount": 4 }] } }
```

```json
{ "biomes": "#minecraft:is_ocean", "effects": { "music": null } }
```

```json
{ "biomes": "minecraft:taiga", "climate": { "temperature": -0.5, "has_precipitation": true } }
```

Biome modifiers also apply to Pangaea biomes, after their template and presets.

## Registry modifiers

`patch` is merged into the entry's JSON: objects merge field by field, `null` deletes a field and any other value
(including a list) replaces the old one. Write the fields in the entry's own vanilla format.

```json
{ "targets": "minecraft:village_plains", "patch": { "biomes": "#mypack:village_biomes" } }
```

```json
{ "targets": "minecraft:overworld", "patch": { "sea_level": 48, "noise": { "height": 320 } } }
```

```json
{ "targets": ["minecraft:ore_diamond", "minecraft:ore_diamond_large"], "patch": { "placement": [ ... ] } }
```

## How it is applied

- While the game loads each worldgen registry, every entry's JSON is changed by the modifiers that target it right
  before it is read. To the game, other mods and players it is as if the original file said so, so Fabric and
  NeoForge biome modifications and the rest of world generation see the changed entry.
- Targets are resolved once per load. Entries no modifier targets cost nothing, and nothing runs per chunk.
- Modifiers apply in a fixed order: for biomes, folder by folder in the order of the table above, then by file path
  (then namespace), then entry order. Every biome gets added features in the same relative order, which avoids feature order cycles
  (see [Keep vanilla's feature order](README.md#best-practices)). The order also decides each feature's random seed,
  so reordering entries in the same step changes where those features generate.
- Changed entries are sent to players in full instead of being read from their own copy of vanilla.
- A broken modifier file is logged and skipped. A file that parses but makes an entry invalid (for example a
  misspelled feature id) fails like a broken data pack file would: the error names the changed entry.
- Changes need a world restart.
- `/pangaea features <biome>` shows a biome's final features per step; without a biome it logs every biome, so you
  can diff two logs (see [Debugging](placement.md#debugging)).