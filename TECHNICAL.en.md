# PulseGuard 7.1.0 · Technical handbook

[简体中文](TECHNICAL.md) · [English](TECHNICAL.en.md)　/　[Wiki HTML](Wiki.html#en/core) · [Wiki Markdown](wiki/en/core.md)

[Paper performance toolkit](README.en.md) · [Command and settings reference](REFERENCE.en.md) · [Operator handbook](OPERATIONS.en.md) · [200 compute operations](COMPUTE.en.md) · [Release notes](CHANGELOG.en.md)

<a id="pg-toc"></a>

## Contents

1. [Core internals](#pg-core)
2. [Entities, paths, voxels and transfers](#pg-mob7)
3. [World generation, skylight and section data](#pg-world7)
4. [Chunk tracking, networking and NBT](#pg-network7)
5. [Spatial scans, scheduled ticks and common algorithms](#pg-foundation7)
6. [Entity decisions and path reconstruction](#pg-brainpaths)
7. [Collisions, rays and nearest points](#pg-collision)
8. [Hoppers and redstone dust](#pg-hopperwire)
9. [Chunk data and packet encoding](#pg-networkio)
10. [Core transformations by method](#pg-sites)
11. [Compatibility and verification](#pg-compatibility)
12. [Performance experiments](#pg-performance)
13. [Server optimization research and trade-offs](#pg-research)
14. [Build and verification](#pg-build)

<a id="pg-core"></a>

## Core internals

Core is an optional startup component. It uses the [JVM class transformation API](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html) to modify selected class bytes in memory at first load. Paper files, saves and game assets stay intact. Test on a staging copy with your normal plugin set.

Four groups are new in 7.0. Check the [catalog](wiki/en/directions.md) when isolating a subsystem. Earlier item sensing belongs to `ai`, full neighbor ranking to `mob`. Use `-Dpulseguard.core.disable=ai,mob` to isolate both. Earlier integer encoding uses `packet`, new tracking differences use `network`. The groups are independent.

### Install and roll back

1. Stop the server. Place `PulseGuard-Core-7.0.0.jar` next to the Paper JAR in the server root. Keep the plugin in `plugins/`.
2. Add the agent argument before `-jar` in the existing Java command. Keep the existing memory, GC and launch options. Replace `paper.jar` with the server file name.
3. Look for `[PulseGuard Core 7.0.0]` in the startup log and run `/pulse core` in game. If your host restricts JVM arguments, use the plugin alone.
4. To roll back, stop Paper, remove the `-javaagent` option and restart. Remove the option before moving the file or the JVM may fail to start. Reloading the plugin cannot undo class changes.

~~~sh
java -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

### Exclude a group at startup

With Core installed, all matching groups participate by default. Keep a single `settings.yml`. For an isolation run, change the JVM arguments and replay the same machine and inputs. This example excludes hoppers and redstone.

~~~sh
java -Dpulseguard.core.disable=hopper,wire -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| Group | Use when checking |
|---|---|
| `ai` | [Item targets and activity requirements](#pg-brainpaths) |
| `path` | [Path node order and reachability](#pg-brainpaths) |
| `collision` | [Rays, sweeps and nearest points](#pg-collision) |
| `hopper` | [Slot classification and receivers](#pg-hopperwire) |
| `wire` | [Conduction and dust connections](#pg-hopperwire) |
| `chunk` | [Section unpacking and palette translation](#pg-networkio). Plugin pregeneration remains available |
| `packet` | [Variable-length numbers and fixed bitsets](#pg-networkio). Offline compression settings remain unchanged |
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](#pg-mob7) |
| `world` | [Terrain, sky light, sections, fluids and structures](#pg-world7) |
| `network` | [Tracking, packets, NBT and identifiers](#pg-network7), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](#pg-foundation7) |

Use comma-separated, case-insensitive names. Each matching class stays entirely original, including other transformations in that class. This avoids emitting an unchecked combination. `/pulse core` distinguishes opt-outs from mismatched fingerprints. Unknown names prevent Core registration for that startup. The plugin works independently. Remove the property and restart to restore the groups. `/pulse reload` cannot change loaded classes.

### Shared transformations and their limits

| Kind | Work in the original call | What still runs |
|---|---|---|
| `enum` | A fresh array from each `values()` | A class-local constant resolves at first use. The loop body keeps its original order |
| `plane` | Horizontal iterator creation, hasNext and next | Index the server's own direction order. Preserve continue and early exit |
| `event` | Bukkit wrappers, locations and event objects with no recipients | Read the current handler list on every call and use the original dispatch with any listener |
| `scalar` | Varargs array and potential primitive boxing for `Objects.hash` | Read all fields first, then preserve hashing order and integer overflow |
| `stream` | Construct a direct Stream pipeline for anyMatch | Iterate recognized lists with the original predicate, returning on first match. Other lists keep stream dispatch |

### Enums and horizontal neighbors

Public `Direction.values()`, `EquipmentSlot.values()` and similar calls still produce independent copies. Only reviewed read-only loops qualify. Escaping arrays and extra uses of the array slot disqualify the site. [JVM dynamic constants](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/invoke/ConstantBootstraps.html) reuse the resolved result. See [Lithium's discussion of enum allocation](https://github.com/CaffeineMC/lithium/wiki/Configuration-File/de76c83afc3440e38c1573385be69f4a64079bc3).

The horizontal pass uses [Guava Iterables.toArray](https://guava.dev/releases/33.4.8-jre/api/docs/com/google/common/collect/Iterables.html) to read `Direction.Plane.HORIZONTAL` in server order without assuming compass order. It replaces the local iterator and matching stack map entries, advancing the index before entering the body. Fluid slope, redstone, rail, scaffolding, sugar cane, vine, AI and world generation decisions remain in the original code. On 26.4.1 #90, 36 of 56 horizontal iterator calls passed all checks.

### Which events can skip construction

| Event | Trigger | Preserved behavior |
|---|---|---|
| `EntityInsideBlockEvent` | Entry logic in 23 block classes including hoppers, webs, pressure plates, bubble columns, rails and portals | Original effects, teleportation, damage and subsequent work |
| `EntityPathfindEvent` | Before path creation | Border and path algorithm |
| `PreCreatureSpawnEvent` | Natural spawn precheck | Spawn rules, cancellation and abort |
| `ExperienceOrbMergeEvent` | XP orb merge attempt | Original amounts, conditions and merge |
| `SheepRegrowWoolEvent` | Sheep regrowing wool after eating | Original regrowth |
| `EntityToggleSitEvent` | A panda sits down | Original state change. Other animal branches stay intact |

Core reads the length of `HandlerList.getRegisteredListeners()` every time. Even a single statistics listener keeps the original path active. Farm path controls, spawn telemetry and merge statistics can therefore reduce the benefit. Tools observing construction outside Bukkit's handler list may observe a difference. The pass leaves hopper transfers, redstone updates, chunk ticks, spawning rates and AI frequency intact.

### Object hashing and list queries

The whole method must match a reviewed `Objects.hash(fields…)` shape. All fields are read into locals before the fold starts at 1 and multiplies by 31 before adding each field hash. Nulls, NaNs, signed zero and overflow retain their semantics. A reference hash that mutates a later field still sees the original argument snapshot used for this computation. No hash is cached. See [site coverage](#pg-sites) and the [Java Objects reference](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Objects.html).

Golem sensing, deep sleep and enchantment slots replace just the direct `anyMatch`. The original lambda, captured slot, order and short circuit stay intact. The sleep method still uses its separate filter and count. Known lists include ArrayList, Arrays.asList, selected List.of and Guava immutable lists, and fastutil ObjectArrayList. The list must remain stable during evaluation. Other implementations retain their original Stream.

### Fingerprints, counters and troubleshooting

- Core verifies class name, input SHA-256 and output SHA-256 on first load. Unknown input or transformation error leaves the original class. There is no dynamic attachment or retransformation. A subsequent transformer can invalidate the reviewed result.
- `/pulse core` reports submitted classes with site counts and startup exclusions. Some classes may load later. Skips include same-name variants from other versions or third-party edits. These counts cannot measure invocations or time saved.
- Compare redstone order, fluid spread, protection vetoes, item counts and XP on identical fixtures. Remove the argument and restart on verification or linkage errors. See [verification](#pg-compatibility), [measurements](#pg-performance) and [troubleshooting](wiki/en/faq.md).

[Contents](#pg-toc) · [Read this page](wiki/en/core.md)

---

<a id="pg-mob7"></a>

## Entities, paths, voxels and transfers

These 13 mechanisms ship in the `mob` group of [Core](#pg-core). They require no changes to sensing, pathfinding, collision or hopper frequency. For earlier mechanisms see [sensing and reconstruction](#pg-brainpaths), [collision geometry](#pg-collision) and [hoppers and redstone](#pg-hopperwire).

### Sensing and attributes

| ID | Work changed | Constraints and cost |
|---|---|---|
| M01 | The two visible and invisible ID sets in `Sensing` start at an expected size of two. Small target groups use smaller resident arrays and have less storage to clear | The same two fastutil sets clear every tick. Dense groups may need extra resizes on first use. Visibility expires on schedule |
| M02 | For plain ArrayLists of 32 through 65,536 entries, `NearestLivingEntitySensor.doTick` computes one distance key per candidate, stably merges indices and applies permutation cycles to the original list. Already sorted input exits early | All candidates remain visible to later AI. Equal keys retain encounter order. Double.compare handles signed zero and NaN. Temporary storage is at most about 16n bytes plus headers. Short, custom or oversized lists use the original sort |
| M03 | After reading the base value, `AttributeInstance.calculateValue` goes straight to the original sanitizer if the operation map is empty. This bypasses three modifier loops | Existing categories with empty contents still take the general path. Attribute bounds, dirty flags, synchronization and modifier order remain intact |

The 6.0 nearby-item sensor can stop after finding a single visible item. M02 must provide a complete ordered list of living entities for later memory queries. Watch scratch allocation for large, almost sorted groups. Test forks that change positions during a sort or give the distance function side effects separately.

### Path search and neighbor evaluation

| ID | Method | Work saved and limits |
|---|---|---|
| M04 | `PathFinder.findPath` candidate selection | Resolve each stateless comparator chain once at first use. Reached paths rank by length. Other paths rank by distance to target and then length. Keeps the original comparator functions and tie order. No node reuse between searches |
| M05 | `BinaryHeap.clear` in the open set | Release references from slots 1 through size−1 of the previous active range. Slot zero stays intact to preserve the existing peek result on an empty heap. This adds clearing writes and other references can still retain chains |
| M06 | `WalkNodeEvaluator.checkNeighbourBlocks` hazard classification | Extract damage, fire, lava, water and caution mappings from the verified original method. Index only these immutable relationships by enum ordinal. Preserve order and first hit across the 24 neighbor reads. Unrecognized classes stay original |
| M07 | `WalkNodeEvaluator.hasCollisions` cache misses | Bind a callback to each evaluator and obtain the AABB from fastutil's lookup key. This avoids capturing a fresh box per candidate. Keep the original map and collision call with no cross-world answers |

Search budgets, costs and path acceptance remain unchanged. For M05 measure retained heap and clearing time. Savings from M07 depend on whether the JIT eliminated the old allocations.

### Collision shapes and movement

- **M08　Voxel range fill**. `BitSetDiscreteVoxelShape.withFilledBounds` uses BitSet ranges for a valid volume, complete slabs or contiguous Z rows. A solid 16 × 16 × 16 volume needs one range operation, which still writes individual machine words. Original bounds remain intact. Invalid coordinates and potentially overflowing indices fall back to the old loop.
- **M09　Column boundaries**. `DiscreteVoxelShape.firstFull` and `lastFull` share a column search. Bitset shapes on the Z axis use forward or reverse set-bit scans and clamp answers to the queried column. Empty columns return depth or zero. Other axes, depth below eight, unsafe indices and potentially sparse scans extending over 1,024 extra bits keep the cell loop.
- **M10　Vector projection**. For two stock vectors `Vec3.projectedOn` computes squared axis length once and combines the two scale allocations. Each component still multiplies by the dot product first and the reciprocal second to preserve rounding. A zero axis returns the original axis object. Subclasses keep their virtual calls.

### Hoppers and drops

- **M11　Linear slots**. `HopperBlockEntity.isFullContainer` reads ordinary containers by index, avoiding flat slot table lookup, indirection and temporary arrays for oversized inventories. Sided inventories still call `getSlotsForFace` and preserve face, duplicates and order. Return at the first available slot as before.
- **M12　Intake overlap**. `HopperBlockEntity.entityInside` combines translation with strict overlap testing. Stock boxes need no temporary moved box. Merely touching the boundary remains outside. Custom boxes keep their original calls. Intake shape, transfers, cooldowns and event entry points stay intact.
- **M13　Dropped item filter**. `ItemEntity.areMergable` checks the original item-type predicate first. Different items skip count and maximum stack component reads. Matching types still perform capacity and component checks, potentially repeating the type test. Benchmark homogeneous piles separately.

### Experiments and rollback

Run the real Paper classes with registries on 1.21.11 #133 and 26.4.1 #90. All ordered result digests matched within each build before and after this group. `verify/MobProbe.java` bootstraps registries only. The fixture supplies missing stack limits for four items in memory when needed. No player worlds are opened.

| Measurement | Original | With this group |
|---|---|---|
| Initial integer array slots in both sight sets combined | 66 | 10 |
| Distance calls for a fixed full ranking of 500 entries | 7,162 | 500 |
| Direct node references in a cleared 512-entry heap | 512 | 1 |

Each endpoint covered 101,365 cases across 13 permutations, six base attributes, 40 short searches, five heaps, 1,600 shapes, 48,000 column boundary pairs, 25,000 projections, 25,000 intake overlaps, 629 capacity checks and 1,072 merge checks. Ranking and intake directly exercised the extracted computations. Searches checked result selection outside a full AI loop. Separate in-memory contexts checked 10,000 real neighbor evaluations and 2,000 collision cache calls per endpoint. Ten distinct boxes required ten callbacks in each case. These counts cannot predict server MSPT.

Prepare `PAPER_CP` as in the [build instructions](#pg-build). Use two JVMs with the same build. On Windows the classpath separator is a semicolon. Compare the `RESULT` rows in order. `WORK` rows measure operation counts. Also check `/pulse core` and the [site list](#pg-sites) at runtime.

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/mob-probe verify/MobProbe.java
java -Xverify:all -cp "build/mob-probe:$PAPER_CP" MobProbe false
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/mob-probe:$PAPER_CP" MobProbe true
~~~

On staging copies, compare obstructions, equal-distance targets, modified attributes, different ground hazards, hopper faces and item components. Add `-Dpulseguard.core.disable=mob` before `-jar` and restart to isolate this group. Every affected class stays original, potentially disabling other changes in that class too.

### Source comparisons

- Leaf's [sight expiry](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0183-Use-direct-iteration-on-Sensing.tick.patch), [attribute updates](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0146-optimize-attribute.patch) and [archived living entity ordering](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0169-Smart-sort-entities-in-NearestLivingEntitySensor.patch) explore caching, dirty attributes and ranking. These changes keep the original expiration and synchronization rules and merge sorted indices stably.
- Lithium's [path evaluation](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java), [hopper storage](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/HopperBlockEntityMixin.java) and [experimental item merging](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/experimental/entity/item_entity_merging/ItemEntityMixin.java) illustrate ways to narrow searches and avoid rescanning. Core keeps the original world access, inventory callbacks and entity selection entry points.
- Moonrise's [shape data cache](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/DiscreteVoxelShapeMixin.java) and [bitset traversal](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BitSetDiscreteVoxelShapeMixin.java) illustrate the underlying layout. The new range fill and column queries use the existing bitset.

[Contents](#pg-toc) · [Read this page](wiki/en/mob7.md)

---

<a id="pg-world7"></a>

## World generation, skylight and section data

**Scope**　W03 / W04 / W06 are conditional paths excluded from the 51. See the [catalog](wiki/en/directions.md) for caller and input limitations.

These algorithms belong to the `world` group of [Core](#pg-core). Matching classes load on demand with normal random ticks, fluid updates and chunk requests. Check `/pulse core`. To exclude this group for testing, put `-Dpulseguard.core.disable=world` before `-jar` and restart. Exclusions retain whole original classes, so palette re-encoding in the shared `PalettedContainer` class also stays original.

### Biomes and climate

#### W01  Reuse coordinate prefixes for eight corners

`BiomeManager.getBiome` compares perturbed distances to eight quart-grid corners. Split by X into two groups, then by Y into four groups. The two Z candidates in each group can share the first two steps. Calls to the original stepping function fall from 64 to 54 per lookup, with two X prefixes, four XY prefixes and six remaining steps for each corner. No seed or result survives the call.

All eight candidates are still compared in order. The server computes each jitter using `getFiddle`. The squared distance keeps Z, Y, X addition order and ties favor the first candidate. The earlier position-based entry point and the newer integer entry point were tested separately. An earlier experiment rejecting distant corners added branches and ran slower on the test machine. The released implementation uses prefix reuse.

#### W02  Fixed seven-axis climate distance

`Climate.RTree.Node.distance` evaluates one candidate against climate coordinates. Unroll the seven iterations, evaluate axis distances in order and add their squares. This retains each build's version of `Climate.Parameter.distance`, its endpoint semantics, explicit array checks where present and long overflow behavior. The tree, candidate order and custom distance metric entry points remain intact. A JVM that already unrolls this loop may see little change.

### Skylight columns

#### W03  Fill equal heights a word at a time

`ChunkSkyLightSources.fill` constructs a repeated 64-bit pattern for a uniform height. At nine bits per height, a word holds seven entries. A section covering 256 columns needs 36 full words and one tail. All padding and unused tail bits remain intact. This requires the exact `SimpleBitStorage` class and a value representable by its bit width.

#### W04  Reduce the maximum directly from skylight storage

`getHighestLowestSourceY` scans packed words without computing the word index for each cell. A zero word is handled in one step. Reaching the maximum permitted by the width ends the scan. Only valid lanes count and the original server helper handles the lower-bound sentinel. Custom storage keeps individual reads and writes. Servers with alternative lighting paths may rarely call these methods.

### Section writes and counting

#### W05  Preserve counters when writing back the same state

`LevelChunkSection.setBlockState` completes the palette write, locking and necessary resizing first. If the old and new values are the same non-null object, avoid decrementing and incrementing the same nonempty, random tick and fluid counters. This requires an original callback that already returns immediately for identical inputs. Changed states retain every callback including special collision and random tick list maintenance.

#### W06  Local histogram for small palettes

For 4,096 entries of up to eight bits in standard storage, `PalettedContainer.count` records frequencies and the order in which IDs first appeared. Add each distinct ID to the original map once, then use the original map iteration and callback. Alternating two IDs takes two hash-map updates instead of 4,096. The two scratch arrays use at most 1,280 bytes of payload. Wider storage, smaller containers, third-party storage and single-value fast paths keep their original algorithms.

This operation counts occurrences. [Section re-encoding](#pg-networkio) translates IDs between palettes. Their input conditions and outputs differ.

### Fluids and block properties

#### W07  Track nearby drainage holes during a spread operation

`FlowingFluid.SpreadContext.isHole` stores unknown, false and true states for a horizontal 5 × 5 neighborhood in 50 bits of one long. First access calls the original calculation. A hit avoids constructing a capturing callback and probing a hash map. Farther positions keep the original cache. Keys come from the server's own relative coordinate function. Results expire with the spread context and never carry over to another tick. Each context adds one long and retains its original map for distant coordinates.

#### W08  Use a property's internal index to find the next value

For standard integer and enum properties, `StateHolder.cycle` reads the internal index and verifies the current value at that index before selecting the next list entry, wrapping at the end. This avoids searching from the beginning. Booleans, custom properties and mismatched indices keep list lookup. Age and direction follow the server's value order and continue through `setValue`.

### Structure generation and queries

#### W09  Point membership in immutable piece lists

`PiecesContainer.isInsidePiece` operates on a list fixed with `List.copyOf` at construction. Indexed access avoids creating a list iterator per query. Each test reads the current box and stops at the first hit. Moving a structure cannot leave a cached box behind.

#### W10  Merge structure boxes in one pass

`calculateBoundingBox` copies the first box and expands the fresh result one piece at a time, avoiding stream construction, mapping and collection. Input boxes stay unchanged. When the first box is a subclass, the original aggregation entry point copies it to avoid relying on overridden coordinate accessors. Older containers that can be empty retain the original empty-list behavior.

#### W11  Return existing template classifications immediately

Template `StructureTemplate.Palette.blocks` checks for an existing block classification. A hit returns the same list object and avoids creating the mapping callback. A miss retains atomic `computeIfAbsent` on the original concurrent map. Cold requests pay one extra lookup. Repeated templates and jigsaw lookups are more promising workloads.

### Heightmap generation

#### W12  Track unfinished heightmaps with a per-column mask

This targets the checked builds from 26.3 onward in `Heightmap.primeHeightmaps`. For an `EnumSet` of 1–31 entries, create a heightmap array once in enum order. Each column uses integer bits for unfinished maps. Visit predicates from the lowest set bit, clearing a bit on a hit. This saves per-column list copying, removal and shifting. The final hit finishes the column. Older builds initialize and traverse maps differently and keep their original function. Empty sets and other set implementations also stay on the original path.

### Research and verification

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

The source package includes `verify/ProbeWorld.java`. This probe uses actual Paper classes and in-memory fixtures. For both 1.21.11 #133 and 26.4.1 #90, all twelve ordered digests matched within the same build before and after applying this group. Follow the [build guide](#pg-build) for the matching implementation and dependencies. Run `ProbeWorld` in independent JVMs and compare the `RESULT` lines. The probe initializes registries without starting the server main program. On a staging server, compare terrain, biome locations, structure boundaries, crops and fluid mechanisms with the same seed. Measure chunk generation time and allocation rate.

[Contents](#pg-toc) · [Read this page](wiki/en/world7.md)

---

<a id="pg-network7"></a>

## Chunk tracking, networking and NBT

**Scope**　N01 / N02 are conditional paths excluded from the 51. See the [catalog](wiki/en/directions.md) for caller and input limitations.

These optimizations target visibility calculations, outbound fields, NBT and resource identifiers. Install [Core](#pg-core), restart and inspect `network` with `/pulse core`. The plugin also works on its own. Section conversion and variable-length integers from 6.0 remain in [chunk and packet](#pg-networkio). Each ID identifies a distinct computation or storage technique. Applying the same method to several array types retains a single ID.

### Chunk tracking

#### N01 Compute view differences by column

When a player changes chunks, `ChunkTrackingView.difference` reports the coordinates entering and leaving view in order. For intersecting footprints the original checks both views for every cell of the bounding rectangle. At a fixed X, accepted Z coordinates in a standard `Positioned` view form one continuous interval. Core computes the two endpoints for each view, emitting only the non-overlapping portions in coordinate order. Using `d² − 1` for radius d accounts for strict inequality. The two-chunk margin and X and Z traversal order stay intact.

| Equal radii, one chunk east | Original containment checks | Columns processed | Unchanged add and remove calls |
|---|---|---|---|
| 8 | 760 | 20 | 38 |
| 16 | 2,520 | 36 | 70 |
| 32 | 9,112 | 68 | 134 |

These are operation counts for the stated geometry. Each column still requires range calculations and all callbacks still execute. The specialization covers intersecting standard views at distances 1 through 128 with both center coordinates within ±2,000,000. Other inputs retain the original path. Benefits may be small for short distances and large jumps.

#### N02 Test the nearest point of a rectangle

When `containsChunkAround` asks whether a rectangle contains any visible chunk, clamp each coordinate of the view center to the corresponding rectangle bounds. Visibility is monotonic in each axis distance. One original `contains` call therefore suffices. A 9×9 region wholly outside the footprint drops from 81 tests to one. Of the checked builds, only 26.4 #71 and 26.4.1 #74 and #90 have this entry point. Custom views, negative margins, margins above 1,024 per side and unusual coordinates use the original code.

Both operations keep the recipients, view radius and callback order intact. They leave tickets, simulation distance and terrain generation alone. Some Paper paths use Moonrise for chunk management and may bypass these methods. Check [Paper ChunkMap integration](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/server/level/ChunkMap.java.patch#L72-L94) and the live call stack before assuming coverage.

### Outbound encoding

#### N03 Write short ASCII strings directly

`Utf8String.write` originally allocates a temporary ByteBuf, encodes into it and then copies into the destination. For ASCII, UTF-8 byte count equals string length. With an immutable String of up to 4,096 characters, valid character and byte limits, and writable space of at least length plus five, write the VarInt length and ASCII data directly. Non-ASCII text, mutable sequences, excessive input, read-only buffers and tight boundaries retain the original encoder. The character check trades an extra scan for avoiding an intermediate buffer and copy.

#### N04 Build enum masks directly

`FriendlyByteBuf.writeEnumSet` retains declaration order for membership tests. It sets bits directly in the final byte array, avoiding a temporary BitSet, its internal long array and a conversion. The first constant uses the low bit of the first byte. Unused high bits remain clear. Only exact FriendlyByteBuf and RegistryFriendlyByteBuf classes participate. Subclasses keep the original overridable calls.

[Velocity outbound strings](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/ProtocolUtils.java#L317-L321) illustrate calculating length before writing. These changes preserve framing, compression thresholds, encryption and inbound checks. Nothing is shared between players. The target is packet construction CPU and temporary memory. Wire byte counts remain the same.

### NBT containers

#### N05 Reuse a local entry cursor

`CompoundTag.sizeInBytes` and ordinary `write(DataOutput)` use a reusable cursor for exact fastutil Object2ObjectOpenHashMap storage. Size accounting avoids creating one entry object per element. Writing obtains values directly without looking up each key again. Each entry is consumed before advancing. Order, named writes and the end marker remain intact. Other maps and subclasses keep their own traversal. See [Paper copying](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/nbt/CompoundTag.java.patch#L27-L35) and [Moonrise serialization](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/CompoundTagMixin.java#L38-L65).

#### N06 Bulk copy immutable scalar lists

`ListTag.copy` checks lists backed by an exact ArrayList with at least eight entries. If all elements share the same exact type among IntTag, ByteTag, LongTag and StringTag, their `copy` methods simply return themselves. Copy the reference array in bulk, returning an independent mutable list. The type check remains linear but avoids per-element copies and appends. Mutable arrays, nested containers, nulls and mixed values keep deep copying.

#### N07 Resolve typed child containers directly

`getCompoundOrEmpty` and `getListOrEmpty` inspect the type after the original lookup and return the matching container itself. The successful path previously wrapped it in an Optional and immediately unwrapped it. Missing or mismatched values still produce a fresh empty container. Defaults are never shared across calls.

### SNBT and binary data

#### N08 Scan the key grammar once

`StringTagVisitor` retains the case-insensitive checks for true and false and substitutes a direct scan for a verified fixed ASCII pattern. Initial characters allow letters, period and underscore. Subsequent positions also permit digits, plus and minus. This avoids a Matcher allocation per key. Empty keys, non-ASCII characters and special symbols still trigger escaping.

#### N09 Append text directly to the destination

`StringTagVisitor.visitString` passes its destination builder to `StringTag.quoteAndEscape`. Plain text without control characters, quotes or backslashes is appended as a whole, avoiding a temporary builder and string. Escaped characters retain the original quote selection and encoding rules. A special character near the end can make the precheck costly.

#### N10 Use absolute byte buffer reads

`NbtOps.createByteList` reads the full capacity. If limit equals capacity, read by absolute index into a new array without a duplicate view. A narrower limit still requires a duplicate with its own limit cleared. The original position, mark and limit survive. The result remains an independent copy.

### Resource identifiers

#### N11 Reuse short identifier text

`Identifier.toString` lazily retains a `namespace:path` result up to 128 characters long. The immutable identifier gains a reference field. Short text may remain live until the identifier is collected. There are no global roots. Concurrent first readers can compute identical values independently. Compared with [Leaf identifier caching](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0272-Cache-identifier-toString-and-hash.patch#L27-L38), this stores only short strings and leaves hashing alone.

#### N12 Fuse localization key concatenation

For `Identifier.toLanguageKey` with a prefix or both affixes, combine two string concatenations into one using the namespace and path fields directly. Dot separators and null conversion semantics remain intact. This avoids an intermediate `namespace.path` without retaining any language or player state. Only expected separators and parameter signatures qualify.

### Writing lists and editing arrays

#### N13 Inline anonymous compound wrappers

Ordinary `ListTag.write(DataOutput)` encodes non-compound elements in mixed lists using empty-name wrappers. Write the same type, empty name, value and end marker directly, avoiding a temporary CompoundTag and single-entry map. Existing empty-name wrappers still receive another layer. Ordinary compounds pass through. See [Moonrise list writing](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/ListTagMixin.java#L65-L89). Dedicated Moonrise write paths bypass this optimization.

#### N14 Move primitive slices directly

When deleting an element from ByteArrayTag, IntArrayTag or LongArrayTag, allocate a destination with the known primitive type after the original element access and bounds check. Copy the two surviving slices directly, avoiding generic array type dispatch. A fresh array and copying the remaining elements are still necessary. Order, return value and observations through the old array remain unchanged.

### Verification and rollback

- `NetworkPassTest` compares the coordinate-by-coordinate view algorithm, rectangle boundaries, every UTF-16 code unit in both key positions, escaping, buffer marks, container fallbacks and array deletion order.
- For each of 1.21.11 #133 and 26.4.1 #90, compare real unmodified and transformed classes using 2,048 view changes, 195 UTF-8 cases, all 131,072 subsets of a 17-constant enum and 512 compound NBT and identifier rounds. The newer endpoint also ran 65,536 rectangle cases. Each build produced byte-identical before and after outputs.
- `verify/NetworkProbe.java` requires matching implementation classes and runtime libraries. Follow the [probe build instructions](#pg-build) and pass one output filename. The probe bootstraps registries without launching the server main. Run once each with and without the Core argument, compare binary files and check that `transformed` changes from false to true.
- On a staging copy, test movement across chunks, teleports, item persistence, scoreboards and protocol translation. Add `-Dpulseguard.core.disable=network` before `-jar` and restart to exclude this group. Whole-class fallback can exclude other changes in FriendlyByteBuf as well. Live throughput, MSPT and bandwidth still require comparable workloads.

[Contents](#pg-toc) · [Read this page](wiki/en/network7.md)

---

<a id="pg-foundation7"></a>

## Spatial scans, scheduled ticks and common algorithms

**Scope**　F07 / F09 / F15 are conditional paths excluded from the 51. See the [catalog](wiki/en/directions.md) for caller and input limitations.

The 15 changes here use the `foundation` group of [Core](#pg-core). Add `-Dpulseguard.core.disable=foundation` before `-jar` and restart to exclude the group. Check [spark](https://docs.papermc.io/paper/profiling/) for CPU or allocation pressure in the relevant calls before comparing runs.

### Block scans and coordinates

| ID | Technique | Boundary cases |
|---|---|---|
| F01 | `Cursor3D.advance` increments X, carries to Y at the row end and to Z at the plane end. This removes two divisions and two remainders per normal position | Preserve order, edge classification and stopping position. Invalid width or height and negative counter overflow use the original code |
| F02 | `SectionPos.blockToSection` keeps the upper 22 X bits, moves the Z field in one step and sign-extends Y separately | Tests cover all 4,096 packed heights and random horizontal coordinates |
| F03 | `Mth.wrapDegrees` bypasses floating remainder for inputs in [-180,180) | 180 still becomes -180. Signed zero, infinities and NaN are checked without sacrificing angle precision |
| F04 | `Mth` derives bit lengths from leading zeros. Rounding up uses n−1. Rounding down uses the highest set bit | Nonpositive logarithms call the host. Preserve 32-bit overflow for capacity bounds. Three related methods count as one technique |
| F05 | `ARGB.average` keeps common bits and shifts differing bits after masking the low bit of each channel | Equivalent to independent integer averages including alpha, with no approximate palette |

### Plain text, line endings and filtering

- **F06 Formatting**. `StringUtil.stripColor` searches for the marker before creating a regular expression matcher. Keep the complete Paper pattern when a marker is present. Heavily formatted text can pay for the extra search.
- **F07 Lines**. Count CRLF once while retaining lone CR, LF, vertical tab, form feed, NEL and both Unicode separators. Only the final character is needed for suffix detection. Empty strings still have zero lines.
- **F08 Filtering**. Call the host character policy and allocate a builder only on the first rejected character. Append whole accepted ranges. Preserve optional LF and UTF-16 surrogate behavior. Chat checks and protocol limits remain in place.

### Containers and queues

- **F09 Dynamic clearing**. An exact `NonNullList` backed by a plain `ArrayList` with no default value can clear the backing array directly. This avoids repeated front shifts. Fixed slots, subclasses and custom lists use the original. This does not speed up every chest.
- **F10 Ring storage**. `ArrayListDeque` handles ordinary wrapping with a range check or subtraction and retains remainder for other cases. Growth copies up to two segments after normalizing the possibly oversized head. Subclasses keep individual reads.
- **F11 Tick lookup**. An empty `LevelChunkTicks` position index and an exact `BlockPos` allow a false result without building a probe. Mutable positions and subclasses keep their original position-copy semantics. Nonempty indexes use normal lookup.
- **F12 Tick serialization**. For zero or one active entry, copy pending records and convert the single active tick if present. Preserve `lastSaved`, relative delay and queue contents. Multiple active entries keep the host ordering. [Lithium scheduling](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/tick_scheduler/LevelChunkTicksMixin.java) and [Moonrise dirty tracking](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/chunk_system/LevelChunkTicksMixin.java) informed this review. The queue and storage protocol stay intact.

### Maps, random choice and entity indexes

- **F13 Map pixels**. Copy the viewer's current dirty rectangle by row, with a single copy for full width and direct reads for one column. Each result remains independent. [Paper map rendering](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/world/level/saveddata/maps/MapItemSavedData.java.patch) and [Lithium framed maps](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/entity/framed_maps/MapItemSavedData$HoldingPlayerMixin.java) highlight the importance of viewer state. Tests cover 3,000 rectangles without third-party map renderers.
- **F14 Large weighted tables**. At construction, `WeightedList.Compact` builds cumulative upper bounds for at least 128 valid entries using one extra int per entry. Test the first bucket then find the first bound strictly above the ticket by binary search. Preserve zero weights, random calls and ticket mapping. Small tables, invalid weights and invalid tickets retain linear selection. See [Paper selectors](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/util/random/WeightedList.java.patch) and [Leaf membership checks](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0239-Use-HashedList-on-WeightedList.patch). Building a table for one draw may cost more than it saves.
- **F15 Entity buckets**. With only the base type in `ClassInstanceMultiMap`, check the base class and update its list directly. Once a second index exists, restore general updates for all buckets. Compare [Lithium class groups](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/entity_class_groups/ClassInstanceMultiMapMixin.java). No world entity cache is retained.

### Replay

Use `verify/FoundationProbe.java` in the [build environment](#pg-build) with the same commands as `CodecProbe`, substituting the class and output names. Each endpoint exercises 945 cursor volumes, 150,000 packed and numeric inputs, 10,000 strings, 5,000 deque operations, 5,806 tickets, lists, type indexes and scheduled ticks. The probe loads 20 transformed sites. Map pixels are tested separately in `FoundationTest`. See [timings](#pg-performance).

[Contents](#pg-toc) · [Read this page](wiki/en/foundation7.md)

---

<a id="pg-brainpaths"></a>

## Entity decisions and path reconstruction

These three changes in 6.0 run through [optional Core](#pg-core) when matching Paper classes first load. Check `/pulse core` and the [build and method index](#pg-sites). They operate independently of farm density, `farm.enabled` and `limits.idle-path-gap`. Disable any interventions that reduce path requests or spawning before measuring.

### Select visible items on demand

`NearestItemSensor.doTick` needs the closest eligible item in sight. Paper filters by range and pickup conditions, stably sorts every candidate by distance and tests visibility in order until one passes. The new implementation keeps the original query box, pickup test, sensing frequency and final memory update.

| Candidates | Action | Preserved behavior |
|---|---|---|
| Plain ArrayList with 0 or 1 entry | Return empty or test the sole candidate directly | An empty list still clears the memory |
| Plain ArrayList with 2–11 entries | Keep stable sorting | Small lists avoid heap arrays |
| Plain ArrayList with 12 or more entries | Evaluate squared distance once per item and heapify the original indices | Use Double.compare with original index as the tie breaker |
| Custom list or ArrayList subclass | Call that list's sort and iterator | Retain custom sorting behavior |

For n candidates and k visibility checks through the first match, heap construction and selective removal take O(n + k log n) work. The remaining candidates need no total ordering. A wall blocking the nearest item still causes the next closest candidate to be tested.

**Costs and limits.** This call creates two temporary arrays containing approximately 12n bytes of element data. Compare against sorting when inputs are almost ordered or most items are hidden. Positions and the candidate list must remain stable within this synchronous query, and distance evaluation must be side-effect-free. Retest custom forks that change distances or positions during sensing. No entity or visibility result survives the call.

### Look up Brain activity requirements once

`Brain.activityRequirementsAreMet` originally checked the HashMap for membership before retrieving requirements. Registered activities incurred two lookups. A single `getOrDefault` uses a private sentinel that cannot be a requirement set. Missing activities still return false, an empty set passes and an explicitly stored null retains the original exception. Each condition still calls checkMemory in order, so changes take effect on the next query.

Only duplicate lookups are removed. This leaves activity transitions, memory expiry, villager schedules, sensor cadence and behavior startup order intact.

### Reconstruct paths in linear time

After search completes, `PathFinder.reconstructPath` traces cameFrom links from the end to the start. Inserting each node at the front of an ArrayList shifts n(n−1)/2 existing references for a path of length n. Appending nodes and reversing the list once gives the original Path constructor the same order. At length 128 this replaces 8,128 front-insertion shifts with 128 appends and 64 swaps, plus normal list growth.

The change is confined to reconstruction. Targets, visit budgets, terrain costs, neighbor expansion, endpoints, node identity and the reached flag are preserved. A* expansion order and threading stay unchanged. A server dominated by search or short paths may see little benefit.

### Reproduction and acceptance

- Run `gradle test --tests io.pulseguard.core.BrainPathsTest` in the source tree. Original and transformed synthetic classes cover sight order, ties, empty lists, special floating-point values, custom lists, mutable activity requirements and paths up to 2,048 nodes.
- A deterministic test assigns key `(i × 97) % 256` to item i across 256 entries. The fourth visibility test succeeds. JDK 25 sorting evaluated distance 3,514 times and the heap 256 times. Both visited 0, 161, 66 and 227 in that order. These are invocation counts on one input, with no direct MSPT interpretation.
- Additional isolated tests used the real PathFinder classes in Paper 1.21.11 #133 and 26.4.1 #90. Each build passed 12 combinations both with and without Core, using lengths 1, 2, 127, 128, 1,024 and 2,048 with both reachability flags. All node orders, object identities, targets and flags matched expectations. No world was started and no mob movement was simulated.
- Clone a world and compare baseline and Core runs for pickup targets, time to first match, workstation changes, routes around walls, inaccessible targets and completed paths per second. Include visible, partially blocked, fully blocked and tied items. Record stacks, allocation rates, P99 and work completed.
- On behavior changes, stop Paper, remove the Core argument and restart. Keep the fixture and plugin list. `/pulse mode observe` only applies to automatic interventions. Loaded classes persist until restart.

### GitHub research and choices

- [Leaf's archived item sorting patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0235-Smart-sort-items-in-NearestItemSensor.patch#L23-L36) explores replacing comparison sorting. Here a local heap ordered by distance and index preserves first-visible selection.
- [Lithium's behavior requirement invalidation](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/memory_changes/BehaviorMixin.java), [behavior launch index](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/launch/BrainMixin.java) and [Leaf's memory modification counter](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0305-Lithium-Reduce-Brain-memories-lookup.patch) need coverage of all memory writes and invalidation paths. This implementation merges lookups within a call and retains no decisions across calls.
- [Leaf's asynchronous pathfinding](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0091-Petal-Async-Pathfinding.patch) coordinates pending results, callbacks and multiple AI consumers. Search remains synchronous here. Only post-search construction changes.
- [Lithium's secondary POI sensor](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/sensor/secondary_poi/SecondaryPoiSensorMixin.java) and [Leaf's version](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0049-Skip-secondary-POI-sensor-if-absent.patch) use profession requirements to omit scans. This release retains that sensor.

[Contents](#pg-toc) · [Read this page](wiki/en/brainpaths.md)

---

<a id="pg-collision"></a>

## Collisions, rays and nearest points

Collision handling first finds nearby candidates, then determines where a line, movement or point meets geometry. Version 6.0 targets three geometry operations in the second stage. The server retains its entity counts, candidate lists, pushing rules, damage and redstone trigger rules. If finding nearby entities dominates the profile, the gain here may be small.

### Enabling, checking and rolling back

Follow [Core installation](#pg-core) and place `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`. Farm and machine interventions can stay disabled. Check `/pulse core` and the [site list](#pg-sites). Full coverage requires both `AABB` and `VoxelShape` to load and match their input and output fingerprints. These counters indicate class transformations, without measuring call frequency.

To roll back, stop the server, remove the startup argument and restart. Neither `/pulse mode observe` nor `/pulse reload` can undo startup transformations. Verify other agents modifying hit detection or spatial calculations separately.

### Three ways to reduce computation or allocation

#### Defer projection in ray and plane intersection

`AABB.clipPoint` first obtains the ray parameter `t` at a candidate face. The original implementation also projects onto two other axes before testing `t`. The first projection now runs only if `0 < t < current best`. The second runs only when the first lies within its allowed range. Intersections behind the origin, beyond the segment or behind a nearer hit avoid two multiplications and two additions. Rejecting the first projection saves the second. Face order, strict comparisons, the original `1.0E-7` tolerance and the condition for storing the nearest distance stay unchanged.

#### Answer the swept collision question directly

`AABB.collidedAlongVector` only asks whether there is a hit. Box inflation, both endpoint containment checks and candidate order stay intact. When both endpoints lie outside, the specialized test examines the corresponding entry face in X, Y, Z order and stops on the first valid hit. This avoids a nearest-intersection search, the single-element distance array and construction of a hit vector and Optional. Only the Boolean `clip(...).isPresent()` branch qualifies.

Subclasses of the box or either endpoint retain the original virtual call. Rays returning coordinates or direction still search for the nearest intersection. Small movements, endpoint contact and starts inside the box retain their original comparisons and containment rules.

#### Materialize only the winning point on complex shapes

`VoxelShape.closestPointTo` continues to obtain the box list from the shape and clamp X, Y and Z in the same order before comparing squared distances. A new best candidate updates three local doubles. The result vector is constructed after traversal. Five successive improvements yield one vector construction instead of five. Actual heap allocation depends on JIT behavior.

Each version uses its existing `Mth.clamp` or `Math.clamp`. Equal distances keep the first candidate. An empty shape or lack of distances strictly below Double.MAX_VALUE yields an empty result. No result is shared across worlds, times or entities.

### Comparison with plugin and server sources

| GitHub example | Scope | Decision for this release |
|---|---|---|
| [Moonrise VoxelShapeMixin](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/VoxelShapeMixin.java#L871-L897) | Find the nearest point by traversing previously computed shape boxes | Retain the existing Paper shape reuse and defer result vector construction |
| [Leaf EntityCollisionCache](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/src/main/java/org/dreeam/leaf/world/EntityCollisionCache.java#L7-L21) | Clearable lists of candidate shapes and entity boxes | Reusing these lists requires reentrancy and invalidation checks. This release uses method-local values |
| [TAB CollisionManager](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/shared/src/main/java/me/neznamy/tab/shared/features/nametags/CollisionManager.java#L60-L111) | Compare collision rules and update viewer scoreboard teams as needed | This is a rules and synchronization mechanism. PulseGuard keeps existing player team collision rules |

### Comparison on real runtime classes

On JDK 25, `GeometryProbe` ran on Paper 1.21.11 #133 and 26.4.1 #90 runtime classes before and after the isolated collision transformations. Each build tested 100,000 inputs covering ray results, swept hits and nearest points of a compound shape. The first 2,197 starting positions form a Cartesian product of 13 component values including signed zero, the tolerance and adjacent floating-point values, infinities and NaN. Results include Booleans and raw double bits of each present vector component.

| Build | Ray hits | Swept hits | Nearest points | Output files for that build |
|---|---|---|---|---|
| 1.21.11 #133 | 4,357 | 8,354 | 98,803 | Byte-for-byte match |
| 26.4.1 #90 | 4,357 | 8,354 | 98,803 | Byte-for-byte match |

Compare only within one build. Versions can produce different bytes due to underlying implementation changes. No Paper world was started and player movement TPS was not measured. Separate JUnit checks cover ties, subclass dispatch, invalid inputs and construction of just one result vector.

#### Reproduce from source

[Build the source](#pg-build) and set `PAPER_CP` to the actual generated server core, matching API and complete runtime libraries. Run these Bash commands from the source root to compare the original classes against the full Core in a fresh temporary directory. On Windows adjust environment syntax, use semicolon classpath separators and compare hashes with Get-FileHash in PowerShell.

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none -cp "$PAPER_CP" -d "$probe_dir" verify/GeometryProbe.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/base.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/core.bin"
cmp "$probe_dir/base.bin" "$probe_dir/core.bin"
~~~

Check that Core fingerprints match the selected build. Untransformed runs can also produce identical bytes. For missing classes, check whether the launcher was used alone or runtime dependencies were omitted. The source archive contains original result summaries in `evidence/core/6.0.0/geometry-summary.txt`.

### Checks on a live server

1. Compare the plugin alone and the plugin with Core on identical world copies and plugins. Build a repeating route through slabs, fences, trapdoors and corners. Skim walls, cross edges and fire projectiles along walls.
2. Check projectile hit faces, boats and minecarts at edges, protection rules and anti-cheat decisions. Verify timing for pressure plates and redstone. Include P95, P99, geometry stack share and allocation rate in the performance record.
3. When the corresponding calls are absent from hot stacks, hit counts cannot predict a speedup. Roll back on clipping, incorrect target blocks or increased rubber-banding. Keep coordinates, velocity, block orientation and reproduction steps. See the [field guide](wiki/en/fieldguide.md).

[Contents](#pg-toc) · [Read this page](wiki/en/collision.md)

---

<a id="pg-hopperwire"></a>

## Hoppers and redstone dust

These four changes target item sorters, storage rooms and long dust circuits. Each decision lasts for one method call. There is no inventory, position or signal cache to invalidate between ticks. The server keeps its transfer sizes, cooldowns and selected redstone update order.

### Enable and check

Follow the [Core installation guide](#pg-core) to place `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar` and restart the server. The plugin alone leaves these methods unchanged. Let a hopper move items, place and power dust, then check `/pulse core`. The names below identify the changes in the [site list](#pg-sites) and verification results. A fork or a different redstone engine may bypass a method. A successful match says nothing about how often the server uses it.

| Identifier | Work avoided | Example workload |
| --- | --- | --- |
| `hopper getFullState mixedSlots` | Stops scanning once the inventory state is known | A full first slot and an empty second slot |
| `hopper tryMoveInItem receiverScan` | Skips a scan used only to calculate a receiving hopper’s cooldown | A hopper feeding an empty chest or a barrel with empty leading slots |
| `wire getIncomingWireSignal conductorDecision` | Tests each adjacent block for conduction once and constructs the upper position on demand | Flat lines, steps and lines with a ceiling |
| `wire getConnectionState isolatedDot` | Reuses the four computed connections and defers the old shape check | Placing or removing dust and changing adjacent blocks |

### Hoppers

#### Stop when the hopper has items and still has space

Paper distinguishes empty, partially filled and full inventories. It already returns early when an item follows an empty slot. Core handles the opposite order. After a full stack followed by an empty slot, the inventory has an item and free space. The existing partial return is now safe to take. For items with a stack limit of 64, `[64, 0, 0, 0, 0]` needs two emptiness tests instead of five. Entirely full or empty inventories still need the last slot. Loot unpacking, individual stack limits and the actual slot selection stay in place.

#### Scan the receiving inventory only when needed

`tryMoveInItem` checks whether the destination was empty before moving an item. In the matched code the result only affects the cooldown of a receiving block hopper. Core verifies this is the sole use and checks that the destination variable is never reassigned before it. It skips that specific `Container.isEmpty()` call only for an exact stock single chest, trapped chest, barrel, shulker box, dispenser or dropper class with no pending loot table. All other callers still get the original emptiness test.

Receiving hoppers, compound double chests, minecarts, custom inventories, subclasses and blocks with a pending loot table use the original method. Insertion rules, stack copies, placement, merges, cooldown updates, change notifications and Bukkit events stay in place. When the first slot is occupied the original scan is cheap, and the extra type checks can offset the savings. Measure that case separately.

### Redstone dust

#### Choose the upper or lower route from one conductor test

Each horizontal direction keeps its same-level signal check. A nonconducting neighbor goes straight to the original lower check, avoiding both a repeated conductor test and construction of the position above the central wire. A conducting neighbor needs the upper position. If the ceiling blocks the route, that direction is finished. Otherwise the evaluator checks for dust on top of the neighbor as usual. With four nonconducting neighbors the test fixture reduces adjacent conductor checks from eight to four and central upper position constructions from four to zero.

This assumes a stable answer from Paper’s conductor predicate for the same state, world and position while evaluating one direction. The transformation preserves direction order, world reads, attenuation and maximum comparisons. Even a signal of 15 leaves subsequent world reads intact at chunk boundaries. A different redstone implementation that computes its own signal may rarely run this method.

#### Check the previous dot shape only when isolated

Core keeps a reference to the original state while the server computes climbing and horizontal connections. The old dot shape matters only when both the north–south and east–west axes have no connections. Reusing those two existing results avoids checking `isDot` again on the updated state. An isolated dot stays a dot. An isolated cross still follows the original line completion rules. Straight lines, corners and climbs keep the server’s `SIDE` and `UP` semantics. Expect little benefit in a field of isolated dots.

### Validation and rollback

The automated tests execute original and rewritten Java fixtures for 1,024 five-slot combinations, 256 pairs of old and new connection masks, 32 conductor layouts and receiver fallback paths. Each mask records whether a side connects. It cannot establish equivalence for every climbing state or plugin event. The operation counts above describe fixtures. Server MSPT requires a separate comparison.

1. Copy the same world. Hold the Paper build, plugins, redstone implementation, hopper settings and player positions constant. Warm up each run with and without Core. Compare spark main-thread samples, MSPT distributions and item totals over equal intervals.
2. Include full stacks before empty slots, different stack limits, double chests, hopper chains, unopened loot chests and custom inventories with filters. Record per-tick transfers, cooldowns and comparator strength. If the server already fires transfer events, cancel one transfer with a listener and verify counts on both sides and the event order.
3. Toggle dots and crosses, then add corners, climbs, a ceiling, a drop and a chunk boundary to the same circuit. Use repeaters and observers to record per-tick power and pulses. Compare all four connections and the update sequence. Repeat if another agent changes conductor predicates or stock inventories.
4. On a mismatch, stop the server, remove the `-javaagent` argument and restart. Keep a small reproducer world, build number and both configurations. Plugin reloads cannot restore loaded classes.

### Research sources

- [Paper’s hopper patch](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0031-Optimize-Hoppers.patch#L119-L160) shows the original three-state scan and the path taken by a full stack followed by an empty slot.
- [Lithium’s inventory assumptions](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md#L2-L16) cover single-item insertion tests, modification counters and cache invalidation. Keeping Paper’s stack copies and insertion tests avoids relying on third-party plugins to update counters.
- [WildChests’ inventory implementation](https://github.com/BG-Software-LLC/WildChests/blob/b9befa1711482e5fb379008923c73583462ae73c/src/main/java/com/bgsoftware/wildchests/objects/chests/WChest.java#L339-L357) supports recipe filters and slots across pages. A chest appearance alone is insufficient to apply the stock chest shortcut.
- [Lithium’s redstone calculations](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/block/redstone/RedstoneWirePowerCalculations.java#L139-L184) choose the upper or lower path by conductivity. Core reuses the decision while retaining Paper’s own world reads.
- [Paper’s Eigencraft patch](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0012-Eigencraft-redstone-implementation.patch) shows a separate propagation implementation. Keep the server’s redstone setting fixed while measuring signal calculation and shape updates independently.

### Scope of real method comparisons

For each of Paper 1.21.11 #133 and 26.4.1 #90 we ran separate JVMs with the default implementation and release Core JAR. Each build covered 1,024 five-slot inventories, four insertions into each of six container types and 20,736 combinations of 1,296 initial dust states and 16 horizontal neighbor masks. All three ordered result digests matched within each build. See [replay instructions](#pg-build).

An in-memory proxy supplied neighbors. The 26.4.1 fixture also filled in the stone stack limit in memory. Real methods covered `getFullState`, `tryMoveInItem` and `getConnectionState`. The conductor branch in `getIncomingWireSignal` uses synthetic tests. This did not exercise live worlds or third-party inventory events.

[Contents](#pg-toc) · [Read this page](wiki/en/hopperwire.md)

---

<a id="pg-networkio"></a>

## Chunk data and packet encoding

Separate disk latency, terrain generation, section conversion and outbound encoding. [Pregeneration](wiki/en/chunks.md) and [shared reads](wiki/en/travel.md) address requests. These [Core](#pg-core) changes target conversion and encoding. Check the `chunk` and `packet` groups with `/pulse core`.

### Avoid repeated work within a section

A local integer identifies a block state through a palette. The same state might move from ID 7 to ID 2 in another palette. Remembering the previous translation helps long runs, but alternating materials break those runs.

| Operation | Condition | Saving and cost |
|---|---|---|
| `SimpleBitStorage.unpack` | 4 through 16 bits per entry | Read each full word once, extract lanes with constant shifts and masks. Fewer loop operations and dependent shifts at the cost of a larger method |
| Other widths and tails | Partial word or other width | General loops keep unused bits at each word boundary and leave the rest of the destination untouched |
| `PalettedContainer.reencodeContents` | 4,096 entries and at least 12 transitions in the first 64 entries | Spend 256 ints, about 1 KiB, on a call-local translation table. Resolve IDs 0–255 on first use to preserve registration order |
| Other palettes | Wide IDs, long runs, small sections and unusual implementations | Wide IDs bypass the table. Sparse inputs and unknown palettes only remember the immediate previous ID. No sharing between sections |

In a test with 4,096 alternating A and B values and reversed target IDs, both source reads and destination lookups dropped from 4,096 to two. The table requires distinct palettes with exact source classes `LinearPalette / HashMapPalette` and target classes `HashMapPalette / GlobalPalette`. The change leaves disk operations and world formats intact. Servers with alternative serializers may bypass this call.

### Outbound buffer writes

| Data | Change | Constraints |
|---|---|---|
| VarInt and VarLong | Pack consecutive seven-bit groups and continuation flags into wider writes. Keep Paper's short VarInt forms | Requires a big-endian view with at least five or ten writable bytes respectively. Swapped views and tight buffers retain byte writes |
| VarLong length | Count groups from the leading zero count | Zero still takes one byte, negative values take ten |
| Fixed BitSet | Reuse the fresh `toByteArray` result if it already has the right length | Preserve validation, zero padding and empty sets |

For -1 with enough big-endian space, VarInt needs two buffer calls instead of five, VarLong three instead of ten. The wire still carries five or ten bytes. This preserves packet count, entity visibility, compression threshold, order and flush timing. For bandwidth pressure see [native transport, compression and send distance](wiki/en/tools.md).

### Research behind the choices

- [Lithium section compaction](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/serialization/SimpleBitStorageMixin.java) reuses ID translations during a conversion. An [older Moonrise patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0060-Moonrise-Bitstorage-optimisations.patch) illustrates other storage changes. Core retains the server storage object and fields, specializing unpacking and selected re-encodes.
- Compare [Paper VarInt](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/VarInt.java.patch), [Leaf writes](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0072-Optimize-VarInt-write-and-VarLong-write.patch) and [Velocity inbound framing](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/netty/MinecraftVarintFrameDecoder.java). This release changes outbound encoding while preserving framing, login state and encryption pipelines.
- [Paper Anti-Xray](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0024-Anti-Xray.patch) processes blocks in a sending context. [ProtocolLib](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/injector/packet/internal/IdCodecWrapper.java) and [PacketEvents](https://github.com/retrooper/packetevents/blob/cad88330864c6bd5c3a96f56d8bd7588afaa21d8/api/src/main/java/com/github/retrooper/packetevents/util/PacketEventsImplHelper.java) provide additional protocol hooks. Players may receive different content for a single coordinate, so there is no shared final packet cache.
- [Chunky circle selection](https://github.com/pop4959/Chunky/blob/91637c389a84057752bd74c29731c5975ec74d6a/common/src/main/java/org/popcraft/chunky/shape/Circle.java) informed region selection. [ViewDistanceTweaks](https://github.com/froobynooby/ViewDistanceTweaks/blob/4612810a458b388626b7d4de5af2994ea11a798b/src/main/java/com/froobworld/viewdistancetweaks/util/ChunkCounter.java) studies view coverage. Explicit ring expansion leaves player view distance alone.

### Verification and isolation

1. Compare identical builds with and without Core. `verify/CodecProbe.java` exercises heap, direct and little-endian buffers, partial writes on overflow, zero, negative numbers, exact widths, tails and palette object identity.
2. Each of 1.21.11 #133 and 26.4.1 #90 ran 600,022 integer encodings, 513 bitsets, 320 array cases and eight palettes of 4,096 entries. Each build produced identical before and after digests. See [timings](#pg-performance).
3. On a world copy, test negative coordinates, cross-chunk teleports, Anti-Xray, protocol translation and packet plugins at login. To isolate a problem, stop the server, add `-Dpulseguard.core.disable=packet` or `-Dpulseguard.core.disable=chunk` before `-jar` and restart.

[Contents](#pg-toc) · [Read this page](wiki/en/networkio.md)

---

<a id="pg-sites"></a>

## Core transformations by method

This page audits methods in the release JAR. See [mechanisms](wiki/en/directions.md) for functionality. Multiple methods or builds can share a single ID. General passes and the seven 6.0 groups are included under previous sites.

### Identify the build

| ID | Paper build | Classes | Previous sites | New sites | Total sites | Extra skips |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

Build links open Paper metadata. Match both version and build number, then look for the ID below. `A–H` includes all eight builds. Class names omit `net.minecraft.`. Identical class, method and target entries share a row. The last column counts substitutions in each listed build. Renamed methods such as `writeOld` and `writeSlow` have separate rows.

`/pulse core` reports changes on loaded classes that passed both input and output fingerprint checks. Excluding a group preserves every affected class in full. For example, excluding `wire` on H keeps two classes unchanged, including two enum loops and four horizontal loops in `RedstoneWireBlock` and one horizontal loop in `RedstoneWireEvaluator`. See [installation and exclusions](#pg-core) and [verification scope](#pg-compatibility).

### Check the general transformations

| ID | Enums | Horizontal | Events | Hash | Stream | General total |
|---|---|---|---|---|---|---|
| A | 36 | 32 | 28 | 5 | 3 | 104 |
| B | 36 | 32 | 28 | 5 | 3 | 104 |
| C | 36 | 32 | 28 | 5 | 3 | 104 |
| D | 36 | 32 | 28 | 6 | 3 | 105 |
| E | 37 | 33 | 28 | 6 | 3 | 107 |
| F | 37 | 36 | 28 | 6 | 3 | 110 |
| G | 37 | 36 | 28 | 6 | 3 | 110 |
| H | 37 | 36 | 28 | 6 | 3 | 110 |

### Entity AI · ai

Activity checks reuse memory lookups. Item sensing selects stable sorting or a heap by candidate count. See [entity decisions](#pg-brainpaths).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.Brain.activityRequirementsAreMet` | `oneLookup` | A–H | 1 |
| `world.entity.ai.sensing.NearestItemSensor.doTick` | `stableNearestItem` | A–H | 1 |

### Path reconstruction · path

Appending parents and reversing once reduces array shifts. See [path reconstruction](#pg-brainpaths).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.pathfinder.PathFinder.reconstructPath` | `appendThenReverse` | A–H | 1 |

### Collision geometry · collision

Deferred projections, a boolean sweep and final-point vector construction serve different queries. See [geometry and replay checks](#pg-collision).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.phys.AABB.clipPoint` | `deferred-projections` | A–H | 1 |
| `world.phys.AABB.collidedAlongVector` | `boolean-sweep` | A–H | 1 |
| `world.phys.shapes.VoxelShape.closestPointTo` | `final-vector-only` | A–H | 1 |

### Hopper transfers · hopper

Slot scans stop once the result is known. The receiver type narrows the cooldown check. See [hoppers and redstone](#pg-hopperwire).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.block.entity.HopperBlockEntity.getFullState` | `mixedSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.tryMoveInItem` | `receiverScan` | A–H | 1 |

### Redstone dust · wire

Conductor and connection results are reused. Capitalization of the block class changes across builds. See [hoppers and redstone](#pg-hopperwire).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.block.RedStoneWireBlock.getConnectionState` | `isolatedDot` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.getConnectionState` | `isolatedDot` | E–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `conductorDecision` | A–H | 1 |

### Chunk storage · chunk

These sites reduce work in packed array unpacking and palette re-encoding. See [codecs](#pg-networkio). The plugin configures [chunk scheduling](wiki/en/chunks.md) separately.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `util.SimpleBitStorage.unpack` | `Packed.constantShifts` | A–H | 1 |
| `world.level.chunk.PalettedContainer.reencodeContents` | `Palette.translation` | A–H | 1 |

### Network encoding · packet

These sites change variable-length integer encoding, length calculation and fixed-width bit set writes while retaining wire format. See [network encoding](#pg-networkio).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `network.FriendlyByteBuf.writeFixedBitSet` | `BitSet.exactWidth` | A–H | 1 |
| `network.VarInt.writeOld` | `VarInt.batch` | A | 1 |
| `network.VarInt.writeSlow` | `VarInt.batch` | B–H | 1 |
| `network.VarLong.getByteSize` | `VarLong.leadingZeros` | A–H | 1 |
| `network.VarLong.write` | `VarLong.batch` | A–H | 1 |

### Read-only enum loops · enum

Reviewed read-only loops reuse enum arrays to avoid repeated cloning.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.goal.BegGoal.playerHoldingInteresting` | `InteractionHand` | A–H | 1 |
| `world.entity.monster.Ghast$RandomFloatAroundGoal.isGoodTarget` | `Direction` | A–H | 1 |
| `world.entity.monster.Shulker.findAttachableSurface` | `Direction` | A–H | 1 |
| `world.level.biome.MobSpawnSettings.lambda$static$0` | `MobCategory` | E–H | 1 |
| `world.level.block.BaseCoralPlantTypeBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.BaseFireBlock.isPortal` | `Direction` | E–H | 1 |
| `world.level.block.ConcretePowderBlock.touchesLiquid` | `Direction` | A–H | 1 |
| `world.level.block.CoralBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.CrackingIceBlock.propagateMelting` | `Direction` | F–H | 1 |
| `world.level.block.CreakingHeartBlock.isSurroundedByLogs` | `Direction` | A–H | 1 |
| `world.level.block.DiodeBlock.neighborChanged` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getIgniteOdds` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getStateForPlacement` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.isValidFireLocation` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.fewerNeigboursThan` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.tick` | `Direction` | A–E | 1 |
| `world.level.block.LeavesBlock.updateDistance` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.availableFaces` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.unpack` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneOreBlock.spawnParticles` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.checkCornerChangeAt` | `Direction` | A–D | 1 |
| `world.level.block.RedstoneTorchBlock.notifyNeighbors` | `Direction` | A–H | 1 |
| `world.level.block.RedstoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.checkCornerChangeAt` | `Direction` | E–H | 1 |
| `world.level.block.SculkSensorBlock.tryResonateVibration` | `Direction` | A–H | 1 |
| `world.level.block.entity.TheEndGatewayBlockEntity.getParticleAmount` | `Direction` | A–H | 1 |
| `world.level.block.piston.PistonStructureResolver.addBranchingBlocks` | `Direction` | A–H | 1 |
| `world.level.block.state.pattern.BlockPattern.find` | `Direction` | A–H | 2 |
| `world.level.gameevent.vibrations.VibrationSystem$Listener.isOccluded` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.AbstractOreFeature.checkNeighbors` | `Direction` | E–H | 1 |
| `world.level.levelgen.feature.BlueIceFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.Feature.checkNeighbors` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.GlowstoneFeature.place` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.VinesFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$0` | `Direction` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$2` | `Direction` | A | 1 |
| `world.level.levelgen.structure.structures.BuriedTreasurePieces$BuriedTreasurePiece.postProcess` | `Direction` | A–H | 1 |
| `world.level.levelgen.structure.structures.MineshaftPieces$MineShaftCorridor.hasSturdyNeighbours` | `Direction` | A–H | 1 |
| `world.level.material.LavaFluid.hasFlammableNeighbours` | `Direction` | A–H | 1 |
| `world.level.pathfinder.AmphibiousNodeEvaluator.getPathType` | `Direction` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData.hasMapInvisibilityItemEquipped` | `EquipmentSlot` | A–H | 1 |

### Horizontal neighbors · plane

Traversal keeps the original order of the four horizontal directions and reduces iterator allocation.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.behavior.TryFindLandNearLiquid.lambda$create$4` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–D | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnFluidNearLand.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnWaterNearLand.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.extinguishFires` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.onHitBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.Level.updateNeighbourForOutputSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.allNeighborsEmpty` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusPlantBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.createTopperWithSideChance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RailState.countPotentialConnections` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.ScaffoldingBlock.getDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.SugarCaneBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.copyRandomFaces` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.sounds.AmbientDesertBlockSoundsPlayer.shouldPlayAmbientSandSound` | `Direction$Plane.HORIZONTAL` | A–E | 1 |
| `world.level.block.sounds.AmbientLeavesBlockSoundPlayer.playAmbientLeavesSounds` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.feature.BonusChestFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.CoralFeature.placeCoralBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.levelgen.feature.CrevasseFeature.hasSteepNeighbor` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.removeDisconnectedColumns` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.sealExternalSides` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.wouldExposeSideLiquid` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.DripstoneClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.MonsterRoomFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.PointedDripstoneFeature.createPatchOfDripstoneBlocks` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.SpeleothemClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.SpeleothemFeature.createPatchOfBaseBlocks` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.UnderwaterMagmaFeature.isValidPlacement` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.foliageplacers.FoliagePlacer.placeLeavesRowWithHangingLeavesBelow` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$1` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$2` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.level.levelgen.feature.treedecorators.ShelfMushroomDecorator.hasHorizontallyAdjacentShelfMushroom` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.structure.structures.WoodlandMansionPieces$MansionGrid.get1x2RoomDirection` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSlopeDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSpread` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.sourceNeighborCount` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |

### Empty-handler branches · event

Of 28 sites in each build, 23 check `EntityInsideBlockEvent`. Registered handlers keep the event path active.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ExperienceOrb.merge` | `ExperienceOrbMergeEvent` | A–H | 1 |
| `world.entity.ai.navigation.PathNavigation.createPath` | `EntityPathfindEvent` | A–H | 1 |
| `world.entity.animal.panda.Panda.sit` | `EntityToggleSitEvent` | A–H | 1 |
| `world.entity.animal.sheep.Sheep.ate` | `SheepRegrowWoolEvent` | A–H | 1 |
| `world.level.NaturalSpawner.isValidSpawnPostitionForType` | `PreCreatureSpawnEvent` | A–H | 1 |
| `world.level.block.BaseFireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BasePressurePlateBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BigDripleafBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BubbleColumnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.ButtonBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CactusBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CampfireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.DetectorRailBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndGatewayBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EyeblossomBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.FrogspawnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HoneyBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HopperBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LavaCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LayeredCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LilyPadBlock.entityInside` | `EntityInsideBlockEvent` | B–H | 1 |
| `world.level.block.NetherPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.PitcherCropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.SweetBerryBushBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WaterlilyBlock.entityInside` | `EntityInsideBlockEvent` | A | 1 |
| `world.level.block.WebBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WitherRoseBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |

### Object hash codes · scalar

Hashing by field avoids a varargs array. See [allocation measurements](#pg-performance).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `network.chat.Style.hashCode` | `Objects.hash` | A–H | 1 |
| `network.chat.TextColor.hashCode` | `Objects.hash` | A–H | 1 |
| `server.level.TicketType.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.chunk.status.ChunkStep.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.levelgen.structure.BoundingBox.hashCode` | `Objects.hash` | A–H | 1 |
| `world.phys.Vec2.hashCode` | `Objects.hash` | D–H | 1 |

### Short-circuit queries · stream

Selected stream queries become loops with early exits. See [Core internals](#pg-core) for the scope of general transformations.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `server.players.SleepStatus.areEnoughDeepSleeping` | `Stream.anyMatch` | A–H | 1 |
| `world.entity.ai.sensing.GolemSensor.checkForNearbyGolem` | `Stream.anyMatch` | A–H | 1 |
| `world.item.enchantment.Enchantment.matchingSlot` | `Stream.anyMatch` | A–H | 1 |

The source archive includes per-build records with full package names under `evidence/core`. Match the build number above to select the correct file.

### 7.0 · mob

[Details and tests](#pg-mob7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.sensing.Sensing.<init>` | `M01.sightCapacity` | A–H | 1 |
| `world.entity.ai.sensing.NearestLivingEntitySensor.doTick` | `M02.stableRanking` | A–H | 1 |
| `world.entity.ai.attributes.AttributeInstance.calculateValue` | `M03.unmodified` | A–H | 1 |
| `world.level.pathfinder.PathFinder.findPath` | `M04.pathOrdering` | A–H | 1 |
| `world.level.pathfinder.BinaryHeap.clear` | `M05.releaseHeap` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.checkNeighbourBlocks` | `M06.hazardTable` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.hasCollisions` | `M07.collisionFunction` | A–H | 1 |
| `world.phys.shapes.BitSetDiscreteVoxelShape.withFilledBounds` | `M08.voxelRanges` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.firstFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.lastFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.Vec3.projectedOn` | `M10.scalarProjection` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.isFullContainer` | `M11.linearSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.entityInside` | `M12.intakeOverlap` | A–H | 1 |
| `world.entity.item.ItemEntity.areMergable` | `M13.itemPrefilter` | A–H | 1 |

### 7.0 · world

[Details and tests](#pg-world7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `world.level.biome.BiomeManager.getBiome` | `W01.cornerPrefix` | A–H | 1 |
| `world.level.biome.Climate$RTree$Node.distance` | `W02.sevenAxes` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.fill` | `W03.replicatedLightFill` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.getHighestLowestSourceY` | `W04.packedLightMaximum` | A–H | 1 |
| `world.level.chunk.LevelChunkSection.setBlockState` | `W05.identicalSectionWrite` | A–H | 1 |
| `world.level.chunk.PalettedContainer.count` | `W06.paletteHistogram` | A–H | 1 |
| `world.level.material.FlowingFluid$SpreadContext.isHole` | `W07.fluidHoleBits` | A–H | 1 |
| `world.level.block.state.StateHolder.cycle` | `W08.propertySuccessor` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.isInsidePiece` | `W09.pieceMembership` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.calculateBoundingBox` | `W10.pieceEnvelope` | A–H | 1 |
| `world.level.levelgen.structure.templatesystem.StructureTemplate$Palette.blocks` | `W11.templateHit` | A–H | 1 |
| `world.level.levelgen.Heightmap.primeHeightmaps` | `W12.heightmapMask` | E–H | 1 |

### 7.0 · network

[Details and tests](#pg-network7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `server.level.ChunkTrackingView.difference` | `N01.columns` | A–H | 1 |
| `server.level.ChunkTrackingView.containsChunkAround` | `N02.nearest` | F–H | 1 |
| `network.Utf8String.write` | `N03.ascii` | A–H | 1 |
| `network.FriendlyByteBuf.writeEnumSet` | `N04.enumMask` | A–H | 1 |
| `nbt.CompoundTag.sizeInBytes` | `N05.entryCursor` | A–H | 1 |
| `nbt.CompoundTag.write` | `N05.entryCursor` | A–H | 1 |
| `nbt.ListTag.copy` | `N06.bulkScalarCopy` | A–H | 1 |
| `nbt.CompoundTag.getCompoundOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.CompoundTag.getListOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.StringTagVisitor.handleKeyEscape` | `N08.keyGrammar` | A–H | 1 |
| `nbt.StringTag.quoteAndEscape` | `N09.directQuote` | A–H | 1 |
| `nbt.StringTagVisitor.visitString` | `N09.directQuote` | A–H | 1 |
| `nbt.NbtOps.createByteList` | `N10.absoluteRead` | A–H | 1 |
| `resources.Identifier.toString` | `N11.identifierText` | A–H | 1 |
| `resources.Identifier.toLanguageKey` | `N12.fusedKey` | A–H | 2 |
| `nbt.ListTag.write` | `N13.inlineWrapper` | A–H | 1 |
| `nbt.ByteArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.IntArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.LongArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |

### 7.0 · foundation

[Details and tests](#pg-foundation7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `core.Cursor3D.advance` | `F01-carry` | A–H | 1 |
| `core.SectionPos.blockToSection` | `F02-packedSection` | A–H | 1 |
| `util.Mth.wrapDegrees` | `F03-degreeRange` | A–H | 2 |
| `util.Mth.ceillog2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.log2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.smallestEncompassingPowerOfTwo` | `F04-bitLength` | A–H | 1 |
| `util.ARGB.average` | `F05-colorAverage` | A–H | 1 |
| `util.StringUtil.stripColor` | `F06-formatMarker` | A–H | 1 |
| `util.StringUtil.endsWithNewLine` | `F07-lines` | A–H | 1 |
| `util.StringUtil.lineCount` | `F07-lines` | A–H | 1 |
| `util.StringUtil.filterText` | `F08-cleanRuns` | A–H | 1 |
| `core.NonNullList.clear` | `F09-linearClear` | A–H | 1 |
| `util.ArrayListDeque.copyCount` | `F10-ringSegments` | A–H | 1 |
| `util.ArrayListDeque.getIndex` | `F10-ringSegments` | A–H | 1 |
| `world.ticks.LevelChunkTicks.hasScheduledTick` | `F11-emptyTickIndex` | A–H | 1 |
| `world.ticks.LevelChunkTicks.pack` | `F12-tinyTickSave` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData$HoldingPlayer.createPatch` | `F13-pixelRows` | A–H | 1 |
| `util.random.WeightedList$Compact.get` | `F14-prefixWeights` | A–H | 1 |
| `util.ClassInstanceMultiMap.add` | `F15-baseBucket` | A–H | 1 |
| `util.ClassInstanceMultiMap.remove` | `F15-baseBucket` | A–H | 1 |

[Contents](#pg-toc) · [Read this page](wiki/en/sites.md)

---

<a id="pg-compatibility"></a>

## Compatibility and verification

7.1 adds [200 callable operations and selective activation](wiki/en/compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

PulseGuard 7.1.0 was built with JDK 25 and targets Java 21 bytecode. [Paper recommends](https://docs.papermc.io/paper/getting-started/) Java 21 for 1.21.11 and Java 25 for the 26.x builds below. The plugin has no required companion plugins. Optional [Core](#pg-core) bundles privately namespaced ASM 9.9.1.

### Builds checked

| ID | Paper build | Classes | Previous sites | New sites | Total sites | Extra skips |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

Select a version to open the Paper build metadata. G and H are separate 26.4.1 alpha and beta builds. Each row covers a complete offline check with all groups enabled. General sites cover enums, horizontal loops, events, hashing and short-circuit queries. Totals count code substitutions. See the [method index](#pg-sites).

### Eleven groups with startup exclusions

This table counts code sites per build. The [new catalog](wiki/en/directions.md) groups mechanisms. The first seven groups continue from 6.0. See [startup exclusions](#pg-core).

| Group | Sites per build | Operations and details |
|---|---|---|
| `ai` | 2 | [Entity AI](#pg-brainpaths) activity checks and nearest item selection |
| `path` | 1 | Node assembly during [path reconstruction](#pg-brainpaths) |
| `collision` | 3 | [Collision](#pg-collision) clipping, boolean sweeps and closest points |
| `hopper` | 2 | [Hopper](#pg-hopperwire) slot state and receiver cooldown checks |
| `wire` | 2 | [Redstone](#pg-hopperwire) wire connections and neighboring conductors |
| `chunk` | 2 | [Chunk storage](#pg-networkio) unpacking and palette re-encoding |
| `packet` | 4 | [Packet encoding](#pg-networkio) for variable-length integers, lengths and fixed-width bit sets |
| `mob` | 14 | [Entities and paths](#pg-mob7) |
| `world` | 11–12 | [World and light](#pg-world7) |
| `network` | 19–20 | [Tracking and codecs](#pg-network7) |
| `foundation` | 21 | [Shared algorithms](#pg-foundation7) |

### Interpreting verification results

- Independent builds against eight Paper API artifacts each produced 139 classes matching the release JAR byte for byte. 244 JUnit tests passed across 34 groups, covering configuration migration, listener reloads, cancellation, permissions, chunk scheduling and bytecode transformations.
- JDK 25 loaded the actual Core and each build’s Paper classes, then resolved declared methods for the target classes. Build A also passed on Java 21. Linked class totals matched every row, with zero transformation errors and zero missing dependencies.
- A–C load an extra `Vec2` without the later `hashCode` method. E–H load a `Feature` variant without the earlier loop. These dependencies fall outside each target list and keep their original bytes. D has no extra skip.
- A and H each ran a baseline JVM and a JVM with Core. Per build, `GeometryProbe` checked 100,000 geometry inputs. `CodecProbe` covered 600,022 integer encodings, 513 fixed-width bit sets, 320 packed arrays and eight palette translations of 4,096 entries each. Output digests matched within each build for both probes. See [collision](#pg-collision) and [codecs](#pg-networkio) for replay instructions.
- A and H also ran `FoundationProbe`, `ProbeWorld`, `MobProbe` and `NetworkProbe` with and without the 7.0 agent. Some fixtures simulate state in memory. See [measurements](#pg-performance).
- These checks did not start the Paper main process or simulate multiplayer load. B–G received linkage checks. The two sample comparisons above cover only A and H.

### Checking a deployment and rolling back

1. Record the full Paper build from `/version`. With the same world copies, plugin set and JVM options, compare the base server, plugin alone and plugin with Core. Restart and warm up before replaying a fixed route. Alternate the trial order.
2. Run `/pulse core`. On-demand loading can keep counts below the offline totals. Excluding a group preserves whole classes and may also reduce general site counts. For unexpected skips or errors, save the startup log and build number, then follow [Core instructions](#pg-core) to stop, remove the agent argument and restart.
3. Capture hot methods with [Paper spark](https://docs.papermc.io/paper/profiling/) and compare allocations, GC, mean and P99 MSPT using the [performance guide](#pg-performance). At similar player counts, check path endpoints, collision boundaries, item arrival ticks, piston order, chunk contents, client decoding and event cancellation. Tick costs can differ even at 20 TPS.

### Coverage limits

Unlisted historical and future builds require separate checks. Folia is unsupported. Test modified forks, other bytecode agents, third-party generators and protection plugin combinations on a copy. The main plugin works independently even when Core matches no classes.

[Contents](#pg-toc) · [Read this page](wiki/en/compatibility.md)

---

<a id="pg-performance"></a>

## Performance experiments

7.1 adds [200 callable operations and selective activation](wiki/en/compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

**Scope**　F07 / F09 are conditional paths excluded from the 51. See the [catalog](wiki/en/directions.md) for caller and input limitations.

The results distinguish isolated calls using real Paper classes from simulated scheduling and live deployment. No multiplayer load test ran. Results apply to the stated local JVM and inputs.

### Measurements for 7.0

Real implementation classes from Paper 26.4.1 #90 beta, JDK 25.0.5.1, 384 MiB fixed heap. Six fresh JVMs in baseline, Core, Core, baseline, baseline, Core order. Each process warmed up for eight batches, then measured eleven. Each cell reports the median of the three process medians. Per-row checksums matched across all six runs. Raw samples are in `evidence/core/*.cost` and inputs in `verify/MethodCosts.java`.

| Workload | Operations per batch | Baseline ns/op | Core ns/op |
|---|---|---|---|
| F01 Traverse one cuboid | 3,000 | 1,293.67 | 755.10 |
| F07 Count lines | 80,000 | 236.82 | 45.60 |
| F09 Fill and clear 1,024 dynamic entries | 700 | 127,091.00 | 1,547.29 |
| 8 weights, control | 120,000 | 6.93 | 3.79 |
| 16 weights, control | 120,000 | 9.45 | 5.91 |
| F14 Pick from 256 weights | 120,000 | 38.71 | 33.68 |

- F01 visits (−2, 2, 3) through (X, 8, 10), varying X from 5 to 15. F07 mixes CRLF, LF and a Unicode line separator.
- F09 inserts the same object reference repeatedly, then clears the list. This emphasizes repeated front removal. Fixed-size chests take a different path.
- F14 draws reproducible tickets from prebuilt equal-weight tables. Construction is excluded. Binary search starts at 128 entries. The 8- and 16-entry controls still use linear search. Timing differences there cannot be attributed to binary search. Small inputs, JIT and scheduling may affect measurements.
- [Neighbor ordering](#pg-mob7) reduced distance calls from 7,162 to 500 on a fixed synthetic input of 500 candidates. [Pregeneration](wiki/en/features.md) at center (0, 0) with square radius 128 covers 66,049 targets and stores just 513 individual edge positions plus a directory and shared table. Order, checkpoints and target count are unchanged.
- No server ran for these measurements. Player latency, TPS and MSPT are unmeasured. See [build and verification](#pg-build) for the scope of endpoint comparisons and synthetic tests.

#### Replaying the 7.0 timing run

Run in a built source tree. Set `PAPER_CP` to the implementation classes, API and dependencies of the same build. This example uses Bash. Use semicolons for classpath separators on Windows. Compare checksums before timings, using multiple fresh processes.

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/probe verify/MethodCosts.java
java -Xms384m -Xmx384m -cp "build/probe:$PAPER_CP" MethodCosts
java -Xms384m -Xmx384m -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/probe:$PAPER_CP" MethodCosts
~~~

### 6.0 archive · Isolated timings with real Paper methods

Paper 26.4.1 #90 beta implementation classes, JDK 25.0.5.1 and a fixed 384 MiB heap. Three fresh JVMs per condition in baseline, Core, Core, baseline, baseline, Core order. Each process warms up eight batches and takes the median of eleven measured batches. The table reports the median of those three process medians. Checksums matched throughout. Raw samples are in `evidence/core/6.0.0/*.cost`.

| Input | Paper ns/op | Core ns/op |
|---|---|---|
| Path 8 | 118.47 | 38.14 |
| Path 128 | 12,644.16 | 371.68 |
| Path 1,024 | 128,916.45 | 2,962.82 |
| Unpack 4 bit | 1,397.02 | 1,005.37 |
| Unpack 8 bit | 1,981.42 | 888.72 |
| Unpack 13 bit | 2,568.85 | 893.80 |
| VarLong 7 bit | 0.59 | 0.59 |
| VarLong 64 bit | 8.26 | 5.24 |

- Path reconstructs a path from an existing chain. The 8, 128 and 1,024 node cases run 60,000, 3,750 and 468 times per batch. Long paths amplify front insertion cost. Real mobs can spend most of their CPU on expansion and terrain evaluation.
- Unpack expands 4,096 entries per call and runs 4,096 times per batch. The first development run regressed at 13 bits in a general loop. The final version uses constant shifts. All rows show final measurements. Disk, generation and palette allocations are outside this loop.
- VarLong writes 600,000 values per batch to a reused 32-byte heap buffer. Single-byte values show no visible gain. Uniform random longs favor long encodings. The JIT may eliminate work in these loops, especially for single-byte values. Do not apply these timings to the whole Netty pipeline.
- To replay, substitute `Costs.java` for `Workload.java` in the commands below, run `Costs` without `color` and use `-Xms384m -Xmx384m`. See source for seed and batch sizes. Scheduling, JIT behavior and input distributions matter.

### Semantics and operation counts

| Scenario | Result | Outside this check |
|---|---|---|
| [Sensing](#pg-brainpaths) | 256 synthetic candidates, 3,514 → 256 distance calls, same visibility order | Plugins moving entities |
| [Collisions](#pg-collision) | 100,000 real method cases per endpoint with identical bytes | Live entity piles and movement |
| [Hoppers and redstone](#pg-hopperwire) | Matching digests for 1,024 inventories, 24 insertions and 20,736 dust connections per endpoint with in-memory neighbors and required stack data | Complete circuits and Bukkit events. Conduction branch tested synthetically |
| [Selection](wiki/en/chunks.md) | Radius 8 contains 289 square targets, 197 inside the circle and 148 excluding radius 4 | Disk latency and dependent chunks |
| [Packets and sections](#pg-networkio) | Before and after SHA-256 matched within each endpoint build | Real logins, protocol plugins, Anti-Xray and throughput |

### 6.0 archive · Allocations in real classes

Paper 26.4.1 #90 beta runtime classes, JDK 25.0.5.1, separate process per condition, 256 MiB initial and maximum heap, default JIT. The test builds 4,096 inputs from seed 12052026 and warms up with 12 rounds of 250,000 calls. Each of seven measured rounds invokes hashCode 1,000,000 times. The table reports median current-thread allocation. An accumulated hash is published to a volatile field and compared.

| Class | Original bytes per million | Core enabled | Matching checksum |
|---|---|---|---|
| `TextColor` | 40,000,000 | 0 | 91,349,474 |
| `Vec2` | 56,000,000 | 0 | -243,965,130 |

Each condition produced the same seven readings. Zero means no additional thread allocation was observed inside the measured loop. The measurement excludes warm-up, input construction, constant resolution, class loading, other threads and other server work. Actual call frequency and JIT behavior determine any server impact. These results do not cover other classes.

### Repeating the experiment

The source file `verify/Workload.java` needs the corresponding runtime classes and dependencies you are authorized to use. Set `PAPER_CP` to the combined classpath for the actual core, API and dependencies. Run from a built source tree in Bash. On Windows adjust variable syntax and use semicolons as classpath separators.

~~~sh
javac -proc:none -cp "$PAPER_CP" -d build/probe verify/Workload.java
java -Xms256m -Xmx256m -cp "build/probe:$PAPER_CP" Workload color
java -Xms256m -Xmx256m -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/probe:$PAPER_CP" Workload color
~~~

Repeat both java commands with `vec` in place of `color`. Check equal hashes and transformations of 0 before and at least 1 after. The test stops if ThreadMXBean allocation counters are unsupported. See `evidence/core/6.0.0/*.perf` for all seven readings.

### Semantics and scheduling

- `Faces.java` and `VerifyFaces.java` load original and transformed test loops with real server directions and Guava. Each endpoint, 1.21.11 #133 and 26.4.1 #90, passed 49 cases. A synthetic loop created one iterator in 10,000 invocations while the escaping method still returned fresh iterators.
- `HotPathsTest` compares 10,000 field combinations including null, NaN, signed zero and integer boundaries. A reference with side effects tests read order. `StreamsTest` checks short circuiting, custom list fallback and mismatched signatures. Event tests cover dynamic registration, veto, removal and spawn abort.
- `ProbeWindowTest` uses 289 complete targets, next-tick replies and a fixed clock. It finishes in 41 simulated ticks with a peak of 8 probes and 0 actual loads. `ChunkBrokerTest` shares one underlying API request among 64 waiters for the same target. Neither experiment measures disk latency.

### Deployment decision

1. Compare separate identical copies of Paper alone, the plugin alone and the plugin with Core. Then isolate one native option. Keep JVM, plugins, world, population and route constant and reverse the order.
2. Use [Paper spark](https://docs.papermc.io/paper/profiling/) to check relevant methods, allocation rates, GC time, P95/P99 and output. Core counters cannot show invocation frequency. Export reports before restarts because comparisons are in memory.
3. Check machine throughput, event vetoes and wait time. Record inconclusive results when changes stay within baseline variability. Roll back on regressions, lost vetoes or worse tail latency and keep a reproducible fixture. See the [field guide](wiki/en/fieldguide.md).

[Contents](#pg-toc) · [Read this page](wiki/en/performance.md)

---

<a id="pg-research"></a>

## Server optimization research and trade-offs

7.1 adds [200 callable operations and selective activation](wiki/en/compute.md). The service starts disabled. Existing 7.0 functionality remains independent. [Lithium’s hopper notes](https://github.com/CaffeineMC/lithium/blob/develop/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md) distinguish failed transfers from comparator side effects. M005 reuses only pure decisions. Reference methods illustrate use cases and do not imply server interception.

Source links pin commits and line ranges. Other branches or Paper builds may already include similar changes. No fork or mod installation is required. The review used public static files and product descriptions. No third-party plugin was run or paid binary inspected for this review.

### Code choices in 7.0

The new `research.tsv` records 30 pinned text files across six projects. The implementation was checked against local Paper classes. Commercial references remain limited to public information.

| Review | Adopted approach | Behavioral boundary |
|---|---|---|
| Leaf, Lithium and Moonrise entity paths | [Ranking, heap cleanup and bit sets](#pg-mob7) | Preserve tie order and collision shapes |
| C2ME, Moonrise and Lithium terrain | [Corner prefixes, sky light words and histograms](#pg-world7) | No third-party native code or changes to seeds and random calls |
| Paper, Leaf and Velocity data paths | [View differences, buffers and tags](#pg-network7) | Compare callback order and full output bytes |
| Lithium, Leaf and Paper collections, maps and ticks | [Local algorithms](#pg-foundation7) | Keep the queue and isolate viewer-specific pixels |

Previous work follows and is excluded from new feature totals.

### Source review for 6.0

The 6.0 research index `research-v6.tsv` lists 43 text snapshots across 12 projects, including commit, path, link and SHA-256. The 5.0 selection of 40 files across seven projects is in `research-v5.tsv`. Repositories can overlap. The reviewed third-party optimizers were studied as text only. Public descriptions of four commercial products do not establish how their private code works.

| Projects | Cost explored | Decision |
|---|---|---|
| Leaf and Lithium | Full sorting, repeated activity work and main-thread search | [Selection, lookup and reconstruction](#pg-brainpaths) preserve cadence and avoid handing a live world to workers |
| Moonrise, Leaf and TAB | Shape traversal, collision caches and player collision rules | [Local geometry work](#pg-collision) avoids reusing stale answers when entities, doors or pistons change shape |
| Paper, Lithium and WildChests | Large inventory scans, failed transfers and custom storage | [Eliminate scans only after proving the result or receiver type](#pg-hopperwire). Preserve cooldowns and custom behavior |
| [Alternate Current](https://github.com/SpaceWalkerRS/alternate-current/blob/556dff5cf130f35a58d43380b51b42a258fde0e9/README.md), Eigencraft and Lithium | Network propagation, redundant updates and repeated reads | A new propagation engine can change update order. [Local decisions](#pg-hopperwire) keep the selected engine |
| Chunky and ViewDistanceTweaks | Selection waste and overlapping player coverage | [Disk, ring and region traversal](wiki/en/chunks.md) keep the player view distance independent |
| Paper, Lithium and Leaf | Packed integers and repeated section ID conversions | [Constant shifts and call-local mapping](#pg-networkio) preserve generation, lighting, ticket and persistence paths |
| Velocity, PacketEvents, ProtocolLib and Paper | Fields, framing, interception and per-player changes | [Outbound writes](#pg-networkio) preserve protocol hooks and Anti-Xray. No final packet sharing across players |

Each topic links the source files. Actual Paper methods were also checked against the assumptions. Archived patches describe their pinned revision only. The following research continues from 5.0. Core retains the first three short-circuit cases. See the [feature catalog](wiki/en/features.md) for current functionality.

### Three short-circuit loops included in Core

`anyMatch` already stops at the first match. If the third entry matches, both paths call the predicate three times. The rewrite retains the original `invokedynamic` predicate and avoids setting up the sequential stream and terminal operation. Iterators and captures may still allocate, and the JIT may optimize the original path. Site counts cannot predict time saved per tick.

#### Iron golem detection

`GolemSensor.checkForNearbyGolem` reads the existing memory of nearby living entities. The first match ends the loop and the original method updates memory. Empty lists, missing memory and failed matches retain their original branches. The server still determines range, sensing interval and memory lifetime. [Leaf 0123 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0123-Remove-stream-in-GolemSensor.patch#L15-L30)

#### Enchantments and equipment slots

`Enchantment.matchingSlot` checks the slot groups in the current enchantment definition. The predicate captures `EquipmentSlot` and stops on the first match. Fixed stream setup can dominate short lists. Results are never carried across items or data pack reloads. [Leaf 0125 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0125-Remove-stream-in-matchingSlot.patch#L12-L24)

#### Deep sleep checks

Leaf combines counting with the requirement for a deep sleeper. PulseGuard changes only the second `anyMatch` in `SleepStatus.areEnoughDeepSleeping`. Filtering, counting, faux sleeping and percentage thresholds remain with the server in their original order. Reaching the count still requires the server’s real sleep check. [Leaf 0118 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0118-Remove-stream-and-double-iteration-in-enough-deep-sl.patch#L15-L35)

**Scope.** Class fingerprints, method signatures and consecutive instructions must match. Direct iteration is limited to `ArrayList`, selected JDK array-backed and immutable list implementations, two Guava immutable lists and fastutil `ObjectArrayList`. Other lists retain their own `stream()`. The source must remain stable during traversal. Tests use separate loaders to compare sleep fixtures with empty lists, early exits, misses, custom streams and exceptions. Villager and enchantment scenarios still need testing on the target server.

### Block positions and collision candidates

#### Offsets and zero distance

Fixed directions can use coordinate arithmetic, and direction vectors can store their components once. Moonrise calls `immutable()` at zero distance. Returning a mutable input directly could expose later changes. Check whether the target Paper build already inlines this arithmetic before measuring compiled performance. [lithium BlockPosMixin L31](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/BlockPosMixin.java#L31-L56) · [lithium DirectionMixin L16](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/DirectionMixin.java#L16-L42) · [Moonrise BlockPosMixin L18](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BlockPosMixin.java#L18-L46)

#### Lifetime of a random tick position

Leaf reuses a mutable cursor and makes immutable copies at selected cache insertions. Another patch reads the built-in registry directly. A cursor is safe only where it cannot escape. Cache keys, delayed jobs, callbacks and nested ticks may retain it. Registry substitution requires proof that worlds use the same data. [Leaf 0259 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0259-Reduce-optimiseRandomTick-new-BlockPos-instance-crea.patch#L12-L59) · [Leaf 0297 L11](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0297-Avoid-registry-access-lookup-on-every-random-tick.patch#L11-L18)

#### Filtering collisions by section

Lithium reuses the current chunk, skips all-air sections and accounts for protruding shapes. A yes/no query can stop at the first qualifying hit. Moonrise also narrows candidates by hard-collision flags and uses a floating-point tolerance. Ordinary plugins lack the complete section flags and entity index. Wall contact, boats and cross-section movement warrant particular testing. [lithium ChunkAwareBlockCollisionSweeper L90](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/movement/ChunkAwareBlockCollisionSweeper.java#L90-L138) · [lithium LithiumEntityCollisions L41](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/LithiumEntityCollisions.java#L41-L67) · [Moonrise EntityGetterMixin L33](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/EntityGetterMixin.java#L33-L65) · [Moonrise CollisionUtil L48](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/patches/collisions/CollisionUtil.java#L48-L58)

#### Lazy hand and descent state

Some shapes never inspect the held item or descent state. Lithium reads them on demand and stores them in the current collision context. Hand changes, sneaking or callbacks can make a lazy read differ from the construction snapshot. This requires a tightly bounded query lifetime. [lithium EntityCollisionContextMixin L59](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/shapes/lazy_shape_context/EntityCollisionContextMixin.java#L59-L115)

### Pathfinding, sensing and mob caps

#### Path types and neighbor hazards

Lithium separates a block’s path type from its effect on neighbors. A sweep can be skipped when all neighbors lie in one section known to be safe. Shulker boxes can depend on block entities, so unknown cases need a fallback. Purpur’s rail and stonecutter changes demonstrate fork-specific rules. Caching by material alone across worlds can yield wrong paths. [lithium BlockStatePathingCache L9](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/BlockStatePathingCache.java#L9-L20) · [lithium BlockStateBaseMixin L33](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/BlockStateBaseMixin.java#L33-L60) · [lithium WalkNodeEvaluatorMixin L36](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java#L36-L46) · [lithium PathNodeCache L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/PathNodeCache.java#L42-L97) · [Purpur WalkNodeEvaluator L3](https://github.com/PurpurMC/Purpur/blob/9a2b61991edfb47789868397d590a90e1d587ae5/purpur-server/minecraft-patches/sources/net/minecraft/world/level/pathfinder/WalkNodeEvaluator.java.patch#L3-L23)

#### Distance bounds for points of interest

Lithium computes lower bounds for pending sections and the next ring of chunks. A candidate can be returned once it is strictly closer than any unvisited region could be. Ties still depend on height, chunk and ordering. A different equidistant bed or job site can change villager ownership. This requires a complete index and occupancy checks. [lithium NearbyPointOfInterestStream L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L42-L62) · [lithium NearbyPointOfInterestStream L291](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L291-L311) · [lithium NearbyPointOfInterestStream L406](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L406-L423)

#### When sensing can stop early

Existence checks can stop at the first hit. AI that later consumes a full player list needs filtering, distance ordering and every eligible player. Leaf demonstrates both patterns. Mutability, equal-distance ordering and callback counts also matter. [Leaf 0122 L25](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0122-Remove-stream-in-PlayerSensor.patch#L25-L58) · [Leaf 0129 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0129-Remove-stream-in-MobSensor.patch#L16-L27)

#### Per-player mob caps and tracking lists

Leaf reuses same-world chunk data within a spawn pass but rereads the player tracker because callbacks may replace it between categories. Moonrise indexes objects by identity and fills removed slots with the last element. This avoids shifting the tail but needs another index and changes ordering. Ordered logic cannot adopt it directly. [Leaf 0315 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0315-Reuse-chunk-data-for-per-player-mob-caps.patch#L15-L45) · [Moonrise ReferenceList L43](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/common/list/ReferenceList.java#L43-L73)

### Items, recipes and allocation

#### Inventory traversal and menu synchronization

Leaf uses indexed loops for selected inventory scans and resets a shared item-copy supplier for menu listeners and remote synchronization. Fixed-size random-access lists suit indexed reads. A listener that reenters the menu or changes items may overwrite a shared supplier. Tests must compare client display, server stacks and event arguments. [Leaf 0166 L31](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0166-Remove-iterators-from-Inventory.patch#L31-L69) · [Leaf 0265 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0265-Reduce-AbstractContainerMenu-allocations.patch#L16-L29)

#### Exact recipe matches and deduplication

Paper distinguishes ordinary items from exact matches that also compare components. An older Forge branch in ModernFix interns equivalent ingredient values using custom equality. The transferable idea is to narrow candidates and then verify. Material names or hashes alone may substitute items with different components. Recipe registration, removal and data pack reloads must invalidate any index. [Paper 0030 L21](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L21-L77) · [Paper 0030 L389](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L389-L410) · [ModernFix IngredientValueDeduplicator L46](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/forge/recipe/IngredientValueDeduplicator.java#L46-L110)

#### Empty arrays, stationary vectors and blast resistance

Leaf addresses repeated zero-length arrays, stationary velocity vectors and unchanged blast resistance wrappers. The sharing conditions differ. Even empty arrays have observable identity, floating-point calculations may involve signed zero or non-finite values, and the explosion source callback must still run. Each substitution needs its own equivalence check. [Leaf 0039 L42](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0039-Reduce-array-allocations.patch#L42-L94) · [Leaf 0286 L10](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0286-reduce-computeSpeed-Vec3-allocations.patch#L10-L18) · [Leaf 0041 L35](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0041-Reduce-lambda-and-Optional-allocation-in-EntityBased.patch#L35-L47)

#### Data upgrades and error reporting

ModernFix returns unchanged data when no upgrade is required and defers fixer setup until an upgrade or schema lookup. Some startup cost moves to first use. A separate patch shortens recipe reload error output. The former needs first-load tests on older saves, and the latter can hide diagnostic stack traces. Neither demonstrates faster ordinary gameplay ticks. [ModernFix LazyDataFixer L22](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/dfu/LazyDataFixer.java#L22-L45) · [ModernFix RecipeManagerMixin L8](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/common/mixin/perf/datapack_reload_exceptions/RecipeManagerMixin.java#L8-L15)

### Chunk requests, saves and outbound packets

#### Recent requests and chunk tickets

Lithium packs position and requested status into a compact key, scans a small recent-request cache and attempts to avoid redundant tickets of sufficient level in the same tick. An absent result cannot satisfy a request that must create the chunk. Status, thread, world and ticket lifetime matter. A plugin’s persistent coordinate map cannot replace the ticket system. [lithium ServerChunkCacheMixin L21](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L21-L27) · [lithium ServerChunkCacheMixin L74](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L74-L116)

#### Heightmaps and client chunk packets

Leaf collects client-visible heightmaps in an `EnumMap` while retaining the backing-array clone. Paper also sanitizes block entity NBT before sending. Copies isolate packets from later world changes. Cross-player packet sharing would need to account for anti-xray views, recipient permissions, lighting revisions and plugin edits. Sharing final bytes blindly can deliver incorrect data. [Leaf 0308 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0308-Optimize-chunk-packet-construction.patch#L16-L43) · [Paper ClientboundLevelChunkPacketData L12](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch#L12-L19)

#### Block break progress and network flushing

Leaf reuses a block break progress packet while checking each recipient separately. Paper’s connection layer also handles readiness, extra packets, ordering and flush consolidation. Shared objects can reduce construction work while per-player bytes still need separate measurement. A packet listener that mutates a shared object may affect the next recipient. [Leaf 0056 L24](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0056-Reduce-block-destruction-packet-allocations.patch#L24-L46) · [Paper 0005 L57](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L57-L80) · [Paper 0005 L380](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L380-L394)

#### Save serialization and read-back validation

C2ME pre-encodes common NBT field names, manages off-heap buffers in a dedicated writer and offers optional read-back checks. Lower heap allocation brings costs for growth, release and error handling. Successful parsing still requires semantic comparison of block entities, scheduled ticks and world versions. Paper’s save format and writer remain untouched. [C2ME-fabric ChunkDataSerializer L88](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/ChunkDataSerializer.java#L88-L113) · [C2ME-fabric NbtWriter L49](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L49-L65) · [C2ME-fabric NbtWriter L533](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L533-L544) · [C2ME-fabric ValidationUtils L32](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/utils/ValidationUtils.java#L32-L50)

### Publicly described commercial approaches

Product pages describe advertised behavior. They cannot verify internal cache keys, locking, compatibility or speedup claims. The four examples below are comparisons only. No product code has been imported.

| Product | Public description | Behavior and cost to check |
|---|---|---|
| [CryoHoppers](https://builtbybit.com/resources/cryohoppers-ultra-fast-hoppers.114141/) | Batch transfers and direct movement along hopper chains to the destination. | Fewer intermediate transfers can change comparator signals, diversion and arrival ticks. Measure time per thousand items and intermediate slots. |
| [ProHopper](https://builtbybit.com/resources/prohopper-folia-support.82057/) | Server-wide hopper transfer interval changes. | Shorter intervals can increase work per second. Record throughput and CPU cost per item together. |
| [Custom Hopper](https://builtbybit.com/resources/custom-hopper-next-gen-collection.70524/) | Timed or instant collection across a chunk. | Dropped items may live for less time, while range and pickup priority change. Check water-based sorting and player pickup. |
| [VisibilityFirewall](https://builtbybit.com/resources/visibilityfirewall-anti-xray-anti-es.142310/) | Filters outgoing world and entity data based on direction and occlusion. | Visibility can differ by recipient. Testing occlusion and restoring visibility also cost CPU. Measure traffic and server time separately. |

### How to verify that less work is done

1. Keep the Paper build, Java options, plugins and world copy fixed. Change only the component under test, warm up, then alternate repeated runs. Check which sites actually matched when using Core.
2. For villagers record sensor calls, hit positions and memory. For enchantments compare each slot result. For sleep cover real sleepers, faux sleepers and mixed groups. Investigate any behavior change first.
3. At equal workload compare thread CPU time, allocated bytes, GC pauses and median and 95th-percentile tick time. For networking record recipients, encoded bytes and packet count separately.
4. Separate misses, empty lists, first hits and last hits. If the JIT already removed the original allocation, the rewrite may have no measurable benefit. Bytecode verification and live performance are separate findings.

[Contents](#pg-toc) · [Read this page](wiki/en/research.md)

---

<a id="pg-build"></a>

## Build and verification

Use the PulseGuard directory in the source archive as the project root. Requirements are JDK 25, Gradle 9.9.4 and Python 3.10 or later. Tests use JUnit and MockBukkit. The first build needs Maven Central and PaperMC. Normal installation only requires the compiled JARs.

### Build commands

~~~sh
gradle clean test jar coreClasses verifyExample
python verify/pack_core.py
python verify/check.py --jar build/libs/PulseGuard-7.1.0.jar
python verify/generate_compute.py --check
python verify/build_compute_pages.py --check
python verify/build_wiki.py wiki Wiki.html
python verify/build_readme.py wiki .
python verify/check_directions.py
~~~

- `build/libs/PulseGuard-7.1.0.jar` is the plugin and offline tool. `build/libs/PulseGuard-Core-7.0.0.jar` is optional. Packaging verifies the pinned digests of ASM, ASM Tree and ASM Analysis 9.9.1 from the Gradle cache and relocates them into a private namespace. The BSD notice is included.
- `verify/check.py` verifies pinned API and compilation dependencies and compares the plugin class by class. It does not check running worlds. Different compiler or dependency versions can affect fingerprints.
- `verify/build_wiki.py` turns paired Markdown files into one bilingual HTML file. Keep matching file names, heading levels and order across translations. Page order comes from `wiki/order.txt`.

### Reviewing Core changes

`src/core` contains the transformer and input/output fingerprints. Maintainers can use `verify/Inspect.java` to analyze local Paper core classes after reviewing the targeted code. `verify/Linkage.java` loads the listed classes in a separate JVM. This requires a legally obtained, verified Paper runtime and dependencies. The API or launcher alone is insufficient. No Minecraft, Paper server or other plugin artifacts are distributed.

`evidence/core` lists classes, methods, enum or event types, and JVM results for each build. Review control flow, locals, exceptions, stack maps, dynamic listeners and class loaders. Repeat tests with real plugin combinations. Changing fingerprints alone is insufficient to qualify a new build.

### Project scope and attribution

The plugin, Core, offline tool and Wiki can be inspected independently. They use [Java Instrumentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/package-summary.html), the [Paper API](https://jd.papermc.io/paper/) and [ASM](https://asm.ow2.io/). Synthetic test classes are excluded from the release JARs. This is an independent project with no official affiliation to Mojang, Microsoft or PaperMC.

### Synchronize Markdown and verify outputs

Edit the paired wiki pages, run both documentation scripts and check README, REFERENCE, OPERATIONS, TECHNICAL, CHANGELOG and their translations. README contains all topics. The handbooks collect relevant subsets. The source archive includes file-level references in evidence/research.tsv. See [allocation experiments](#pg-performance).

### Replaying implementation checks

Set `PAPER_CP` to a matching Paper implementation, API and runtime dependency classpath. This Unix-like shell example compares two binary outputs in a temporary directory. Windows uses a semicolon as classpath separator. Compare within a single build and dependency set.

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none --release 21 -cp "$PAPER_CP" -d "$probe_dir" verify/CodecProbe.java verify/TestPaths.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/plain.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` should move from `packet=0 chunk=0` to `packet=4 chunk=2`. `TestPaths` should show 12 checks and one path transformation. Run it again without the agent as well. See [geometry checks](#pg-collision) for `GeometryProbe` and [timing and allocation](#pg-performance) for `Costs` and `Workload`. On Windows run `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-7.0.0.jar`. Separate JVMs compare digests using in-memory blocks and containers without a world.

In `evidence/core` see `.check` for linkage, `.probe` for binary comparisons, `.paths` for node checks, `.cost` for timings and `*-hopper.compare` for the inventory and dust fixtures. These programs run separately from the plugin.

### Auditing the 51 entries

`verify/check_directions.py` checks 51 unique IDs in both Wiki languages and READMEs, deduplicates the inspected sites by ID and checks JVM linkage counts per build. Plugin tests cover P01–P03, P05 and P06 through merge order, pregeneration coordinates and resume points, cancellation and slot reuse, decorations and player rotation. The script verifies consistency of recorded evidence. Repeating bytecode checks requires matching server classes.

| Program | Isolated runtime class comparisons |
|---|---|
| `MobProbe` | 101,365 cases at each endpoint. See [entities](#pg-mob7) for inputs and mocked world state |
| `ProbeWorld` | 12 groups including 80,000 biome coordinates. W12 is absent on the old endpoint. See [world](#pg-world7) |
| `NetworkProbe` | 2,048 views, 195 ASCII cases, 131,072 enum cases and 512 NBT groups per endpoint. Another 65,536 rectangles on the newer one. See [network](#pg-network7) |
| `FoundationProbe` | 945 cuboids, 150,000 numeric and color inputs, 10,000 text cases, 5,000 queue cases and 5,806 weighted tickets, among others. Map pixels use synthetic tests. See [foundations](#pg-foundation7) |

Check the transformation counters as well as the matching outputs in `evidence/core/*-MobProbe.compare`, `*-ProbeWorld.compare` and `*.probe`. These checks did not start the Paper main loop. See [measurements](#pg-performance) for `MethodCosts` parameters, warmup and raw samples.

#### Static caller inspection

Use the project's ASM 9.9.1 dependency. In Bash set `ASM_JAR` to the ASM core library, `PAPER_IMPL` to the verified implementation JAR and `API_ID` to the api field in `evidence/core/release-report.json`. The program only parses bytes. Counts group overloads by name and may include interface dispatch that never executes. Reflection and external plugin calls are absent.

~~~sh
javac -proc:none --release 21 -cp "$ASM_JAR" -d build/probe verify/Callers.java
java -cp "build/probe:$ASM_JAR" Callers "$PAPER_IMPL" "evidence/core/$API_ID.txt"
~~~

### Offline verification for 7.1

`gradle verifyCompute` runs all four groups. `gradle verifyExample` compiles the example and compares 800 seeded inputs with the fallback. Service tests also cover bad settings, mismatches, registration, removal and rejection across 200 methods after close. Use `build/libs/PulseGuard-Checks-7.1.0.jar` offline only. The optional example is in `build/examples`. Keep the verifier outside plugins.

`evidence/compute/catalog.tsv` records 200 IDs, methods, both languages and reference methods. Edit the kernels and tests first, then run `python verify/generate_compute.py` and `python verify/build_compute_pages.py` before rebuilding the books. Repeat the measurements below from a built source checkout. On Windows use a semicolon for classpath separation.

~~~sh
java -ea -Xmx384m -jar build/libs/PulseGuard-Checks-7.1.0.jar build/libs/PulseGuard-7.1.0.jar M002,E017,W003,N014
java -ea -Xms384m -Xmx384m -cp "build/libs/PulseGuard-7.1.0.jar:build/libs/PulseGuard-Checks-7.1.0.jar" io.pulseguard.lab.WorldBench
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/build.md)

---
