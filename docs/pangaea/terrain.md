# Terrain

Terrain entries change world generation inside a biome's climate boxes: they reshape the ground or fill
basins with a fluid. The change is strongest deep inside the boxes and fades out towards their edges, so
the terrain follows where the biome generates.

## Where to put them

**In the biome** (most common), under `terrain`:

```json
"terrain": [
  "mypack:plateau",
  { "type": "cobblemon:fluid", "level": 62 }
]
```

**In a separate file** `data/<namespace>/pangaea/worldgen_modifier/<name>.json`, to change a biome you don't
own (for example another pack's) or keep terrain apart from the biome:

```json
{
  "biome": "otherpack:marsh",
  "modifiers": ["mypack:plateau", { "type": "cobblemon:terrain", "mode": "lower", "height": 54 }]
}
```

`modifiers` accepts the same preset ids and inline entries as `terrain`. Both only affect biomes that have
`parameters`.

## Common fields

Every entry has a `type` plus:

| Field | Default | Meaning |
|---|---|---|
| `noise_settings` | `minecraft:overworld` | noise settings (dimension terrain) to change |
| `blend` | `0.05` | 0 … 2 climate units over which the change fades in at the biome edge; `0` = hard cliff |

## `cobblemon:terrain`

Pushes the terrain towards a target shape.

| Field | Required | Meaning |
|---|---|---|
| `mode` | yes | `raise`: only add ground up to the target · `lower`: only carve down to the target · `set`: replace with the target |
| `height` | one of `height` / `shape` | target surface Y |
| `roughness` | no (`0`) | with `height`: how many blocks the surface varies up and down |
| `shape` | one of `height` / `shape` | any density function: inline, or the id of a `worldgen/density_function` file. Positive = solid |

```json
{ "type": "cobblemon:terrain", "mode": "raise", "height": 80, "roughness": 4 }
```

```json
{ "type": "cobblemon:terrain", "mode": "raise", "shape": "mypack:mesa_shape" }
```

```json
{
  "type": "cobblemon:terrain", "mode": "lower",
  "shape": { "type": "minecraft:y_clamped_gradient", "from_y": 0, "to_y": 128, "from_value": 1.5, "to_value": -1.5 }
}
```

`shape` lets you use every vanilla density function type (and any a mod registers), so terraces, mesas,
spikes and ridges are all possible. As a rule of thumb a value around `0` is the surface; values change by
about `0.05` per block with `height`.

## `cobblemon:fluid`

Fills air below `level` with a fluid, where generation would otherwise leave air. Combine it with a
`lower` terrain entry for lakes.

| Field | Default | Meaning |
|---|---|---|
| `block` | `minecraft:water` | the fluid block |
| `level` | required | fluid surface Y (the fluid fills up to `level - 1`) |

```json
{ "type": "cobblemon:fluid", "block": "minecraft:lava", "level": 40 }
```

## Tips

- Several entries stack in order: a `raise` and a `lower` can carve a lake into a plateau.
- Changes apply when the world loads. Restart the world after editing them; `/reload` is not enough.
- Terrain changes affect the whole climate area, including any vanilla biome sharing the edge. Keep `blend`
  small if neighbours shouldn't be pulled up or down.
