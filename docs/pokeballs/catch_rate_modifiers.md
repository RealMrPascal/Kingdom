# Catch rate modifiers

The `modifier` object of a [Poke Ball definition](index.md) controls how much
that ball boosts the catch rate. Its `variant` field selects the implementation
## Variants

### `simple`

A constant multiplier - applies provided value to ball.

```json
"modifier": {
  "variant": "simple",
  "value": 2.0
}
```

| Field | Type | Description |
| --- | --- | --- |
| `value` | float | Simple float. Provides constant result which overrides catchrate entirely with provided value |

`value` is always valid and is always used.

### `guaranteed`

Always succeeds, without a catch calculation

```json
"modifier": {
  "variant": "guaranteed"
}
```

### `expression`

Evaluates a molang expression and uses the result as the multiplier.

```json
"modifier": {
  "variant": "expression",
  "query": "q.pokemon.base_stats.spe >= 100 ? 4.0 : 1.0"
}
```

| Field | Type | Description |
| --- | --- | --- |
| `query` | string or string array | Can be a molang expression like `q.pokemon.in_battle` or resource location like `cobblemon:poke_ball` which will be resolved to molang script in `data/<namespace>/molang/<something>.molang`or a list of expressions |
