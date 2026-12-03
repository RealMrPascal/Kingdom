# Biome JSON

A file in `data/<namespace>/pangaea/biome/` is a vanilla biome JSON with a few extra keys.
Any valid vanilla `worldgen/biome` JSON plus `parameters` is already a valid Pangaea biome.

## Resolution order

1. **`template`**: the template is resolved first (templates can have templates) and becomes the starting point.
2. **Preset keys**: each key in the table below is expanded and merged onto the template's value, in the order listed.
3. **Everything else**: any other key (for example `temperature`) is copied as-is and replaces the template's value.

The result must be a complete vanilla biome, so somewhere between template, presets and biome you need
`temperature`, `downfall`, `has_precipitation`, `effects` (with `fog_color`, `sky_color`, `water_color`,
`water_fog_color`), `features`, `carvers`, `spawners` and `spawn_costs`.

## Keys

| Key | Preset folder | Goes to | How parts merge |
|---|---|---|---|
| `template` | `template/` | whole biome | single id; see [presets.md](presets.md#templates) |
| `features` | `preset/feature/` | `features` | appended per generation step, duplicates skipped |
| `carvers` | `preset/carver/` | `carvers` | appended per carving step (`air`, `liquid`), duplicates skipped |
| `effects` | `preset/effect/` | `effects` | keys override |
| `colors` | `preset/color/` | `effects` | keys override (applied after `effects`) |
| `spawners` | `preset/creature/` | `spawners` | appended per mob category, duplicates skipped |
| `spawn_costs` | `preset/spawn_cost/` | `spawn_costs` | keys override |
| `climate` | `preset/climate/` | biome root | keys override |
| `parameters` | `preset/parameters/` | `parameters` | see [Parameters](#parameters) |
| `terrain` | `preset/terrain/` | `terrain` | appended |

Plain vanilla keys (`temperature`, `downfall`, `has_precipitation`, `temperature_modifier`,
`creature_spawn_probability`, …) can be set directly and always win over `climate` presets and the template.

## Values: preset ids, inline values, lists

Every preset key accepts:

- a **preset id**: `"features": "mypack:ores"`
- an **inline value** in the preset's format: `"effects": { "fog_color": 16777215 }`
- a **list of both**, merged left to right: `"spawners": ["mypack:farm", { "monster": [] }]`

For `features`, `parameters` and `terrain` (whose own format is a list), a list **without** any preset id is one
inline value. So a vanilla `features` list of lists, a list of several parameter boxes or several terrain entries
all work as you'd expect. As soon as the list contains a preset id, each element is its own part.

## Features

Two formats, usable anywhere (biome, template, preset):

```json
"features": [[], ["minecraft:lake_lava_underground"], [], [], [], [], ["minecraft:ore_coal_upper"], [], [], ["minecraft:trees_plains"], []]
```

```json
"features": {
  "underground_ores": ["minecraft:ore_coal_upper"],
  "vegetal_decoration": ["minecraft:trees_plains"]
}
```

Step names: `raw_generation`, `lakes`, `local_modifications`, `underground_structures`, `surface_structures`,
`strongholds`, `underground_ores`, `underground_decoration`, `fluid_springs`, `vegetal_decoration`,
`top_layer_modification`. Features are added to the end of their step, so put presets in the order the
features should run (see the feature-order note in the [README](README.md#best-practices)).

A step may be a placed-feature tag (`"#mypack:ores"`), but a tag can't be merged with a list: whichever comes later
replaces the other. Use the step-keyed object form when you use tags.

## Parameters

`parameters` decides where the biome generates. Each **box** is an object:

| Field | Default | Meaning |
|---|---|---|
| `preset` | `minecraft:overworld` | multi-noise preset (dimension) to add the biome to |
| `temperature`, `humidity`, `continentalness`, `erosion`, `weirdness` | whole range | a number or `[min, max]`, roughly -1 … 1 |
| `depth` | `0` (surface) | `0` is the surface, `1` is deep underground; use a range for cave biomes |
| `offset` | `0` | 0 … 1; higher makes the biome lose ties against others |

How parts merge:

- an **object** sets its axes on **every** box so far (or becomes the first box if there is none)
- a **list** adds its boxes as new boxes

That allows splitting a box between template and biome:

```json
// template
"parameters": { "temperature": [0.2, 1.0] }
// biome
"parameters": { "humidity": [0.1, 0.3], "continentalness": [-0.455, -0.19] }
// result: one box with temperature, humidity and continentalness
```

And adding a second, separate box:

```json
"parameters": [{ "humidity": [0.1, 0.3] }, [{ "temperature": [-1.0, -0.5], "weirdness": 0.5 }]]
```

A Pangaea biome only wins a spot when it fits the climate at least as well as the vanilla biome there,
so it doesn't replace whole regions by accident.

## Terrain

`terrain` lists terrain and fluid changes applied inside this biome; see [terrain.md](terrain.md).
