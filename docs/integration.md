# Reading UltraTerraForged's terrain from another mod

For mods written against ReTerraForged, or that read the terrain without generating chunks. Everything is under
`com.pandaismyname1.ultraterraforged.world.worldgen` unless noted.

## Getting the terrain

1. A world's `RandomState` implements `UTFRandomState`. Call `initialize(RegistryAccess)`, then `generatorContext()`;
   it returns null when the dimension isn't UltraTerraForged's.
2. `GeneratorContext.lookup` is a `WorldLookup`:
   - `getHeightmap()` returns the heightmap of the calling thread, as ReTerraForged's did. Heightmaps keep caches, so
     every thread has its own: call it on the thread that uses it, and don't hand the result to another.
   - `apply(cell, x, z)` fills a `Cell` with the terrain at a column.
3. `GeneratorContext.cache.provideAtChunk(chunkX, chunkZ)` returns the tile with a chunk's finished terrain, after
   erosion and smoothing; `lookup(x, z)` on it returns the cell of a column.

The preset registry is `ultraterraforged:worldgen/preset`.

## What replaces ReTerraForged's parts

| ReTerraForged | UltraTerraForged |
| --- | --- |
| `WorldLookup.getHeightmap()` | the same |
| `densityfunction.tile.filter.Filterable` | gone, with nothing in its place. `tile.Tile` has the same methods (`getBlockX`, `getBlockZ`, `getBlockSize`, `getBacking`, `getCellRaw`), and tiles from `GeneratorContext.cache` are already filtered, so there are no filters to run. |

## Density functions without a context

UltraTerraForged's density functions read the terrain through a `GeneratorContext`. Evaluated without one, as on a
`RandomState` that was never initialized, they read empty terrain and don't throw: dimensions with the overworld's
biomes but not UltraTerraForged's terrain need that. Check that `generatorContext()` isn't null before relying on them.
