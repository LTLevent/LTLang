# WorldModificationAPI

Block-level world editing with batching, task control and undo/redo (LTLang 3.1.0).

«Platform: Paper
API Type: Global functions and objects
Source: `bridge/WorldModificationApi.kt`, `bridge/EditEngine.kt`, `bridge/EditShapes.kt`»

## 1. Execution model

All block reads and writes happen on the server main thread. `async = true` means "split into tick batches", not "another thread". Operations over more than 32,768 positions are always batched; check `completed` / `success` or use `onComplete` before relying on the result.

## 2. Fill

```
var r = fill(world, 0, 50, 0, 20, 60, 20, "STONE", mode = "HOLLOW", physics = false)
fill(world, 0, 50, 0, 20, 60, 20, {"STONE": 50, "DIRT": 30}, "NOISE", noiseScale = 0.05, seed = 42)
fill(world, 0, 0, 0, 20, 20, 20, "AIR", filter = ["STONE", "DIRT"])
```

Modes: REPLACE, OUTLINE, HOLLOW, RANDOM, CHECKERBOARD, NOISE, LAYERED, GRADIENT, PYRAMID, INVERTED_PYRAMID, DIAMOND, SPIRAL, RING, WALL, FLOOR, CEILING.

Also: `setBlocks(world, positions, block)`, `countBlocks(world, x1, y1, z1, x2, y2, z2, filter)` (max 1,000,000), `perlinNoise(x, y, z, seed)`.

## 3. Shapes

The last argument is a block, list or weighted map.

`sphere`, `hollowSphere`, `dome` (world, x, y, z, radius) · `ellipsoid` (world, x, y, z, rx, ry, rz) · `cylinder`, `hollowCylinder`, `cone` (world, x, y, z, radius, height) · `pyramid` (world, x, y, z, halfWidth, height) · `torus` (world, x, y, z, radius, tubeRadius) · `disk` (world, x, y, z, radius) · `ring` (world, x, y, z, radius, thickness) · `cuboid`, `rectangle` (world, x1, y1, z1, x2, y2, z2) · `triangle` (world, p1, p2, p3) · `polygon` (world, points; triangle fan, so convex or star-shaped from the first point) · `star` (world, x, y, z, radius, points) · `helix` (world, x, y, z, radius, height, turns) · `wave` (world, x, y, z, width, length, amplitude, frequency) · `stairs` (world, x, y, z, width, height, depth)

With `hollow = true` the interior is set to air.

## 4. Options

Named arguments, or a trailing map (needed for `createFillTask`).

`mode`, `blocks` (fill only), `replace`, `includeBlocks`, `ignoreBlocks`, `filter`, `filterMode`, `mask`, `ignoreAir` (do not place air), `keepAir` (leave existing air), `physics`, `maxBlocks` (positions processed), `batchSize`, `delay`, `ticksPerBatch`, `progressInterval`, `async`, `seed`, `rotation` (multiple of 90, around the Y axis), `offset`, `center`, `hollow`, `thickness`, `noiseScale`, `threshold`, `respectWorldBorder`, `loadChunks`, `ignoreUnloadedChunks`, `preserveContainers`, `dryRun`, `onProgress`, `onComplete`, `onCancel`, `onError`.

Callbacks are a function name or a one-parameter lambda receiving the task.

## 5. Filters and masks

`createFilter()`: `include`, `exclude`, `add`, `remove`, `clear`, `setMode`, `match(block)`. Modes: WHITELIST, BLACKLIST, AIR_ONLY, NON_AIR, SOLID_ONLY, LIQUID_ONLY, TRANSPARENT (non-occluding), PASSABLE, NATURAL (built-in list), ORES, CUSTOM.

`createMask()`: `add(blockOrListOrFilter)`, `remove`, `and`, `or`, `not`, `match(block)`. `and`/`or`/`not` return new masks.

## 6. Result and tasks

Every edit returns one object that is both result and task.

Properties: `success`, `cancelled`, `completed`, `changedBlocks`, `skippedBlocks`, `failedBlocks`, `totalBlocks`, `processedBlocks`, `elapsedTime` (ms), `estimatedTime` (ms), `taskId`, `error`, `warnings`.

Methods: `start`, `pause`, `resume`, `cancel`, `isRunning`, `isPaused`, `isCompleted`, `getProgress`, `getProcessedBlocks`, `getRemainingBlocks`, `getTotalBlocks`, `getElapsedTime`, `getEstimatedTime`, `getId`.

Functions: `createFillTask(world, [x1,y1,z1,x2,y2,z2], block, options)`, `getFillTask(id)`, `getFillProgress(id)` (`percentage`, `processed`, `total`, `remaining`, `state`), `pauseFill`, `resumeFill`, `cancelFill`.

## 7. Builder

```
var op = createFill(world)
op.setRegion(0, 50, 0, 40, 60, 40).setBlocks({"STONE": 50, "ANDESITE": 20}).setMode("RANDOM").setAsync(true)
var result = op.execute()
```

Methods: `setRegion`, `setBlock`, `setBlocks`, `setMode`, `setFilter`, `setMask`, `setReplace`, `setPhysics`, `setBatchSize`, `setMaxBlocks`, `setSeed`, `setRotation`, `setOffset`, `setAsync`, `setDryRun`, `validate`, `preview`, `execute`, `reset`.

## 8. Undo and redo

`undo(world, amount)`, `redo(world, amount)`, `clearHistory(world)`. In memory only: 20 operations per world, 200,000 changed blocks per operation, 1,000,000 per world. Larger operations cannot be undone and carry a warning. History keeps block data and container contents, not sign text or other tile-entity state. Cancelling an undo leaves it partly applied.

## 9. Regions

`createRegion(world, x1, y1, z1, x2, y2, z2)`, `getRegion(world, loc1, loc2)`. Methods: `getSize`, `getVolume`, `getCenter`, `getMinimum`, `getMaximum`, `contains`, `expand`, `contract`, `shift`, `intersects`, `intersection`, `union` (bounding box), `subtract` (list of up to six regions), `getBlocks` (max 32,768), `getChunks`, `getHighestBlocks` (max 4,096 columns). Regions are immutable: keep the returned value.

## 10. Clipboard and region operations

`createClipboard(region)`, `copyRegion(world, x1, y1, z1, x2, y2, z2)`. Methods: `copy`, `paste(world, x, y, z, options)`, `rotate` (around Y), `flip`, `move`, `replace`, `clear`, `save`, `load`, `getBlockCount`, `getSize`. Files live in the plugin folder under `clipboards/` and do not store container contents.

`pasteRegion(world, clipboard, x, y, z)`, `cloneRegion(world, region, [x, y, z])`, `moveRegion(world, x1, y1, z1, x2, y2, z2, dx, dy, dz)`, `swapRegions(world, a, b)` (same size, no overlap).

## 11. Transforms

`rotateRegion(world, region, degrees, "Y")` (pivots on the minimum corner), `flipRegion(world, region, axis)`, `mirrorRegion(world, region, axis)` (mirrored copy next to the region), `scaleRegion(world, region, factor)` (0.1 to 8, nearest block, does not keep container items), `transformBlockData(dataString, degrees, mirrorAxisOrNull)`.

Copy, move and transform read at most 200,000 blocks, in one tick. Writing is batched above 32,768 blocks, with physics off by default.

## 12. Random and noise

`randomFill(world, region, blocks, seed = 1)`, `noiseFill(world, region, blocks, scale)`, `randomBlock(blocks, seed)`, `randomPosition(region, seed)`, `perlinNoise`, `simplexNoise`, `cellularNoise` (x, y, z, seed), `fractalNoise(x, y, z, octaves, persistence, lacunarity, seed)`.

## 13. Blocks and biomes

`updateBlock(block, physics)`, `getBlockNeighbors(block, diagonal)`, `getGroundLevel(world, x, z)` (ocean floor height map), `getSurfaceBlocks(world, region)`, `setBiome(world, region, biome)`, `replaceBiome(world, region, target, replacement)`. Biomes are stored per 4x4x4 cell, and biome edits are not part of undo history.

## 14. Edit sessions

```
var s = createEditSession(world)
s.begin()
fill(world, 0, 60, 0, 10, 65, 10, "STONE", session = s)
s.commit()
s.undo()
```

Methods: `begin`, `commit`, `rollback`, `undo`, `redo`, `getChanges`, `getChangedBlocks`, `saveHistory(file)` (text log in the plugin folder under `history/`). Only edits given `session = s` belong to the session. Wait for batched edits to finish before `commit`.

The `priority` option (default 0) makes lower-priority batched tasks wait while a higher one runs.

## 15. Not available

- Already in LTLang, so no alias: `clear`, `replace`, `line`, and block helpers that exist as block or world methods (for example `getBlockAt`, `getHighestBlockAt`, `getType`, `isSolid`, `getDrops`, `breakNaturally`, `getRelative`, `getBiome`).
- Same operation as another function: `translateRegion` (`moveRegion`), `randomizeRegion` (`randomFill` with `seed`), `getAdjacentBlocks` (`getBlockNeighbors` with `false`), `applyPhysics` (`physics`), `getTerrainHeight` (highest block).
- Rotation around X or Z: Bukkit cannot rotate BlockData on those axes.
- `updateLighting`, `notifyPlayers` and `preserveEntities` options: Bukkit offers no switch for the first two, and block edits do not remove entities.
- History limits are fixed and saved history files cannot be loaded back.
