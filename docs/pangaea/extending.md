# Extending Pangaea (mod developers)

## Where things are

| What | Where |
|---|---|
| Loading pipeline (paths, load hooks, `/reload`) | `api/pangaea/Pangaea.kt` |
| Loaded biomes, registration, `placements()` | `CobblemonBiomes` |
| Preset key registry | `CobblemonBiomePresets` |
| Worldgen modifier type registry | `CobblemonWorldgenModifiers` |
| Public types: `CobblemonBiome`, `BiomePlacement` | `api/pangaea/biome/` |
| Public types: `WorldgenModifier`, `ModifierEntry`, `ModifierContext`, `BiomeModifiers` | `api/pangaea/modifier/` |
| Public types: `PresetSection`, `PresetMerger` | `api/pangaea/preset/` |
| Base class for code-built density functions | `api/pangaea/density/PangaeaDensityFunction` |
| Template and preset resolution, built-in mergers | `world/pangaea/preset/` |
| Built-in modifiers (`terrain`, `fluid`) | `world/pangaea/modifier/` |
| Built-in density functions, climate mask | `world/pangaea/density/` |
| Biome selection against vanilla | `world/pangaea/BiomeSelector` |
| Mixins (registry loading, biome source, aquifers) | `mixin/pangaea/` |
| Debug biome border renderer | `client/render/debug/BiomeBorderRenderer` |

All packages are under `com.cobblemon.mod.common`. Register your own types during mod init, before worlds load.

## A new worldgen modifier type

```kotlin
data class SnowCapModifier(val height: Int) : WorldgenModifier {
    override fun codec() = CODEC

    override fun apply(context: ModifierContext) {
        val weight = context.weight() // 0..1, how deep inside the biome's climate area
        context.reshapeDensity { base -> MyDensityFunction(base, weight, height) }
    }

    companion object {
        val CODEC: MapCodec<SnowCapModifier> = RecordCodecBuilder.mapCodec { it.group(
            Codec.INT.fieldOf("height").forGetter(SnowCapModifier::height)
        ).apply(it, ::SnowCapModifier) }
    }
}

CobblemonWorldgenModifiers.register(ResourceLocation.fromNamespaceAndPath("mymod", "snow_cap"), SnowCapModifier.CODEC)
```

Datapacks can then write `{ "type": "mymod:snow_cap", "height": 180 }` in `terrain`, in terrain presets and in
`worldgen_modifier` files; `noise_settings` and `blend` are handled for you.

`ModifierContext` gives you the source file id, the target biome, its `ClimateMask`, the `NoiseGeneratorSettings`,
`router` (read/write), `weight()`, `reshapeDensity { }` and `getter(Registries.X)` for registry lookups.

## A new density function

- **Built in code by a modifier:** extend `PangaeaDensityFunction` and implement `compute`, `mapAll`
  (rebuild yourself with every child passed through the visitor, so noises get wired), `minValue` and `maxValue`.
  See `world/pangaea/density/TerrainFunction`.
- **Usable from datapacks:** register a vanilla density function type in `BuiltInRegistries.DENSITY_FUNCTION_TYPE`
  (the same way as `CobblemonPlacementModifierTypes`). It then works in `worldgen/density_function` files and
  in a terrain entry's `shape`.

## A new preset key

```kotlin
CobblemonBiomePresets.register(PresetSection(
    key = "music_tracks",   // key in the biome JSON
    folder = "music",       // data/<ns>/pangaea/preset/music/
    target = "effects",     // where the merged value goes (null = biome root)
    merger = PresetMergers.OBJECT,
))
```

Built-in mergers (`PresetMergers`): `OBJECT` (keys override), `LIST` (append), `MAP_OF_LISTS` (append per key,
no duplicates), `FEATURES` (per generation step), `PLACEMENTS` (parameter boxes). Implement `PresetMerger`
for anything else. Set `listValued = true` when the key's own format is a list, so an inline list stays one value.
Keys apply in registration order, so later keys override earlier ones on the same target.

The merged value must still be something the biome codec (or your own code reading the biome JSON) understands.
