# Templates and presets

## Templates

`data/<namespace>/pangaea/template/<name>.json` is written exactly like a biome (all keys from
[biomes.md](biomes.md) work, including `template` to build on another template). A biome uses it with
`"template": "<namespace>:<name>"`.

The template is fully resolved first; the biome's keys are then merged on top using each key's merge rule
(see [How merging works](biomes.md#how-merging-works)). That means a biome *extends* its template's features,
spawners and so on, *overrides* single fields of its effects, colors and climate, and replaces plain keys.

`template/temperate.json`:

```json
{
  "climate": "mypack:temperate",
  "effects": "mypack:overworld_sky",
  "carvers": "mypack:caves",
  "features": ["mypack:underground", "mypack:top_layer"],
  "spawners": ["mypack:monsters", "mypack:cave_ambient"],
  "spawn_costs": {},
  "parameters": { "temperature": [0.2, 1.0] }
}
```

`template/temperate_forest.json`:

```json
{ "template": "mypack:temperate", "features": "mypack:forest_trees", "colors": "mypack:autumn" }
```

Templates that reference each other in a loop are reported as an error.

If two data packs contain a template or preset with the same id, the one from the pack loaded last is used, like
any other data pack file.

## Presets

A preset is a JSON file holding **one value** for one biome key, in the same format you would write
inline in the biome. Presets can also be a list mixing other preset ids and inline values, so you can
bundle small presets into bigger ones:

`preset/feature/forest_floor.json`:

```json
[{ "vegetal_decoration": ["minecraft:trees_plains"] }, "mypack:flowers"]
```

The id of `data/mypack/pangaea/preset/feature/forest_floor.json` is `mypack:forest_floor`. Ids only need to be
unique per folder: `preset/feature/forest` and `preset/color/forest` don't clash.

### `feature/`

Placed features per generation step, as a vanilla list of lists or an object keyed by step name.

```json
{ "underground_ores": ["minecraft:ore_coal_upper", "minecraft:ore_iron_middle"], "underground_decoration": ["minecraft:fossil_upper"] }
```

### `carver/`

Configured carvers per carving step (`air`, `liquid`).

```json
{ "air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"] }
```

### `effect/`

Any vanilla biome `effects` fields.

```json
{
  "fog_color": 12638463, "sky_color": 7907327, "water_color": 4159204, "water_fog_color": 329011,
  "foliage_color": 10387789, "grass_color": 9551193, "grass_color_modifier": "none",
  "particle": { "options": { "type": "minecraft:white_ash" }, "probability": 0.005 },
  "ambient_sound": "minecraft:ambient.basalt_deltas.loop",
  "mood_sound": { "sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0 },
  "additions_sound": { "sound": "minecraft:ambient.basalt_deltas.additions", "tick_chance": 0.0111 },
  "music": { "sound": "minecraft:music.overworld.forest", "min_delay": 12000, "max_delay": 24000, "replace_current_music": false }
}
```

### `color/`

The same format as `effect/`, intended for colors only (`fog_color`, `sky_color`, `water_color`,
`water_fog_color`, `grass_color`, `foliage_color`, `grass_color_modifier`). Colors are merged into `effects`
after the `effects` key, so a biome can use one shared effect preset and swap palettes.

```json
{ "grass_color": 12235328, "foliage_color": 13923393, "grass_color_modifier": "dark_forest" }
```

### `ambience/`

The same format as `effect/`, intended for sounds, music and particles only (`ambient_sound`, `mood_sound`,
`additions_sound`, `music`, `particle`). Ambience is merged into `effects` after `colors`, so a biome can keep its
template's look and swap only how it sounds.

```json
{
  "music": { "sound": "minecraft:music.overworld.forest", "min_delay": 12000, "max_delay": 24000, "replace_current_music": false }
}
```

### `creature/`

Mob spawners per category: `monster`, `creature`, `ambient`, `axolotls`, `underground_water_creature`,
`water_creature`, `water_ambient`, `misc`.

```json
{ "creature": [{ "type": "minecraft:cow", "weight": 8, "minCount": 4, "maxCount": 4 }] }
```

### `spawn_cost/`

```json
{ "minecraft:enderman": { "energy_budget": 1.0, "charge": 0.12 } }
```

### `climate/`

Merged into the biome root. Plain keys in the biome win over it.

```json
{ "temperature": -0.5, "downfall": 0.9, "has_precipitation": true, "temperature_modifier": "frozen" }
```

### `parameters/`

An object sets axes on every box; a list adds boxes (see [biomes.md](biomes.md#parameters)).

```json
{ "temperature": [-0.45, -0.15] }
```

```json
[
  { "temperature": [-1.0, -0.45], "continentalness": [-0.455, -0.19], "weirdness": [-1.0, -0.05] },
  { "continentalness": [-0.455, -0.19], "weirdness": [0.05, 1.0], "offset": 0.1 }
]
```

### `terrain/`

One terrain entry or a list of them (see [terrain.md](terrain.md)). Usable both in a biome's `terrain`
and in the `modifiers` of a `modifier/worldgen` file. The other preset kinds can be used in
[modifiers](modifiers.md) to change existing biomes.

```json
{ "type": "cobblemon:terrain", "operation": "raise", "height": 110, "blend": 0.1, "variation": { "depth": 6 } }
```
