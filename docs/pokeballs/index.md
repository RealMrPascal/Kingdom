# Poke Ball definitions

Poké Balls are data-driven. Every ball is described by a JSON file in
`data/cobblemon/pokeballs/` (or `<namespace>/pokeballs/` in any datapack). The
file name determines the ID: `poke_ball.json` in `cobblemon` folder registers `cobblemon:poke_ball`.
Only the file name matters - balls in subfolders are registered by their file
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

### Definition fields

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `model_2d` | resource location | yes | 2D item model used in interfaces. Models must be placed in `assets/cobblemon/textures/poke_balls/`. |
| `model_3d` | resource location | yes | 3D item model used in world, with exception of thrown state, in that case it uses geo. Models must be placed in `assets/cobblemon/models/item/poke_ball/`. |
| `water_drag` | float | yes | How much water slows a thrown ball. |
| `throw_power` | float | yes | Multiplier applied to the throw velocity. |
| `modifier` | object | yes | Catch-rate modifier; see [Catch rate modifiers WIP](./catch_rate_modifiers.md). |
| `ancient` | boolean | no | Defaults to `false`. Primarily used by ancient balls for now, to play special hop anims.|
| `beam_color` | string | no | Defaults to `#ff0000`, the red color. Color of the capture beam. Expects hex in `#aabbcc00` format.  |
| `item_properties` | object | no | Optional item properties: `fireResistant` (boolean, default `false`) and `rarity` (Minecraft rarity name, default `COMMON`). |
| `effects` | array | no | Capture effects applied after a successful catch. All built-in definitions currently declare an empty array; see [Effects](effects.md). Note that the current JSON adapter does not read this list and it is not synced to clients, so data-loaded balls have no capture effects yet. |


### Modifier variants

`variant` selects the appropriate variant for the modifier. We have a few for now, and mod developers can register more :) 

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

## NOTE: Expression exposes these molang variables for you to peruse:

Available query values include:
* `q.pokemon` - pokemon object
* `q.thrower` - actor who thrown the ball
* `q.world` - current dimension the entity is in
* `q.biome` - current biome the entity is in
* `q.battle` - in case if pokemon we try to catch is in battle 
* `q.same_gender_in_party` - handle for love ball - checks if party has the same gender as battler opposite
* `q.same_species_in_party` - handle for love ball - checks if party has the same species as battler opposite
