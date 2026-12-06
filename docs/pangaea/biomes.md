# Biome JSON

A file in `data/<namespace>/pangaea/biome/` is a vanilla biome JSON with a few extra keys.
Any valid vanilla `worldgen/biome` JSON plus `placement` (or `parameters`) is already a valid Pangaea biome.

## Resolution order

1. **`template`**: the template is resolved first (templates can have templates) and becomes the starting point.
2. **Preset keys**: each key in the table below is expanded and merged onto the template's value, in the order listed.
3. **Everything else**: any other key (for example `temperature`) is copied as-is and replaces the template's value.

So for the same field the order of precedence is, from weakest to strongest: template → preset keys in table order
→ plain keys of the biome. Within one key, parts merge from left to right, so later parts win.

The result must be a complete vanilla biome, so somewhere between template, presets and biome you need
`temperature`, `downfall`, `has_precipitation`, `effects` (with `fog_color`, `sky_color`, `water_color`,
`water_fog_color`), `features`, `carvers`, `spawners` and `spawn_costs`.

Keys that neither vanilla nor Pangaea knows (usually typos such as `featurs`) are reported as a warning in the log.

## Keys

| Key | Preset folder | Goes to | How parts merge |
|---|---|---|---|
| `template` | `template/` | whole biome | single id; see [presets.md](presets.md#templates) |
| `features` | `preset/feature/` | `features` | appended per generation step, duplicates skipped |
| `carvers` | `preset/carver/` | `carvers` | appended per carving step (`air`, `liquid`), duplicates skipped |
| `effects` | `preset/effect/` | `effects` | merged field by field |
| `colors` | `preset/color/` | `effects` | merged field by field (applied after `effects`) |
| `ambience` | `preset/ambience/` | `effects` | merged field by field (applied after `colors`) |
| `spawners` | `preset/creature/` | `spawners` | appended per mob category, duplicates skipped |
| `spawn_costs` | `preset/spawn_cost/` | `spawn_costs` | merged field by field |
| `climate` | `preset/climate/` | biome root | merged field by field |
| `parameters` | `preset/parameters/` | `parameters` | see [Parameters](#parameters) |
| `placement` | `preset/placement/` | `placement` | like `parameters`; see [placement.md](placement.md) |
| `terrain` | `preset/terrain/` | `terrain` | appended, duplicates kept |

Plain vanilla keys (`temperature`, `downfall`, `has_precipitation`, `temperature_modifier`,
`creature_spawn_probability`, …) can be set directly and always win over `climate` presets and the template.

## Values: preset ids, inline values, lists

Every preset key accepts:

- a **preset id**: `"features": "mypack:ores"`
- an **inline value** in the preset's format: `"effects": { "fog_color": 16777215 }`
- a **list of both**, merged left to right: `"spawners": ["mypack:farm", { "monster": [] }]`
- **`null`**, which throws away everything merged so far for that key (including the template's value):
  `"terrain": [null, "mypack:flat"]` replaces the template's terrain instead of adding to it, and `"terrain": null`
  removes it. (`climate` ignores `null`, since it merges into the whole biome.)

For `features`, `parameters`, `placement` and `terrain` (whose own format is a list), a list **without** any preset id or `null`
is one inline value. So a vanilla `features` list of lists, a list of several parameter boxes or several terrain
entries all work as you'd expect. As soon as the list contains a preset id or `null`, each element is its own part.

## How merging works

All keys follow the same rules:

- **Objects merge field by field.** A field you set replaces the old one; fields you don't mention are kept.
  This goes into nested objects too, so you can change one field deep inside without repeating the rest.
- **`null` deletes a field.** `"music": null` inside `effects` removes the template's music.
- **A nested object with a different `type` replaces the old one** instead of merging, since its fields mean
  something else. For example a particle with another `options.type` does not keep the old particle's settings.
- **Lists append.** Lists of ids and mob spawns skip entries an earlier part already added; terrain lists keep them,
  since every entry is a change that is applied. Duplicates *within* one part are kept, so a list can name a mob
  twice to double its weight (vanilla's jungle does this with chickens).
- **`{ "remove": "<id>" }` inside a list deletes earlier entries** whose id (or `type`, for mob spawns) matches.
  `"remove"` also accepts a list of ids.
- **`{ "add": <entry> }` inside a list appends the entry even if an earlier part already has it.** Use it to build on
  a preset and still list something twice, for example a second chicken on top of `minecraft:overworld/farm_animals`
  (that is how vanilla's jungle doubles the chicken weight). `"add"` also accepts a list of entries.

Example: the template has

```json
{
  "effects": {
    "fog_color": 12638463,
    "sky_color": 7907327,
    "mood_sound": { "sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0 }
  },
  "spawners": {
    "monster": [
      { "type": "minecraft:zombie", "weight": 95, "minCount": 4, "maxCount": 4 },
      { "type": "minecraft:skeleton", "weight": 100, "minCount": 4, "maxCount": 4 }
    ]
  }
}
```

and the biome has

```json
{
  "effects": { "mood_sound": { "tick_delay": 3000 }, "sky_color": 5000000 },
  "spawners": { "monster": [{ "remove": "minecraft:zombie" }, { "type": "minecraft:stray", "weight": 80, "minCount": 4, "maxCount": 4 }] }
}
```

The resolved biome keeps the fog color and every mood sound field except the new `tick_delay`, gets the new sky
color, and spawns skeletons and strays but no zombies.

## Features

Two formats, usable anywhere (biome, template, preset):

```json
{
  "features": [[], ["minecraft:lake_lava_underground"], [], [], [], [], ["minecraft:ore_coal_upper"], [], [], ["minecraft:trees_plains"], []]
}
```

```json
{
  "features": {
    "underground_ores": ["minecraft:ore_coal_upper"],
    "vegetal_decoration": ["minecraft:trees_plains"]
  }
}
```

The resolved biome has as many steps as the longest part, so a biome that only names `lakes` ends with an empty
`raw_generation` and `lakes` step and nothing after it. Missing steps are simply empty.

Step names: `raw_generation`, `lakes`, `local_modifications`, `underground_structures`, `surface_structures`,
`strongholds`, `underground_ores`, `underground_decoration`, `fluid_springs`, `vegetal_decoration`,
`top_layer_modification`. Features are added to the end of their step, so put presets in the order the
features should run (see the feature-order note in the [README](README.md#best-practices)).

A step may be a placed-feature tag (`"#mypack:ores"`), but a tag can't be merged with a list: whichever comes later
replaces the other. Use the step-keyed object form when you use tags.

## Placement

`placement` decides where the biome generates, described in words such as `"temperature": "cold"` or
`"terrain": "hills"`. It has its own page: [placement.md](placement.md).

## Parameters

> **Advanced.** `parameters` is the raw way to say where a biome generates, with Minecraft's climate numbers.
> Most biomes are easier to write with [`placement`](placement.md). Both can be used in one biome.

`parameters` decides where the biome generates. Each **box** is an object:

| Field | Type | Default | Meaning |
|---|---|---|---|
| `preset` | id | `minecraft:overworld` | multi-noise preset (dimension) to add the biome to |
| `temperature`, `humidity`, `continentalness`, `erosion`, `weirdness` | number or `[min, max]` | whole range | roughly -1 … 1 |
| `depth` | number or `[min, max]` | `0` (surface) | `0` is the surface, `1` is deep underground; use a range for cave biomes |
| `offset` | number, 0 … 1 | `0` | higher makes the biome lose ties against others |

How parts merge:

- an **object** sets its axes on **every** box so far (or becomes the first box if there is none)
- a **list** adds its boxes as new boxes

That allows splitting a box between template and biome. The template has

```json
{ "parameters": { "temperature": [0.2, 1.0] } }
```

the biome has

```json
{ "parameters": { "humidity": [0.1, 0.3], "continentalness": [-0.455, -0.19] } }
```

and the result is one box with temperature, humidity and continentalness. A list adds separate boxes, here two:

```json
{ "parameters": [{ "humidity": [0.1, 0.3] }, { "temperature": [-1.0, -0.5], "weirdness": 0.5 }] }
```

To both narrow the existing boxes and add a new one, mix in a preset id so each element becomes its own part
(`mypack:cold_band` being a parameters preset):

```json
{ "parameters": ["mypack:cold_band", [{ "temperature": [-1.0, -0.5], "weirdness": 0.5 }]] }
```

A Pangaea biome only wins a spot when it fits the climate at least as well as the vanilla biome there,
so it doesn't replace whole regions by accident.

`placement` uses the same merge rules: an object sets its fields on every placement so far, a list adds
placements.

## Terrain

`terrain` lists terrain and fluid changes applied inside this biome; see [terrain.md](terrain.md).
