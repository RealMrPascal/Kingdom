# Placing biomes

`placement` tells Pangaea **where** a biome generates. You describe the place in words, such as "cold", "wet",
"hills", "near the coast", and Pangaea works out the rest. You don't need to know how Minecraft's climate noises
work.

## The simplest example

`data/mypack/pangaea/biome/misty_hills.json`:

```json
{
  "template": "mypack:temperate",
  "placement": { "temperature": "cold", "humidity": "wet", "terrain": "hills" }
}
```

`mypack:misty_hills` now generates on cold, wet, hilly land in the overworld. Anything you leave out can be
anything: this biome appears at any distance from the ocean, because `distance` isn't given.

## How words combine

- **Different fields** must all be true: `"temperature": "cold", "terrain": "hills"` means cold **and** hilly.
- **A list in one field** means any of them: `"distance": ["coast", "near_inland"]` means on the coast **or**
  just behind it.
- **A range** like `"cold..warm"` means everything from cold to warm (cold, temperate and warm). Ranges work for
  `temperature`, `humidity` and `distance`.
- **A missing field** means "any", except `depth`, which means "on the surface" (or "below the surface"
  when `y` is given).

```json
{
  "placement": {
    "temperature": "cold..temperate",
    "humidity": ["humid", "wet"],
    "distance": ["coast", "near_inland"],
    "exclude": { "terrain": "peaks" },
    "rarity": "uncommon"
  }
}
```

This is a cool-to-mild, humid or wet biome on the coast or just behind it, never on mountain peaks, and only half
as common as it would otherwise be.

## The words

### `temperature`

| Word | In the world (vanilla biomes with this climate) |
|---|---|
| `frozen` | snow and ice: snowy plains, ice spikes |
| `cold` | cool: plains, taiga |
| `temperate` | mild: forests, flower forests, birch forests |
| `warm` | warm: savanna, jungle |
| `hot` | very hot and dry climates: desert, badlands |

### `humidity`

From driest to wettest: `arid`, `dry`, `neutral`, `humid`, `wet`. Humidity decides how lush a place is: in
vanilla, the wet end of a temperature has dark forests, jungles and old-growth taiga, the dry end has plains and
savannas.

### `distance`: how far from the ocean

| Word | In the world |
|---|---|
| `deep_ocean` | the deep sea |
| `ocean` | the normal sea |
| `coast` | the shoreline, where land meets the sea |
| `near_inland` | just behind the coast |
| `mid_inland` | inland |
| `far_inland` | deep inland, where the land is highest overall |
| `oceans` | `deep_ocean` and `ocean` |
| `inland` | `near_inland` to `far_inland` |
| `land` | `coast` to `far_inland` |
| `remote_islands` | rare islands far out at sea (where vanilla puts mushroom fields) |

### `terrain`: the shape of the land

| Word | In the world |
|---|---|
| `peaks` | high, sharp mountain tops |
| `mountains` | mountain slopes below the peaks |
| `plateau` | high, flat ground inland |
| `hills` | rolling hills |
| `plains` | flat land |
| `lowlands` | low ground near rivers and valleys |
| `windswept` | broken, shattered hills |
| `swamp` | very flat, low, wet land |
| `valleys` | the bottom of valleys, where rivers run |
| `river` | rivers |
| `beach` | beaches |

All terrain words are on land (from the coast inland), and some also narrow the distance: `beach` is always on
the coast, `peaks`, `mountains`, `windswept` and `swamp` are always inland and `plateau` is always mid or far
inland. For biomes in the sea, leave `terrain` out and use `distance`. If you combine
words that can't both be true, such as `"terrain": "beach", "distance": "far_inland"`, the game warns that the
placement describes no area.

### `depth`

| Word | In the world |
|---|---|
| `surface` (default) | on the surface; underground below it as well, unless a cave biome is there |
| `surface_only` | on the surface only |
| `underground` | caves, like lush caves and dripstone caves |
| `deep_underground` | near the bottom of the world, like the deep dark |

Good to know about cave biomes:

- Like vanilla cave biomes, an underground biome also fills the caves *around* its area, wherever no other cave
  biome is closer. Its terrain changes only apply to the area you described, so a carved cavern stays where
  you put it.
- `rarity` splits a biome into thin slices, which suits surface biomes but makes caverns narrow. For a big
  cave, describe one compact area instead, for example only `"humidity": "arid"`.
- Underground biomes never show up on the surface, so the coverage report leaves them out. Check them with
  `/locate biome` and `/pangaea here` underground.

### `y`

`depth` is measured from the terrain surface, so the same depth is higher under mountains than under plains.
To pin a biome to fixed block heights, for example the deepslate layer, use `y`:

```json
{ "placement": { "humidity": "arid", "y": { "max": 0 } } }
```

`min` and `max` are block heights, both included, and either can be left out. With `y` given, a missing `depth`
means "below the surface" (`underground` and `deep_underground`) instead of "on the surface". Biomes are stored
per 4 blocks, so the edge snaps to steps of 4. `y` can't be used inside `exclude`, and the coverage report leaves
height-limited biomes out.

## Variants of other biomes

`inside` limits your biome to where certain vanilla biomes generate. Together with `rarity` you get a variant:

```json
{ "placement": { "inside": "minecraft:plains", "rarity": "rare" } }
```

This replaces about a quarter of every plains area with your biome. You can narrow it down further with other
fields, for example `"distance": "coast"` for plains variants only near the sea. `inside` accepts a list of
biomes too. It only knows vanilla biomes, not biomes added by other mods or by Pangaea.

## Rarity and competing biomes

`rarity` says how much of the described area your biome takes:

| Value | Share of the area |
|---|---|
| `common` (default) | all of it |
| `uncommon` | about half |
| `rare` | about a quarter |
| `very_rare` | about an eighth |
| a number above 0, up to 1 | that share, for example `0.3` |

Shares are approximate: check them with `/pangaea coverage` (see [Debugging](#debugging)). Rarity makes patches
smaller and rarer. It can't make a biome's patches larger than the area you describe.

**Against vanilla biomes**, a Pangaea biome always wins the area it describes.

**When Pangaea biomes want the same area**, they share it, and the result is always the same for the same data packs:

- A higher `priority` (a whole number, default `0`) claims its share first. Lower priorities get what is left.
- When a biome and the biomes of the same priority that overlap it want more than the whole area, they all get
  proportionally less. Two `common` biomes in the same place each get about half.
- Within the same priority, biomes take their shares in alphabetical order of their id.

Each biome keeps every kind of terrain it asked for: the area is shared by temperature, so within each
temperature band of its description a biome gets a slightly warmer or colder part, as broad patches, never a
different landform. A rare variant of plains therefore sits along one temperature edge of the plains it replaces.

## Several places for one biome

A list gives the biome several separate places. They add up:

```json
{
  "placement": [
    { "temperature": "frozen", "terrain": "peaks" },
    { "temperature": "cold", "terrain": "mountains", "rarity": "rare" }
  ]
}
```

`placement` merges like `parameters` (see [Parameters](biomes.md#parameters)): a template can say
`"placement": { "depth": "surface_only" }` and every rule of a biome using it gets that field, while a list adds
rules. Placements can also be presets in `pangaea/preset/placement/`.

## Raw climate values

Under the words are Minecraft's six climate values, each roughly from -1 to 1. You can use them directly and
mix them with words in one placement:

| Field | Value | Meaning |
|---|---|---|
| `temperature`, `humidity`, `depth` | a word, or a number, or `[min, max]` | see above; for `depth`, `0` is the surface and every `1` is about 128 blocks deeper |
| `continentalness` | a number or `[min, max]` | how far inland, the raw value behind `distance` |
| `erosion` | a number or `[min, max]` | how flat the land is: low values are mountains, high values are flat |
| `weirdness` | a number or `[min, max]` | ridges and rivers, the raw value behind most `terrain` words |
| `offset` | 0 … 1 | makes the biome lose ties against others; `0` by default |
| `y` | `{ "min": …, "max": … }` | block heights, see [`y`](#y); also works in `parameters` |
| `preset` | an id | the dimension, `minecraft:overworld` by default |

```json
{ "placement": { "temperature": "warm", "terrain": "plateau", "weirdness": [0.4, 0.5667], "offset": 0.1 } }
```

The words describe the overworld. For the nether (`"preset": "minecraft:nether"`), use raw numbers.

`exclude` accepts a placement or a list of them, without `preset`, `rarity` or `priority`. Inside `exclude`, a
missing `depth` means any depth.

The old `parameters` key still works exactly as before and can be used next to `placement`; its boxes are not
shared with competing biomes and don't use `rarity`. A placement with `"type": "raw"` is the same as a
`parameters` box.

## Debugging

The debug tools are only available when **debug keys are enabled** in the Cobblemon config (the `Debug` category,
`enable_debug_keys`), and only to operators. Rejoin the world after changing the setting.

| Command | What it shows |
|---|---|
| `/pangaea here` | the six climate values where you stand, the words that describe them, the biome there and which of its placements picked it, or the closest Pangaea biome if a vanilla biome won |
| `/pangaea describe <biome>` | where a Pangaea biome generates, written in words where possible |
| `/pangaea coverage [radius] [spacing]` | how common every biome is around you (default: 2048 blocks around you, one sample every 64 blocks) |
| `/pangaea features [biome]` | the placed features of a biome per generation step, in order, after every worldgen modifier ran; without a biome, every biome sorted by id (the full list goes to the server log, so two logs can be diffed) |
| `/pangaea map [radius] [spacing]` | saves a biome map around you as `pangaea/biome_map.png` in the world folder; Pangaea biomes are bright, others pale, and the colors are listed in chat |

With debug keys enabled, the server also logs a coverage report for 4096 blocks around the world spawn when it
starts.

### Warnings in the log

All placement messages start with `[pangaea/placement]`:

| Warning | Meaning and fix |
|---|---|
| `placement #2 describes no area` | the words of that placement can't all be true at once; remove one |
| `placement #1 could not be compiled: … does not generate in minecraft:overworld` | an `inside` biome is not a vanilla biome of that dimension |
| `… placement #1 competes with … at priority 0; it gets 50% of the share it asked for` | several biomes want the same place; give one a higher `priority`, make them rarer or describe them more narrowly |
| `placement #1 is completely taken by …` | a higher-priority biome uses the whole area, so this placement never generates |
| `… only got 40% of its share` | there was less room left than its rarity asked for |
| `… (raw parameters) and … claim the same climate area` | a `parameters` box overlaps another biome, and which one wins depends on load order |
| `… never generated in the sample area` / `is very rare here` | from the coverage report: the biome exists but is missing or rare around spawn; describe a wider area or make it less rare |

## Migrating from `parameters`

Every `parameters` box keeps working. To switch to words, run `/pangaea describe <biome>` on the old biome: it
prints each box with the axes that line up with the words already named. Then replace the numbers.

Before:

```json
{
  "parameters": {
    "temperature": [-0.45, -0.15],
    "humidity": [0.3, 1.0],
    "continentalness": [-0.19, 0.03],
    "erosion": [-0.375, 0.05]
  }
}
```

After:

```json
{
  "placement": {
    "temperature": "cold",
    "humidity": "wet",
    "distance": ["coast", "near_inland"],
    "terrain": "hills"
  }
}
```

The two are close, not identical: `hills` also follows the terrain shape, so the new biome stays off the bottom of
river valleys and off the highest ridges, where the old box would have generated too.
