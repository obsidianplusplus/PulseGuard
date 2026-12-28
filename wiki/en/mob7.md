# Entities, paths, voxels and transfers
[简体中文](../zh-CN/mob7.md) · [English](../en/mob7.md)

These 13 mechanisms ship in the `mob` group of [Core](core.md). They require no changes to sensing, pathfinding, collision or hopper frequency. For earlier mechanisms see [sensing and reconstruction](brainpaths.md), [collision geometry](collision.md) and [hoppers and redstone](hopperwire.md).

## Sensing and attributes

| ID | Work changed | Constraints and cost |
|---|---|---|
| M01 | The two visible and invisible ID sets in `Sensing` start at an expected size of two. Small target groups use smaller resident arrays and have less storage to clear | The same two fastutil sets clear every tick. Dense groups may need extra resizes on first use. Visibility expires on schedule |
| M02 | For plain ArrayLists of 32 through 65,536 entries, `NearestLivingEntitySensor.doTick` computes one distance key per candidate, stably merges indices and applies permutation cycles to the original list. Already sorted input exits early | All candidates remain visible to later AI. Equal keys retain encounter order. Double.compare handles signed zero and NaN. Temporary storage is at most about 16n bytes plus headers. Short, custom or oversized lists use the original sort |
| M03 | After reading the base value, `AttributeInstance.calculateValue` goes straight to the original sanitizer if the operation map is empty. This bypasses three modifier loops | Existing categories with empty contents still take the general path. Attribute bounds, dirty flags, synchronization and modifier order remain intact |

The 6.0 nearby-item sensor can stop after finding a single visible item. M02 must provide a complete ordered list of living entities for later memory queries. Watch scratch allocation for large, almost sorted groups. Test forks that change positions during a sort or give the distance function side effects separately.

## Path search and neighbor evaluation

| ID | Method | Work saved and limits |
|---|---|---|
| M04 | `PathFinder.findPath` candidate selection | Resolve each stateless comparator chain once at first use. Reached paths rank by length. Other paths rank by distance to target and then length. Keeps the original comparator functions and tie order. No node reuse between searches |
| M05 | `BinaryHeap.clear` in the open set | Release references from slots 1 through size−1 of the previous active range. Slot zero stays intact to preserve the existing peek result on an empty heap. This adds clearing writes and other references can still retain chains |
| M06 | `WalkNodeEvaluator.checkNeighbourBlocks` hazard classification | Extract damage, fire, lava, water and caution mappings from the verified original method. Index only these immutable relationships by enum ordinal. Preserve order and first hit across the 24 neighbor reads. Unrecognized classes stay original |
| M07 | `WalkNodeEvaluator.hasCollisions` cache misses | Bind a callback to each evaluator and obtain the AABB from fastutil's lookup key. This avoids capturing a fresh box per candidate. Keep the original map and collision call with no cross-world answers |

Search budgets, costs and path acceptance remain unchanged. For M05 measure retained heap and clearing time. Savings from M07 depend on whether the JIT eliminated the old allocations.

## Collision shapes and movement

- **M08　Voxel range fill**. `BitSetDiscreteVoxelShape.withFilledBounds` uses BitSet ranges for a valid volume, complete slabs or contiguous Z rows. A solid 16 × 16 × 16 volume needs one range operation, which still writes individual machine words. Original bounds remain intact. Invalid coordinates and potentially overflowing indices fall back to the old loop.
- **M09　Column boundaries**. `DiscreteVoxelShape.firstFull` and `lastFull` share a column search. Bitset shapes on the Z axis use forward or reverse set-bit scans and clamp answers to the queried column. Empty columns return depth or zero. Other axes, depth below eight, unsafe indices and potentially sparse scans extending over 1,024 extra bits keep the cell loop.
- **M10　Vector projection**. For two stock vectors `Vec3.projectedOn` computes squared axis length once and combines the two scale allocations. Each component still multiplies by the dot product first and the reciprocal second to preserve rounding. A zero axis returns the original axis object. Subclasses keep their virtual calls.

## Hoppers and drops

- **M11　Linear slots**. `HopperBlockEntity.isFullContainer` reads ordinary containers by index, avoiding flat slot table lookup, indirection and temporary arrays for oversized inventories. Sided inventories still call `getSlotsForFace` and preserve face, duplicates and order. Return at the first available slot as before.
- **M12　Intake overlap**. `HopperBlockEntity.entityInside` combines translation with strict overlap testing. Stock boxes need no temporary moved box. Merely touching the boundary remains outside. Custom boxes keep their original calls. Intake shape, transfers, cooldowns and event entry points stay intact.
- **M13　Dropped item filter**. `ItemEntity.areMergable` checks the original item-type predicate first. Different items skip count and maximum stack component reads. Matching types still perform capacity and component checks, potentially repeating the type test. Benchmark homogeneous piles separately.

## Experiments and rollback

Run the real Paper classes with registries on 1.21.11 #133 and 26.4.1 #90. All ordered result digests matched within each build before and after this group. `verify/MobProbe.java` bootstraps registries only. The fixture supplies missing stack limits for four items in memory when needed. No player worlds are opened.

| Measurement | Original | With this group |
|---|---|---|
| Initial integer array slots in both sight sets combined | 66 | 10 |
| Distance calls for a fixed full ranking of 500 entries | 7,162 | 500 |
| Direct node references in a cleared 512-entry heap | 512 | 1 |

Each endpoint covered 101,365 cases across 13 permutations, six base attributes, 40 short searches, five heaps, 1,600 shapes, 48,000 column boundary pairs, 25,000 projections, 25,000 intake overlaps, 629 capacity checks and 1,072 merge checks. Ranking and intake directly exercised the extracted computations. Searches checked result selection outside a full AI loop. Separate in-memory contexts checked 10,000 real neighbor evaluations and 2,000 collision cache calls per endpoint. Ten distinct boxes required ten callbacks in each case. These counts cannot predict server MSPT.

Prepare `PAPER_CP` as in the [build instructions](build.md). Use two JVMs with the same build. On Windows the classpath separator is a semicolon. Compare the `RESULT` rows in order. `WORK` rows measure operation counts. Also check `/pulse core` and the [site list](sites.md) at runtime.

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/mob-probe verify/MobProbe.java
java -Xverify:all -cp "build/mob-probe:$PAPER_CP" MobProbe false
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/mob-probe:$PAPER_CP" MobProbe true
~~~

On staging copies, compare obstructions, equal-distance targets, modified attributes, different ground hazards, hopper faces and item components. Add `-Dpulseguard.core.disable=mob` before `-jar` and restart to isolate this group. Every affected class stays original, potentially disabling other changes in that class too.

## Source comparisons

- Leaf's [sight expiry](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0183-Use-direct-iteration-on-Sensing.tick.patch), [attribute updates](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0146-optimize-attribute.patch) and [archived living entity ordering](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0169-Smart-sort-entities-in-NearestLivingEntitySensor.patch) explore caching, dirty attributes and ranking. These changes keep the original expiration and synchronization rules and merge sorted indices stably.
- Lithium's [path evaluation](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java), [hopper storage](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/HopperBlockEntityMixin.java) and [experimental item merging](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/experimental/entity/item_entity_merging/ItemEntityMixin.java) illustrate ways to narrow searches and avoid rescanning. Core keeps the original world access, inventory callbacks and entity selection entry points.
- Moonrise's [shape data cache](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/DiscreteVoxelShapeMixin.java) and [bitset traversal](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BitSetDiscreteVoxelShapeMixin.java) illustrate the underlying layout. The new range fill and column queries use the existing bitset.
