# Entity decisions and path reconstruction
[简体中文](../zh-CN/brainpaths.md) · [English](../en/brainpaths.md)

These three changes in 6.0 run through [optional Core](core.md) when matching Paper classes first load. Check `/pulse core` and the [build and method index](sites.md). They operate independently of farm density, `farm.enabled` and `limits.idle-path-gap`. Disable any interventions that reduce path requests or spawning before measuring.

## Select visible items on demand

`NearestItemSensor.doTick` needs the closest eligible item in sight. Paper filters by range and pickup conditions, stably sorts every candidate by distance and tests visibility in order until one passes. The new implementation keeps the original query box, pickup test, sensing frequency and final memory update.

| Candidates | Action | Preserved behavior |
|---|---|---|
| Plain ArrayList with 0 or 1 entry | Return empty or test the sole candidate directly | An empty list still clears the memory |
| Plain ArrayList with 2–11 entries | Keep stable sorting | Small lists avoid heap arrays |
| Plain ArrayList with 12 or more entries | Evaluate squared distance once per item and heapify the original indices | Use Double.compare with original index as the tie breaker |
| Custom list or ArrayList subclass | Call that list's sort and iterator | Retain custom sorting behavior |

For n candidates and k visibility checks through the first match, heap construction and selective removal take O(n + k log n) work. The remaining candidates need no total ordering. A wall blocking the nearest item still causes the next closest candidate to be tested.

**Costs and limits.** This call creates two temporary arrays containing approximately 12n bytes of element data. Compare against sorting when inputs are almost ordered or most items are hidden. Positions and the candidate list must remain stable within this synchronous query, and distance evaluation must be side-effect-free. Retest custom forks that change distances or positions during sensing. No entity or visibility result survives the call.

## Look up Brain activity requirements once

`Brain.activityRequirementsAreMet` originally checked the HashMap for membership before retrieving requirements. Registered activities incurred two lookups. A single `getOrDefault` uses a private sentinel that cannot be a requirement set. Missing activities still return false, an empty set passes and an explicitly stored null retains the original exception. Each condition still calls checkMemory in order, so changes take effect on the next query.

Only duplicate lookups are removed. This leaves activity transitions, memory expiry, villager schedules, sensor cadence and behavior startup order intact.

## Reconstruct paths in linear time

After search completes, `PathFinder.reconstructPath` traces cameFrom links from the end to the start. Inserting each node at the front of an ArrayList shifts n(n−1)/2 existing references for a path of length n. Appending nodes and reversing the list once gives the original Path constructor the same order. At length 128 this replaces 8,128 front-insertion shifts with 128 appends and 64 swaps, plus normal list growth.

The change is confined to reconstruction. Targets, visit budgets, terrain costs, neighbor expansion, endpoints, node identity and the reached flag are preserved. A* expansion order and threading stay unchanged. A server dominated by search or short paths may see little benefit.

## Reproduction and acceptance

- Run `gradle test --tests io.pulseguard.core.BrainPathsTest` in the source tree. Original and transformed synthetic classes cover sight order, ties, empty lists, special floating-point values, custom lists, mutable activity requirements and paths up to 2,048 nodes.
- A deterministic test assigns key `(i × 97) % 256` to item i across 256 entries. The fourth visibility test succeeds. JDK 25 sorting evaluated distance 3,514 times and the heap 256 times. Both visited 0, 161, 66 and 227 in that order. These are invocation counts on one input, with no direct MSPT interpretation.
- Additional isolated tests used the real PathFinder classes in Paper 1.21.11 #133 and 26.4.1 #90. Each build passed 12 combinations both with and without Core, using lengths 1, 2, 127, 128, 1,024 and 2,048 with both reachability flags. All node orders, object identities, targets and flags matched expectations. No world was started and no mob movement was simulated.
- Clone a world and compare baseline and Core runs for pickup targets, time to first match, workstation changes, routes around walls, inaccessible targets and completed paths per second. Include visible, partially blocked, fully blocked and tied items. Record stacks, allocation rates, P99 and work completed.
- On behavior changes, stop Paper, remove the Core argument and restart. Keep the fixture and plugin list. `/pulse mode observe` only applies to automatic interventions. Loaded classes persist until restart.

## GitHub research and choices

- [Leaf's archived item sorting patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0235-Smart-sort-items-in-NearestItemSensor.patch#L23-L36) explores replacing comparison sorting. Here a local heap ordered by distance and index preserves first-visible selection.
- [Lithium's behavior requirement invalidation](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/memory_changes/BehaviorMixin.java), [behavior launch index](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/launch/BrainMixin.java) and [Leaf's memory modification counter](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0305-Lithium-Reduce-Brain-memories-lookup.patch) need coverage of all memory writes and invalidation paths. This implementation merges lookups within a call and retains no decisions across calls.
- [Leaf's asynchronous pathfinding](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0091-Petal-Async-Pathfinding.patch) coordinates pending results, callbacks and multiple AI consumers. Search remains synchronous here. Only post-search construction changes.
- [Lithium's secondary POI sensor](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/sensor/secondary_poi/SecondaryPoiSensorMixin.java) and [Leaf's version](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0049-Skip-secondary-POI-sensor-if-absent.patch) use profession requirements to omit scans. This release retains that sensor.
