# Poké Ball definitions

Poké Balls are data-driven. Every ball is described by a JSON file in
`data/cobblemon/pokeballs/` (or `<namespace>/pokeballs/` in any datapack). The
file name determines the ID: `poke_ball.json` in `cobblemon` folder registers `cobblemon:poke_ball`.
Only the file name matters — balls in subfolders are registered by their file
name, and a datapack file with the same name as a built-in file overrides it.
All fields must be present in each definition (except
the optional ones listed below). Unknown IDs resolve to strange ball.

## File format

```json
{
  "model_2d": "cobblemon:poke_ball/poke_ball",
  "model_3d": "cobblemon:item/poke_ball/poke_ball_model",
  "water_drag": 0.8,
  "throw_power": 1.25,
  "ancient": true,
  "modifier": {
    "variant": "simple",
    "value": 1.0
  },
  "effects": []
}
```

### Top-level fields

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `model_2d` | resource location | yes | 2D item model used in interfaces. Models must be placed in `assets/cobblemon/textures/poke_balls/`. |
| `model_3d` | resource location | yes | 3D item model used in world, with exception of thrown state, in that case it uses geo. Models must be placed in `assets/cobblemon/models/item/poke_ball/`. |
| `water_drag` | float | yes | How much water slows a thrown ball. |
| `throw_power` | float | yes | Multiplier applied to the throw velocity. |
| `modifier` | object | yes | Catch-rate modifier; see [Catch rate modifiers WIP](./catch_rate_modifiers.md). |
| `ancient` | boolean | no | Defaults to `false`. Primarily used by ancient balls for now, to play special hop anims.|
| `beam_color` | string | no | Defaults to red. Color of the capture beam. Expects hex  |
| `item_properties` | object | no | Optional item properties: `fireResistant` (boolean, default `false`) and `rarity` (Minecraft rarity name, default `COMMON`). |
| `effects` | array | no | Capture effects applied after a successful catch. All built-in definitions currently declare an empty array; see [Effects](effects.md). Note that the current JSON adapter does not read this list and it is not synced to clients, so data-loaded balls have no capture effects yet. |

The `name` field is not used — the ID comes from the file name. There is no
item-ID field either: the matching item is looked up by the ball's ID when the
registry is reloaded.

### Modifier variants

`modifier.variant` selects the catch-rate formula. The adapter recognizes these
variants (names are case-insensitive and should be always in lowercase):

| Variant | Fields | Effect |
| --- | --- | --- |
| `simple` | `value` float| Multiplies the catch rate by a provided value |
| `guaranteed` | none | Always succeeds. Internally sets modifier to 255 |
| `expression` | `query` string, or resource location or array of expressions | Evaluates provided strings. in case if it resolves to molang script with resource location, resolves it, ommitting subfolders |

### Expression queries

`query` may be either an inline MoLang expression or the resource location of a molang script
in `data/cobblemon/molang/`. the subfolder part of the path is
omitted:

```json
"modifier": {
  "variant": "expression",
  "query": "q.pokemon.base_stats.spe >= 100 ? 4.0 : 1.0"
}
```

```json
"modifier": {
  "variant": "expression",
  "query": "cobblemon:level_ball"
}
```

The second example looks for molang script in `data/cobblemon/molang`.

Available query values include:
* `q.pokemon`
* `q.thrower`
* `q.world`
* `q.biome`
* `q.battle`
* `q.same_gender_in_party`
* `q.same_species_in_party`
