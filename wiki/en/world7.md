# World generation, skylight and section data
[简体中文](../zh-CN/world7.md) · [English](../en/world7.md)

**Scope**　W03 / W04 / W06 are conditional paths excluded from the 51. See the [catalog](directions.md) for caller and input limitations.

These algorithms belong to the `world` group of [Core](core.md). Matching classes load on demand with normal random ticks, fluid updates and chunk requests. Check `/pulse core`. To exclude this group for testing, put `-Dpulseguard.core.disable=world` before `-jar` and restart. Exclusions retain whole original classes, so palette re-encoding in the shared `PalettedContainer` class also stays original.

## Biomes and climate

### W01  Reuse coordinate prefixes for eight corners

`BiomeManager.getBiome` compares perturbed distances to eight quart-grid corners. Split by X into two groups, then by Y into four groups. The two Z candidates in each group can share the first two steps. Calls to the original stepping function fall from 64 to 54 per lookup, with two X prefixes, four XY prefixes and six remaining steps for each corner. No seed or result survives the call.

All eight candidates are still compared in order. The server computes each jitter using `getFiddle`. The squared distance keeps Z, Y, X addition order and ties favor the first candidate. The earlier position-based entry point and the newer integer entry point were tested separately. An earlier experiment rejecting distant corners added branches and ran slower on the test machine. The released implementation uses prefix reuse.

### W02  Fixed seven-axis climate distance

`Climate.RTree.Node.distance` evaluates one candidate against climate coordinates. Unroll the seven iterations, evaluate axis distances in order and add their squares. This retains each build's version of `Climate.Parameter.distance`, its endpoint semantics, explicit array checks where present and long overflow behavior. The tree, candidate order and custom distance metric entry points remain intact. A JVM that already unrolls this loop may see little change.

## Skylight columns

### W03  Fill equal heights a word at a time

`ChunkSkyLightSources.fill` constructs a repeated 64-bit pattern for a uniform height. At nine bits per height, a word holds seven entries. A section covering 256 columns needs 36 full words and one tail. All padding and unused tail bits remain intact. This requires the exact `SimpleBitStorage` class and a value representable by its bit width.

### W04  Reduce the maximum directly from skylight storage

`getHighestLowestSourceY` scans packed words without computing the word index for each cell. A zero word is handled in one step. Reaching the maximum permitted by the width ends the scan. Only valid lanes count and the original server helper handles the lower-bound sentinel. Custom storage keeps individual reads and writes. Servers with alternative lighting paths may rarely call these methods.

## Section writes and counting

### W05  Preserve counters when writing back the same state

`LevelChunkSection.setBlockState` completes the palette write, locking and necessary resizing first. If the old and new values are the same non-null object, avoid decrementing and incrementing the same nonempty, random tick and fluid counters. This requires an original callback that already returns immediately for identical inputs. Changed states retain every callback including special collision and random tick list maintenance.

### W06  Local histogram for small palettes

For 4,096 entries of up to eight bits in standard storage, `PalettedContainer.count` records frequencies and the order in which IDs first appeared. Add each distinct ID to the original map once, then use the original map iteration and callback. Alternating two IDs takes two hash-map updates instead of 4,096. The two scratch arrays use at most 1,280 bytes of payload. Wider storage, smaller containers, third-party storage and single-value fast paths keep their original algorithms.

This operation counts occurrences. [Section re-encoding](networkio.md) translates IDs between palettes. Their input conditions and outputs differ.

## Fluids and block properties

### W07  Track nearby drainage holes during a spread operation

`FlowingFluid.SpreadContext.isHole` stores unknown, false and true states for a horizontal 5 × 5 neighborhood in 50 bits of one long. First access calls the original calculation. A hit avoids constructing a capturing callback and probing a hash map. Farther positions keep the original cache. Keys come from the server's own relative coordinate function. Results expire with the spread context and never carry over to another tick. Each context adds one long and retains its original map for distant coordinates.

### W08  Use a property's internal index to find the next value

For standard integer and enum properties, `StateHolder.cycle` reads the internal index and verifies the current value at that index before selecting the next list entry, wrapping at the end. This avoids searching from the beginning. Booleans, custom properties and mismatched indices keep list lookup. Age and direction follow the server's value order and continue through `setValue`.

## Structure generation and queries

### W09  Point membership in immutable piece lists

`PiecesContainer.isInsidePiece` operates on a list fixed with `List.copyOf` at construction. Indexed access avoids creating a list iterator per query. Each test reads the current box and stops at the first hit. Moving a structure cannot leave a cached box behind.

### W10  Merge structure boxes in one pass

`calculateBoundingBox` copies the first box and expands the fresh result one piece at a time, avoiding stream construction, mapping and collection. Input boxes stay unchanged. When the first box is a subclass, the original aggregation entry point copies it to avoid relying on overridden coordinate accessors. Older containers that can be empty retain the original empty-list behavior.

### W11  Return existing template classifications immediately

Template `StructureTemplate.Palette.blocks` checks for an existing block classification. A hit returns the same list object and avoids creating the mapping callback. A miss retains atomic `computeIfAbsent` on the original concurrent map. Cold requests pay one extra lookup. Repeated templates and jigsaw lookups are more promising workloads.

## Heightmap generation

### W12  Track unfinished heightmaps with a per-column mask

This targets the checked builds from 26.3 onward in `Heightmap.primeHeightmaps`. For an `EnumSet` of 1–31 entries, create a heightmap array once in enum order. Each column uses integer bits for unfinished maps. Visit predicates from the lowest set bit, clearing a bit on a hit. This saves per-column list copying, removal and shifting. The final hit finishes the column. Older builds initialize and traverse maps differently and keep their original function. Empty sets and other set implementations also stay on the original path.

## Research and verification

- [C2ME's corner accuracy check](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/src/jmh/java/natives/accuracy/BiomeAccessAccuracy.java) demonstrates coordinate-by-coordinate comparison. The replacement in [C2ME's access layer](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-opts-natives-math/src/main/java/com/ishland/c2me/opts/natives_math/mixin/MixinBiomeAccess.java) is commented out in this revision. [Leaf's archived patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0063-Moonrise-Optimise-BiomeManager-getFiddle.patch) examines one jitter calculation. W01 reuses intermediate work shared by several candidates.
- [Moonrise block counting](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/block_counting/BitStorageMixin.java) also needs the coordinates of randomly ticking blocks. W06 changes the frequency-only operation and leaves Moonrise's coordinate collection intact. [Lithium heightmap updates](https://github.com/CaffeineMC/lithium/blob/fbfec7183add28abc45f90f8a28e3685ca8c72ec/common/src/main/java/net/caffeinemc/mods/lithium/common/world/chunk/heightmap/CombinedHeightmapUpdate.java) narrow the set of maps still requiring work. W12 applies to bulk initialization and retains the original predicate order.

| Checks | Records per endpoint | Scope |
|---|---|---|
| W01, W02 | 80,000 coordinates and 10,000 climate distances | Proxy sampler logs the selected coordinate. A fixed climate node receives varied inputs |
| W03, W04 | 1,800 packed arrays and 3,600 maxima | Nine world heights, random high bits and tails |
| W05, W06 | 16,384 section writes and 891 count callbacks | Previous state, random tick flags and callback order |
| W07, W08 | 2,250 hole checks and 256 property combinations | Water and lava, in-memory neighbor read counts, crop age and chest orientation |
| W09–W11 | 4,000 points, 20 boxes and 80 cache hits | Mineshaft rooms and repeated access to an empty template |
| W12 | 47 heightmaps | Single-section in-memory prototype chunk. The older endpoint keeps its original method |

The source package includes `verify/ProbeWorld.java`. This probe uses actual Paper classes and in-memory fixtures. For both 1.21.11 #133 and 26.4.1 #90, all twelve ordered digests matched within the same build before and after applying this group. Follow the [build guide](build.md) for the matching implementation and dependencies. Run `ProbeWorld` in independent JVMs and compare the `RESULT` lines. The probe initializes registries without starting the server main program. On a staging server, compare terrain, biome locations, structure boundaries, crops and fluid mechanisms with the same seed. Measure chunk generation time and allocation rate.
