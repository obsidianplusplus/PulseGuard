# Hoppers and redstone dust
[简体中文](../zh-CN/hopperwire.md) · [English](../en/hopperwire.md)

These four changes target item sorters, storage rooms and long dust circuits. Each decision lasts for one method call. There is no inventory, position or signal cache to invalidate between ticks. The server keeps its transfer sizes, cooldowns and selected redstone update order.

## Enable and check

Follow the [Core installation guide](core.md) to place `-javaagent:PulseGuard-Core-6.0.0.jar` before `-jar` and restart the server. The plugin alone leaves these methods unchanged. Let a hopper move items, place and power dust, then check `/pulse core`. The names below identify the changes in the [site list](sites.md) and verification results. A fork or a different redstone engine may bypass a method. A successful match says nothing about how often the server uses it.

| Identifier | Work avoided | Example workload |
| --- | --- | --- |
| `hopper getFullState mixedSlots` | Stops scanning once the inventory state is known | A full first slot and an empty second slot |
| `hopper tryMoveInItem receiverScan` | Skips a scan used only to calculate a receiving hopper’s cooldown | A hopper feeding an empty chest or a barrel with empty leading slots |
| `wire getIncomingWireSignal conductorDecision` | Tests each adjacent block for conduction once and constructs the upper position on demand | Flat lines, steps and lines with a ceiling |
| `wire getConnectionState isolatedDot` | Reuses the four computed connections and defers the old shape check | Placing or removing dust and changing adjacent blocks |

## Hoppers

### Stop when the hopper has items and still has space

Paper distinguishes empty, partially filled and full inventories. It already returns early when an item follows an empty slot. Core handles the opposite order. After a full stack followed by an empty slot, the inventory has an item and free space. The existing partial return is now safe to take. For items with a stack limit of 64, `[64, 0, 0, 0, 0]` needs two emptiness tests instead of five. Entirely full or empty inventories still need the last slot. Loot unpacking, individual stack limits and the actual slot selection stay in place.

### Scan the receiving inventory only when needed

`tryMoveInItem` checks whether the destination was empty before moving an item. In the matched code the result only affects the cooldown of a receiving block hopper. Core verifies this is the sole use and checks that the destination variable is never reassigned before it. It skips that specific `Container.isEmpty()` call only for an exact stock single chest, trapped chest, barrel, shulker box, dispenser or dropper class with no pending loot table. All other callers still get the original emptiness test.

Receiving hoppers, compound double chests, minecarts, custom inventories, subclasses and blocks with a pending loot table use the original method. Insertion rules, stack copies, placement, merges, cooldown updates, change notifications and Bukkit events stay in place. When the first slot is occupied the original scan is cheap, and the extra type checks can offset the savings. Measure that case separately.

## Redstone dust

### Choose the upper or lower route from one conductor test

Each horizontal direction keeps its same-level signal check. A nonconducting neighbor goes straight to the original lower check, avoiding both a repeated conductor test and construction of the position above the central wire. A conducting neighbor needs the upper position. If the ceiling blocks the route, that direction is finished. Otherwise the evaluator checks for dust on top of the neighbor as usual. With four nonconducting neighbors the test fixture reduces adjacent conductor checks from eight to four and central upper position constructions from four to zero.

This assumes a stable answer from Paper’s conductor predicate for the same state, world and position while evaluating one direction. The transformation preserves direction order, world reads, attenuation and maximum comparisons. Even a signal of 15 leaves subsequent world reads intact at chunk boundaries. A different redstone implementation that computes its own signal may rarely run this method.

### Check the previous dot shape only when isolated

Core keeps a reference to the original state while the server computes climbing and horizontal connections. The old dot shape matters only when both the north–south and east–west axes have no connections. Reusing those two existing results avoids checking `isDot` again on the updated state. An isolated dot stays a dot. An isolated cross still follows the original line completion rules. Straight lines, corners and climbs keep the server’s `SIDE` and `UP` semantics. Expect little benefit in a field of isolated dots.

## Validation and rollback

The automated tests execute original and rewritten Java fixtures for 1,024 five-slot combinations, 256 pairs of old and new connection masks, 32 conductor layouts and receiver fallback paths. Each mask records whether a side connects. It cannot establish equivalence for every climbing state or plugin event. The operation counts above describe fixtures. Server MSPT requires a separate comparison.

1. Copy the same world. Hold the Paper build, plugins, redstone implementation, hopper settings and player positions constant. Warm up each run with and without Core. Compare spark main-thread samples, MSPT distributions and item totals over equal intervals.
2. Include full stacks before empty slots, different stack limits, double chests, hopper chains, unopened loot chests and custom inventories with filters. Record per-tick transfers, cooldowns and comparator strength. If the server already fires transfer events, cancel one transfer with a listener and verify counts on both sides and the event order.
3. Toggle dots and crosses, then add corners, climbs, a ceiling, a drop and a chunk boundary to the same circuit. Use repeaters and observers to record per-tick power and pulses. Compare all four connections and the update sequence. Repeat if another agent changes conductor predicates or stock inventories.
4. On a mismatch, stop the server, remove the `-javaagent` argument and restart. Keep a small reproducer world, build number and both configurations. Plugin reloads cannot restore loaded classes.

## Research sources

- [Paper’s hopper patch](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0031-Optimize-Hoppers.patch#L119-L160) shows the original three-state scan and the path taken by a full stack followed by an empty slot.
- [Lithium’s inventory assumptions](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md#L2-L16) cover single-item insertion tests, modification counters and cache invalidation. Keeping Paper’s stack copies and insertion tests avoids relying on third-party plugins to update counters.
- [WildChests’ inventory implementation](https://github.com/BG-Software-LLC/WildChests/blob/b9befa1711482e5fb379008923c73583462ae73c/src/main/java/com/bgsoftware/wildchests/objects/chests/WChest.java#L339-L357) supports recipe filters and slots across pages. A chest appearance alone is insufficient to apply the stock chest shortcut.
- [Lithium’s redstone calculations](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/block/redstone/RedstoneWirePowerCalculations.java#L139-L184) choose the upper or lower path by conductivity. Core reuses the decision while retaining Paper’s own world reads.
- [Paper’s Eigencraft patch](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0012-Eigencraft-redstone-implementation.patch) shows a separate propagation implementation. Keep the server’s redstone setting fixed while measuring signal calculation and shape updates independently.

## Scope of real method comparisons

For each of Paper 1.21.11 #133 and 26.4.1 #90 we ran separate JVMs with the default implementation and release Core JAR. Each build covered 1,024 five-slot inventories, four insertions into each of six container types and 20,736 combinations of 1,296 initial dust states and 16 horizontal neighbor masks. All three ordered result digests matched within each build. See [replay instructions](build.md).

An in-memory proxy supplied neighbors. The 26.4.1 fixture also filled in the stone stack limit in memory. Real methods covered `getFullState`, `tryMoveInItem` and `getConnectionState`. The conductor branch in `getIncomingWireSignal` uses synthetic tests. This did not exercise live worlds or third-party inventory events.
