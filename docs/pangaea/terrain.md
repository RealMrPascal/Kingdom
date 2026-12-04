# Terrain

Terrain entries change world generation inside a biome: they reshape the ground or fill basins with a fluid.
A change is strongest deep inside the biome and fades out towards its edges, so the terrain follows wherever
the biome generates. Out of the box the fade is soft and the edges are slightly irregular, so a lowered or raised
area looks natural without any extra settings.

## Where to put them

**In the biome** (most common), under `terrain`:

```json
{
  "terrain": [
    "mypack:plateau",
    { "type": "cobblemon:fluid", "level": 62 }
  ]
}
```

**In a separate file** `data/<namespace>/pangaea/modifier/worldgen/<name>.json`, to change a biome you don't
own (for example another pack's) or to keep terrain apart from the biome:

```json
{
  "biome": "otherpack:marsh",
  "modifiers": [
    "mypack:plateau",
    { "type": "cobblemon:terrain", "operation": "lower", "height": 54 }
  ]
}
```

`modifiers` accepts the same preset ids and inline entries as `terrain`. Both only affect biomes that have
`parameters`. To change features, mobs, effects or anything else in existing biomes and worldgen files, see
[modifiers.md](modifiers.md).

Entries are applied in order: first every biome's own `terrain` (biomes sorted by id), then every
`modifier/worldgen` file (sorted by file id). A later entry works on the terrain the earlier ones produced, so a
`raise` followed by a `lower` carves a lake into a plateau.

## Fields every entry has

| Field | Type | Default | Meaning |
|---|---|---|---|
| `type` | id | required | `cobblemon:terrain` or `cobblemon:fluid` |
| `noise_settings` | id | `minecraft:overworld` | the noise settings (dimension terrain) to change |
| `blend` | number, 0 … 2 | `0.05` | how wide the fade at the biome's edge is, in climate units. The fade is centred on the biome border: terrain starts changing `blend` before the biome begins and is fully changed `blend` inside it, so neighbouring biomes slope smoothly into it. `0` gives a hard cliff at the border |

## `cobblemon:terrain`

Reshapes the ground. One entry does one **operation**, chosen with `operation`, and every operation accepts the
same settings for **where** and **how strongly** it applies.

```json
{ "type": "cobblemon:terrain", "operation": "lower", "height": 54 }
```

### Operations

Operation ids may be written without namespace: `"lower"` is the same as `"cobblemon:lower"`.

| Operation | What it does |
|---|---|
| `raise` | adds ground up to a target surface, never removes any |
| `lower` | removes ground down to a target surface, never adds any |
| `set` | replaces the ground with the target surface |
| `flatten` | pulls the ground halfway (adjustable) towards the target surface |
| `clamp` | keeps the surface between a minimum and maximum height |
| `terrace` | cuts slopes into flat steps |
| `roughness` | adds bumps and dips to the existing ground |
| `sequence` | runs several operations one after another in the same area |

#### `raise`, `lower`, `set`, `flatten`

| Field | Type | Default | Meaning |
|---|---|---|---|
| `height` | whole number | one of `height` / `shape` | the target surface Y |
| `shape` | density function | one of `height` / `shape` | a custom target instead of a flat height: inline, or the id of a `worldgen/density_function` file. Positive values are solid |
| `roughness` | number, 0 … 256 | the `variation` `depth` | how many blocks the target height varies up and down. Only with `height` |
| `amount` | number, 0 … 1 | `1` (`0.5` for `flatten`) | how far the ground moves towards the target |

```json
{ "type": "cobblemon:terrain", "operation": "raise", "height": 90 }
```

```json
{ "type": "cobblemon:terrain", "operation": "flatten", "height": 72, "amount": 0.8 }
```

```json
{
  "type": "cobblemon:terrain",
  "operation": "lower",
  "shape": { "type": "minecraft:y_clamped_gradient", "from_y": 0, "to_y": 128, "from_value": 1.5, "to_value": -1.5 }
}
```

To use your own density function file write its id, for example `"shape": "mypack:mesa_shape"` for
`data/mypack/worldgen/density_function/mesa_shape.json`. Every vanilla density function type works, so terraces,
mesas, spikes and ridges are all possible. As a rule of thumb a value of `0` is the surface and values change by
about `0.05` per block.

#### `clamp`

| Field | Type | Default | Meaning |
|---|---|---|---|
| `min` | whole number | none | ground below this Y is filled up to it |
| `max` | whole number | none | ground above this Y is cut down to it |

At least one of the two is required, and `min` must be below `max`.

```json
{ "type": "cobblemon:terrain", "operation": "clamp", "min": 62, "max": 140 }
```

#### `terrace`

| Field | Type | Default | Meaning |
|---|---|---|---|
| `step` | whole number, 1 … 128 | `8` | height of each step in blocks |
| `sharpness` | number, 0 … 0.95 | `0.6` | how much of each step is a steep riser; higher gives narrower, sharper cliffs |
| `offset` | whole number | `0` | moves all steps up by this many blocks |

```json
{ "type": "cobblemon:terrain", "operation": "terrace", "step": 6, "sharpness": 0.7 }
```

The ground snaps up to the next step, so terraced hills end up a few blocks higher. Only the ground near the
surface is changed; caves keep their shape.

#### `roughness`

| Field | Type | Default | Meaning |
|---|---|---|---|
| `amount` | number, 0 … 256 | `4` | roughly how many blocks the ground moves up and down |
| `scale` | number, 1 … 4096 | `24` | size of the bumps in blocks |
| `octaves`, `persistence`, `lacunarity`, `noise` | | | see [Noise settings](#noise-settings) |

```json
{ "type": "cobblemon:terrain", "operation": "roughness", "amount": 3, "scale": 16 }
```

The size is approximate: bumps on steep ground come out smaller and on flat ground larger. Only the ground near
the surface is changed; caves keep their shape.

#### `sequence`

| Field | Type | Default | Meaning |
|---|---|---|---|
| `steps` | list of operations | required | operations to run in order, each written like an entry without `type` |

All steps share the entry's area settings (mask, falloff, strength, height range, variation).

```json
{
  "type": "cobblemon:terrain",
  "operation": "sequence",
  "steps": [
    { "operation": "raise", "height": 120 },
    { "operation": "terrace", "step": 6 }
  ]
}
```

#### `blend_mode`

Every operation, including each step of a sequence, may set `blend_mode` to change how its result combines with
the ground that was there:

| Blend mode | Result |
|---|---|
| `max` | keeps whichever is more solid: only adds ground (what `raise` and `clamp`'s `min` use) |
| `min` | keeps whichever is less solid: only removes ground (what `lower` and `clamp`'s `max` use) |
| `lerp` | replaces the ground (what `set` and `flatten` use) |
| `add` | adds to the ground (what `terrace` and `roughness` use) |
| `multiply` | multiplies the ground's solidity |

```json
{ "type": "cobblemon:terrain", "operation": "set", "height": 70, "blend_mode": "max" }
```

### Where and how strongly it applies

| Field | Type | Default | Meaning |
|---|---|---|---|
| `mask` | mask | none (the whole biome) | an extra area to limit the change to, see [Masks](#masks) |
| `falloff` | falloff | `smoothstep` | how the change fades from the centre to the edge, see [Falloff](#falloff) |
| `strength` | number 0 … 1, or `[min, max]` | `1` | how strongly the change applies at the centre. A range lets noise pick a value per spot |
| `min_y` | whole number | none | the change only applies above this Y |
| `max_y` | whole number | none | the change only applies below this Y |
| `y_fade` | whole number, 0 … 256 | `8` | blocks over which `min_y` and `max_y` fade in |
| `variation` | object or `false` | on | natural randomness, see [Making terrain look natural](#making-terrain-look-natural) |

The change is always limited to the biome. A mask limits it further: both have to apply.

#### Masks

| Mask `type` | Fields | Area |
|---|---|---|
| `circle` | `x`, `z`, `radius` | a circle around block `x`, `z` |
| `ellipse` | `x`, `z`, `radius_x`, `radius_z`, `rotation` (degrees, default `0`) | an oval, turned by `rotation` |
| `rectangle` | `x`, `z`, `width`, `length`, `rotation` (degrees, default `0`) | a rectangle centred on `x`, `z` |
| `noise` | `threshold` (-1 … 1, default `0`), `fade` (0.01 … 2, default `0.2`), noise settings (`scale` default `64`) | scattered patches where the noise is above `threshold` |
| `density_function` | `function` | any density function: `1` or more is fully inside, `0` or less outside |
| `scatter` | `radius` (number or `[min, max]`), `spacing` (16 … 8192, default `256`), `chance` (0 … 1, default `1`) | repeated circles: the world is split into squares of `spacing` blocks and each square gets at most one circle, at a random spot with a random radius. `chance` is the share of squares that get one. `radius` may be at most `spacing` |

`x`, `z`, the radii, `width` and `length` are in blocks. Shapes are strongest at their centre and fade to their
edge following the `falloff`.

```json
{
  "type": "cobblemon:terrain",
  "operation": "lower",
  "height": 48,
  "mask": { "type": "circle", "x": 0, "z": 0, "radius": 40 }
}
```

```json
{
  "type": "cobblemon:terrain",
  "operation": "raise",
  "height": 85,
  "mask": { "type": "noise", "threshold": 0.4, "scale": 96 }
}
```

A crater in about every third 300-block square of the biome; where and how big differs per world:

```json
{
  "type": "cobblemon:terrain",
  "operation": "lower",
  "height": 50,
  "falloff": "ease_out",
  "mask": { "type": "scatter", "spacing": 300, "radius": [20, 45], "chance": 0.35 }
}
```

#### Falloff

How strong the change is between the edge of its area and the centre (or a `blend` width inside the biome edge).
Falloffs without settings are written as a plain name.

| Falloff | Shape |
|---|---|
| `linear` | an even slope |
| `smoothstep` | soft at both ends (default) |
| `smootherstep` | even softer at both ends, steeper in the middle |
| `ease_in` | gentle at the edge, steep towards the centre: wide shallow rims |
| `ease_out` | steep at the edge, gentle at the centre: sharp rims, round bottoms |
| `{ "type": "exponential", "exponent": 4 }` | like `ease_in` with adjustable strength; negative values act like `ease_out`. `exponent` -32 … 32, default `4` |
| `{ "type": "curve", "points": [[0, 0], [0.5, 0.8], [1, 1]] }` | your own curve through `[position, strength]` points, both 0 … 1, positions increasing |

```json
{ "type": "cobblemon:terrain", "operation": "lower", "height": 50, "falloff": "ease_out" }
```

### Making terrain look natural

Every terrain entry has a `variation` block that is **on by default**:

| Field | Type | Default | Meaning |
|---|---|---|---|
| `edge` | number, 0 … 1 | `0.35` | how much noise roughens the edge of the area; `0` gives smooth, regular borders |
| `warp` | number, 0 … 256 | `12` | how many blocks noise pushes the outline of the area around: both the biome's edge and a `mask` shape, so borders stop following the climate exactly and circles stop looking like circles |
| `depth` | number, 0 … 256 | `3` | how many blocks a target `height` varies up and down inside the area, so floors and plateaus are not perfectly flat |
| `scale` | number, 1 … 4096 | `40` | size of the variation in blocks; smaller is busier |
| `octaves`, `persistence`, `lacunarity`, `noise` | | | see [Noise settings](#noise-settings) |

Fields you leave out keep their default, so `"variation": { "depth": 8 }` only makes floors bumpier.
`"variation": false` turns all of it off, for clean geometric shapes.

The randomness comes from the world seed and the entry's position in its file, so the same world always
generates the same terrain, and it continues seamlessly across chunk borders.

**A plain lower**, with every bit of randomness turned off. It has a perfectly flat floor and a smooth, regular
rim that follows the biome's climate edge:

```json
{ "type": "cobblemon:terrain", "operation": "lower", "height": 50, "variation": false }
```

**The same lower with the defaults** already has an uneven floor and an irregular rim:

```json
{ "type": "cobblemon:terrain", "operation": "lower", "height": 50 }
```

**A natural-looking crater**: a circle whose outline is warped, a rim that rises gently and drops steeply, a floor
that varies by several blocks, and a depth that differs from spot to spot:

```json
{
  "type": "cobblemon:terrain",
  "operation": "lower",
  "height": 48,
  "mask": { "type": "circle", "x": 0, "z": 0, "radius": 40 },
  "falloff": { "type": "curve", "points": [[0.0, 0.0], [0.3, 0.6], [1.0, 1.0]] },
  "strength": [0.7, 1.0],
  "variation": { "edge": 0.6, "warp": 16, "depth": 5, "scale": 24, "octaves": 4 }
}
```

Tips:

- Use a soft `falloff` (`smoothstep`, `smootherstep`, `ease_in`) and a `blend` of `0.05` or more to avoid walls.
- Keep `scale` around the size of the area or smaller; much larger and the variation looks like a tilt.
- Raise `edge` and `warp` for wild, ragged outlines, lower them for tidy ones.

### Noise settings

`variation`, the `noise` mask and the `roughness` operation take the same noise fields:

| Field | Type | Default | Meaning |
|---|---|---|---|
| `scale` | number, 1 … 4096 | depends on where it is used | size of the noise features in blocks |
| `octaves` | whole number, 1 … 8 | `3` | layers of finer detail on top |
| `persistence` | number, 0 … 1 | `0.5` | how strong each finer layer is compared to the one before |
| `lacunarity` | number, 1 … 4 | `2` | how much finer each layer is than the one before |
| `noise` | id | `cobblemon:variation` | a `worldgen/noise` file to sample |

## `cobblemon:fluid`

Fills air below `level` with a fluid, where generation would otherwise leave air. Combine it with a
`lower` entry for lakes. It takes every field from [Where and how strongly it applies](#where-and-how-strongly-it-applies)
and `variation`, like terrain.

| Field | Type | Default | Meaning |
|---|---|---|---|
| `block` | block id | `minecraft:water` | the fluid block |
| `level` | whole number | required | fluid surface Y (the fluid fills up to `level - 1`) |

The fluid fills wherever the area applies at least halfway: with the default `smoothstep` falloff that is up to the
biome's border, or up to the outline of a `mask`. Give the fluid the same `mask`, `falloff` and `blend` as the
`lower` entry it fills, so the water ends where the basin does. `strength` below `0.5` means no fluid at all.

```json
{ "type": "cobblemon:fluid", "block": "minecraft:lava", "level": 40 }
```

## Tips

- Changes apply when the world loads. Restart the world after editing them; `/reload` is not enough.
- Terrain changes follow the biome's climate area and reach `blend` into the neighbouring biomes, so the ground
  slopes into the biome instead of forming a wall at its border. Keep `blend` small if neighbours shouldn't be
  pulled up or down much, and larger for wide, gentle transitions.
- Use `min_y` and `max_y` to protect what lies above or below, for example to only flatten hilltops.
- To hollow out a cavern that never breaks through to the surface, `lower` to a `shape` built on
  `minecraft:overworld/depth` (about `0` at the surface, `+1` every 128 blocks down). This keeps the ground
  within roughly 40 blocks of the surface solid, whatever the height of the land above:

  ```json
  {
    "type": "cobblemon:terrain",
    "operation": "lower",
    "shape": {
      "type": "minecraft:mul",
      "argument1": 8,
      "argument2": {
        "type": "minecraft:add",
        "argument1": 0.3,
        "argument2": { "type": "minecraft:mul", "argument1": -1, "argument2": "minecraft:overworld/depth" }
      }
    },
    "min_y": -50,
    "max_y": 64
  }
  ```

  Change `0.3` to make the roof thicker or thinner. The built-in `cobblemon:cave` terrain preset works like this.
