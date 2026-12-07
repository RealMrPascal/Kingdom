# Catch rate modifiers

The `modifier` object of a [Poké Ball definition](index.md) controls how much
that ball boosts the catch rate. Its `variant` field selects the implementation;
variant names are case-insensitive. The registered variants are `simple`,
`guaranteed`, `expression`, `bst`, `property`, and `labels`.

## How modifiers are applied

When a ball is thrown:

1. A `guaranteed` modifier skips the capture calculation entirely and succeeds
   (subject to other capture rules).
2. For all other modifiers, `isValid` is checked. If it fails, the ball's bonus
   is `1.0`, so the ball has no effect on the catch rate.
3. Otherwise the modifier's `value` (or the result of its MoLang `query`) is
   used as the ball bonus. All JSON-configurable variants use `MULTIPLY`
   behavior, so the value multiplies the catch rate calculated from the
   Pokémon's species catch rate, current HP, status, level, and battle state.

For example, `simple` with `value: 2.0` doubles the effective catch rate, while
an `expression` returning `1.0` leaves it unchanged.

## Variants

### `simple`

A constant multiplier. Used by most built-in balls.

```json
"modifier": {
  "variant": "simple",
  "value": 2.0
}
```

| Field | Type | Description |
| --- | --- | --- |
| `value` | float | Simple float. Provides constant result |

`value` is always valid and is always used.

### `guaranteed`

Always succeeds, without a catch calculation. Used by `master_ball` and
`ancient_origin_ball`. It has no extra fields:

```json
"modifier": {
  "variant": "guaranteed"
}
```

Marks catch rate as guaranteed and makes the ball catch the mon in 100% of occurrences. 

### `expression`

Evaluates a MoLang expression and uses the result as the multiplier.

```json
"modifier": {
  "variant": "expression",
  "query": "q.pokemon.base_stats.spe >= 100 ? 4.0 : 1.0"
}
```

| Field | Type | Description |
| --- | --- | --- |
| `query` | string or string array | Can be a molang expression like `q.pokemon.in_battle` or resource location like `cobblemon:poke_ball` which will be resolved to molang script in `data/<namespace>/molang/<something>.molang`or a list of expressions |
