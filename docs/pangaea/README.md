# Pangaea

Pangaea is Cobblemon's data-driven biome system. A datapack can add new biomes to existing dimensions,
place them in the climate space next to vanilla biomes, and reshape the terrain inside them, without
touching any vanilla `worldgen` file.

Biomes are built from small reusable JSON pieces: **templates** (a whole base biome) and **presets**
(one part of a biome, such as its features, colors or mob spawns).

## Guides

| Page | What it covers |
|---|---|
| [biomes.md](biomes.md) | The biome JSON, every key, and how values merge |
| [placement.md](placement.md) | Where a biome generates: placing biomes in plain words, rarity, variants, debugging commands |
| [presets.md](presets.md) | Templates and every preset type |
| [terrain.md](terrain.md) | Terrain and fluid shaping, natural-looking terrain, standalone worldgen modifier files |
| [modifiers.md](modifiers.md) | Changing anything in existing worldgen: biome features, carvers, mobs, effects and climate by id or tag, and any other worldgen file (structures, noise settings, placed features, ...); how Cobblemon adds its own features |
| [vanilla.md](vanilla.md) | Every vanilla biome as a template (`minecraft:<biome>`) and the presets they are built from |
| [examples/](examples/) | `pangaea_showcase`, a datapack that uses every option |

## Folder layout

Everything lives under `data/<namespace>/pangaea/`:

```
data/<namespace>/pangaea/
├── biome/                 biomes                       → biome id  <namespace>:<file name>
├── template/              whole base biomes
├── modifier/              changes to existing worldgen, see modifiers.md
│   ├── worldgen/          terrain and fluid changes to a Pangaea biome
│   ├── feature/ carver/ effect/ color/ ambience/ creature/ spawn_cost/ climate/
│   │                      one biome key, changed in any biomes (ids, #tags or "*")
│   └── structure/ noise_settings/ placed_feature/ ...
│                          any other data pack registry, by its path without "worldgen/"
└── preset/
    ├── feature/           placed features per generation step
    ├── carver/            carvers
    ├── effect/            sky, fog, water, sounds, music, particles
    ├── color/             colors only (merged into effects)
    ├── ambience/          sounds, music and particles only (merged into effects)
    ├── creature/          mob spawners per category
    ├── spawn_cost/        spawn costs
    ├── climate/           temperature, downfall, precipitation
    ├── placement/         where the biome generates, in words
    ├── parameters/        where the biome generates, as raw climate numbers
    └── terrain/           terrain and fluid shaping
```

Sub-folders are allowed everywhere: `preset/feature/ores/deep.json` is the preset `<namespace>:ores/deep`.

## Quick start

`data/mypack/pangaea/biome/misty_meadow.json`:

```json
{
  "template": "mypack:temperate",
  "colors": { "fog_color": 13421772, "grass_color": 8379507 },
  "features": "mypack:meadow_flowers",
  "placement": { "temperature": "warm", "humidity": "wet", "terrain": "hills", "rarity": "uncommon" },
  "terrain": { "type": "cobblemon:terrain", "operation": "raise", "height": 90 }
}
```

This creates the biome `mypack:misty_meadow`. It starts from the template `mypack:temperate`, recolors it,
adds the flower preset, places it on warm, wet hills in the overworld (half as often as it could) and raises the ground there to about Y 90, with a
gently uneven top and soft, irregular edges.

## How it loads

1. When the world's biome registry loads, every file in `pangaea/biome/` is resolved (template, then presets,
   then the biome's own keys) into a vanilla biome and registered. Errors are logged per file; a broken biome
   is skipped and the rest still load.
2. While each worldgen registry loads, the `pangaea/modifier/<kind>/` files change its entries before the game reads
   them (Pangaea biomes from step 1 included).
3. Once noise settings exist, every biome's `terrain` and every `pangaea/modifier/worldgen/` file is applied.
4. `/reload` re-reads and checks all biome files and logs any errors, but changes to biomes, placements, terrain
   and modifiers only take effect after a world restart, just like vanilla worldgen.

Biome ids must not clash with `worldgen/biome` files; a clash is logged and the Pangaea biome is skipped.

## Vanilla templates

Cobblemon ships every vanilla biome as a template, `minecraft:plains`, `minecraft:crimson_forest` and so on, built
from shared presets such as `minecraft:overworld/ores`, `minecraft:water/cold` or `minecraft:music/forest`. Templates
are never biomes themselves, they never generate and don't show up in `/locate`. Start a biome from one and change
what you need; [vanilla.md](vanilla.md) lists all of them. Like your own files, they reuse each other: a preset
can be another preset plus a few entries (`minecraft:jungle/farm_animals` is `minecraft:overworld/farm_animals`
plus a second chicken), and a template can be another template plus a few changes (`minecraft:snowy_taiga` starts
from `minecraft:taiga`).

## Best practices

- **One template per family of biomes.** Put everything shared (carvers, underground features, monsters,
  base effects, climate) in a template. Biomes then only say what makes them different.
- **Small, single-purpose presets.** `ores`, `flowers`, `farm_animals` are easier to reuse than `forest_stuff`.
  Presets may include other presets, so you can still build bigger bundles from small ones.
- **Keep vanilla's feature order.** If two biomes contain the same two features, they must be in the same
  relative order in both, or the game crashes with a "feature order cycle". Copy orders from vanilla biomes and
  combine presets in a consistent order.
- **Describe placements in words.** `placement` with words like `cold` and `hills` is easier to get right than
  raw `parameters`. Use `rarity` to make a biome rarer and the `/pangaea` debug commands (see
  [placement.md](placement.md#debugging)) or the debug biome-border key bind to check where it actually appears.
- **Use `blend` for natural edges.** Terrain changes fade in over `blend` climate units on each side of the biome
  border (default `0.05`).
  `0` gives cliffs at the biome border. See [Making terrain look natural](terrain.md#making-terrain-look-natural).
- **Override, don't copy.** If a biome needs a slightly different value than its template, set only that field;
  nested fields merge, `null` deletes a field and `{ "remove": "<id>" }` drops a list entry
  (see [How merging works](biomes.md#how-merging-works)).
