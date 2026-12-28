# Server optimization research and trade-offs
[简体中文](../zh-CN/research.md) · [English](../en/research.md)

7.1 adds [200 callable operations and selective activation](compute.md). The service starts disabled. Existing 7.0 functionality remains independent. [Lithium’s hopper notes](https://github.com/CaffeineMC/lithium/blob/develop/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md) distinguish failed transfers from comparator side effects. M005 reuses only pure decisions. Reference methods illustrate use cases and do not imply server interception.

Source links pin commits and line ranges. Other branches or Paper builds may already include similar changes. No fork or mod installation is required. The review used public static files and product descriptions. No third-party plugin was run or paid binary inspected for this review.

## Code choices in 7.0

The new `research.tsv` records 30 pinned text files across six projects. The implementation was checked against local Paper classes. Commercial references remain limited to public information.

| Review | Adopted approach | Behavioral boundary |
|---|---|---|
| Leaf, Lithium and Moonrise entity paths | [Ranking, heap cleanup and bit sets](mob7.md) | Preserve tie order and collision shapes |
| C2ME, Moonrise and Lithium terrain | [Corner prefixes, sky light words and histograms](world7.md) | No third-party native code or changes to seeds and random calls |
| Paper, Leaf and Velocity data paths | [View differences, buffers and tags](network7.md) | Compare callback order and full output bytes |
| Lithium, Leaf and Paper collections, maps and ticks | [Local algorithms](foundation7.md) | Keep the queue and isolate viewer-specific pixels |

Previous work follows and is excluded from new feature totals.

## Source review for 6.0

The 6.0 research index `research-v6.tsv` lists 43 text snapshots across 12 projects, including commit, path, link and SHA-256. The 5.0 selection of 40 files across seven projects is in `research-v5.tsv`. Repositories can overlap. The reviewed third-party optimizers were studied as text only. Public descriptions of four commercial products do not establish how their private code works.

| Projects | Cost explored | Decision |
|---|---|---|
| Leaf and Lithium | Full sorting, repeated activity work and main-thread search | [Selection, lookup and reconstruction](brainpaths.md) preserve cadence and avoid handing a live world to workers |
| Moonrise, Leaf and TAB | Shape traversal, collision caches and player collision rules | [Local geometry work](collision.md) avoids reusing stale answers when entities, doors or pistons change shape |
| Paper, Lithium and WildChests | Large inventory scans, failed transfers and custom storage | [Eliminate scans only after proving the result or receiver type](hopperwire.md). Preserve cooldowns and custom behavior |
| [Alternate Current](https://github.com/SpaceWalkerRS/alternate-current/blob/556dff5cf130f35a58d43380b51b42a258fde0e9/README.md), Eigencraft and Lithium | Network propagation, redundant updates and repeated reads | A new propagation engine can change update order. [Local decisions](hopperwire.md) keep the selected engine |
| Chunky and ViewDistanceTweaks | Selection waste and overlapping player coverage | [Disk, ring and region traversal](chunks.md) keep the player view distance independent |
| Paper, Lithium and Leaf | Packed integers and repeated section ID conversions | [Constant shifts and call-local mapping](networkio.md) preserve generation, lighting, ticket and persistence paths |
| Velocity, PacketEvents, ProtocolLib and Paper | Fields, framing, interception and per-player changes | [Outbound writes](networkio.md) preserve protocol hooks and Anti-Xray. No final packet sharing across players |

Each topic links the source files. Actual Paper methods were also checked against the assumptions. Archived patches describe their pinned revision only. The following research continues from 5.0. Core retains the first three short-circuit cases. See the [feature catalog](features.md) for current functionality.

## Three short-circuit loops included in Core

`anyMatch` already stops at the first match. If the third entry matches, both paths call the predicate three times. The rewrite retains the original `invokedynamic` predicate and avoids setting up the sequential stream and terminal operation. Iterators and captures may still allocate, and the JIT may optimize the original path. Site counts cannot predict time saved per tick.

### Iron golem detection

`GolemSensor.checkForNearbyGolem` reads the existing memory of nearby living entities. The first match ends the loop and the original method updates memory. Empty lists, missing memory and failed matches retain their original branches. The server still determines range, sensing interval and memory lifetime. [Leaf 0123 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0123-Remove-stream-in-GolemSensor.patch#L15-L30)

### Enchantments and equipment slots

`Enchantment.matchingSlot` checks the slot groups in the current enchantment definition. The predicate captures `EquipmentSlot` and stops on the first match. Fixed stream setup can dominate short lists. Results are never carried across items or data pack reloads. [Leaf 0125 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0125-Remove-stream-in-matchingSlot.patch#L12-L24)

### Deep sleep checks

Leaf combines counting with the requirement for a deep sleeper. PulseGuard changes only the second `anyMatch` in `SleepStatus.areEnoughDeepSleeping`. Filtering, counting, faux sleeping and percentage thresholds remain with the server in their original order. Reaching the count still requires the server’s real sleep check. [Leaf 0118 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0118-Remove-stream-and-double-iteration-in-enough-deep-sl.patch#L15-L35)

**Scope.** Class fingerprints, method signatures and consecutive instructions must match. Direct iteration is limited to `ArrayList`, selected JDK array-backed and immutable list implementations, two Guava immutable lists and fastutil `ObjectArrayList`. Other lists retain their own `stream()`. The source must remain stable during traversal. Tests use separate loaders to compare sleep fixtures with empty lists, early exits, misses, custom streams and exceptions. Villager and enchantment scenarios still need testing on the target server.

## Block positions and collision candidates

### Offsets and zero distance

Fixed directions can use coordinate arithmetic, and direction vectors can store their components once. Moonrise calls `immutable()` at zero distance. Returning a mutable input directly could expose later changes. Check whether the target Paper build already inlines this arithmetic before measuring compiled performance. [lithium BlockPosMixin L31](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/BlockPosMixin.java#L31-L56) · [lithium DirectionMixin L16](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/DirectionMixin.java#L16-L42) · [Moonrise BlockPosMixin L18](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BlockPosMixin.java#L18-L46)

### Lifetime of a random tick position

Leaf reuses a mutable cursor and makes immutable copies at selected cache insertions. Another patch reads the built-in registry directly. A cursor is safe only where it cannot escape. Cache keys, delayed jobs, callbacks and nested ticks may retain it. Registry substitution requires proof that worlds use the same data. [Leaf 0259 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0259-Reduce-optimiseRandomTick-new-BlockPos-instance-crea.patch#L12-L59) · [Leaf 0297 L11](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0297-Avoid-registry-access-lookup-on-every-random-tick.patch#L11-L18)

### Filtering collisions by section

Lithium reuses the current chunk, skips all-air sections and accounts for protruding shapes. A yes/no query can stop at the first qualifying hit. Moonrise also narrows candidates by hard-collision flags and uses a floating-point tolerance. Ordinary plugins lack the complete section flags and entity index. Wall contact, boats and cross-section movement warrant particular testing. [lithium ChunkAwareBlockCollisionSweeper L90](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/movement/ChunkAwareBlockCollisionSweeper.java#L90-L138) · [lithium LithiumEntityCollisions L41](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/LithiumEntityCollisions.java#L41-L67) · [Moonrise EntityGetterMixin L33](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/EntityGetterMixin.java#L33-L65) · [Moonrise CollisionUtil L48](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/patches/collisions/CollisionUtil.java#L48-L58)

### Lazy hand and descent state

Some shapes never inspect the held item or descent state. Lithium reads them on demand and stores them in the current collision context. Hand changes, sneaking or callbacks can make a lazy read differ from the construction snapshot. This requires a tightly bounded query lifetime. [lithium EntityCollisionContextMixin L59](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/shapes/lazy_shape_context/EntityCollisionContextMixin.java#L59-L115)

## Pathfinding, sensing and mob caps

### Path types and neighbor hazards

Lithium separates a block’s path type from its effect on neighbors. A sweep can be skipped when all neighbors lie in one section known to be safe. Shulker boxes can depend on block entities, so unknown cases need a fallback. Purpur’s rail and stonecutter changes demonstrate fork-specific rules. Caching by material alone across worlds can yield wrong paths. [lithium BlockStatePathingCache L9](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/BlockStatePathingCache.java#L9-L20) · [lithium BlockStateBaseMixin L33](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/BlockStateBaseMixin.java#L33-L60) · [lithium WalkNodeEvaluatorMixin L36](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java#L36-L46) · [lithium PathNodeCache L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/PathNodeCache.java#L42-L97) · [Purpur WalkNodeEvaluator L3](https://github.com/PurpurMC/Purpur/blob/9a2b61991edfb47789868397d590a90e1d587ae5/purpur-server/minecraft-patches/sources/net/minecraft/world/level/pathfinder/WalkNodeEvaluator.java.patch#L3-L23)

### Distance bounds for points of interest

Lithium computes lower bounds for pending sections and the next ring of chunks. A candidate can be returned once it is strictly closer than any unvisited region could be. Ties still depend on height, chunk and ordering. A different equidistant bed or job site can change villager ownership. This requires a complete index and occupancy checks. [lithium NearbyPointOfInterestStream L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L42-L62) · [lithium NearbyPointOfInterestStream L291](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L291-L311) · [lithium NearbyPointOfInterestStream L406](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L406-L423)

### When sensing can stop early

Existence checks can stop at the first hit. AI that later consumes a full player list needs filtering, distance ordering and every eligible player. Leaf demonstrates both patterns. Mutability, equal-distance ordering and callback counts also matter. [Leaf 0122 L25](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0122-Remove-stream-in-PlayerSensor.patch#L25-L58) · [Leaf 0129 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0129-Remove-stream-in-MobSensor.patch#L16-L27)

### Per-player mob caps and tracking lists

Leaf reuses same-world chunk data within a spawn pass but rereads the player tracker because callbacks may replace it between categories. Moonrise indexes objects by identity and fills removed slots with the last element. This avoids shifting the tail but needs another index and changes ordering. Ordered logic cannot adopt it directly. [Leaf 0315 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0315-Reuse-chunk-data-for-per-player-mob-caps.patch#L15-L45) · [Moonrise ReferenceList L43](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/common/list/ReferenceList.java#L43-L73)

## Items, recipes and allocation

### Inventory traversal and menu synchronization

Leaf uses indexed loops for selected inventory scans and resets a shared item-copy supplier for menu listeners and remote synchronization. Fixed-size random-access lists suit indexed reads. A listener that reenters the menu or changes items may overwrite a shared supplier. Tests must compare client display, server stacks and event arguments. [Leaf 0166 L31](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0166-Remove-iterators-from-Inventory.patch#L31-L69) · [Leaf 0265 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0265-Reduce-AbstractContainerMenu-allocations.patch#L16-L29)

### Exact recipe matches and deduplication

Paper distinguishes ordinary items from exact matches that also compare components. An older Forge branch in ModernFix interns equivalent ingredient values using custom equality. The transferable idea is to narrow candidates and then verify. Material names or hashes alone may substitute items with different components. Recipe registration, removal and data pack reloads must invalidate any index. [Paper 0030 L21](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L21-L77) · [Paper 0030 L389](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L389-L410) · [ModernFix IngredientValueDeduplicator L46](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/forge/recipe/IngredientValueDeduplicator.java#L46-L110)

### Empty arrays, stationary vectors and blast resistance

Leaf addresses repeated zero-length arrays, stationary velocity vectors and unchanged blast resistance wrappers. The sharing conditions differ. Even empty arrays have observable identity, floating-point calculations may involve signed zero or non-finite values, and the explosion source callback must still run. Each substitution needs its own equivalence check. [Leaf 0039 L42](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0039-Reduce-array-allocations.patch#L42-L94) · [Leaf 0286 L10](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0286-reduce-computeSpeed-Vec3-allocations.patch#L10-L18) · [Leaf 0041 L35](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0041-Reduce-lambda-and-Optional-allocation-in-EntityBased.patch#L35-L47)

### Data upgrades and error reporting

ModernFix returns unchanged data when no upgrade is required and defers fixer setup until an upgrade or schema lookup. Some startup cost moves to first use. A separate patch shortens recipe reload error output. The former needs first-load tests on older saves, and the latter can hide diagnostic stack traces. Neither demonstrates faster ordinary gameplay ticks. [ModernFix LazyDataFixer L22](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/dfu/LazyDataFixer.java#L22-L45) · [ModernFix RecipeManagerMixin L8](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/common/mixin/perf/datapack_reload_exceptions/RecipeManagerMixin.java#L8-L15)

## Chunk requests, saves and outbound packets

### Recent requests and chunk tickets

Lithium packs position and requested status into a compact key, scans a small recent-request cache and attempts to avoid redundant tickets of sufficient level in the same tick. An absent result cannot satisfy a request that must create the chunk. Status, thread, world and ticket lifetime matter. A plugin’s persistent coordinate map cannot replace the ticket system. [lithium ServerChunkCacheMixin L21](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L21-L27) · [lithium ServerChunkCacheMixin L74](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L74-L116)

### Heightmaps and client chunk packets

Leaf collects client-visible heightmaps in an `EnumMap` while retaining the backing-array clone. Paper also sanitizes block entity NBT before sending. Copies isolate packets from later world changes. Cross-player packet sharing would need to account for anti-xray views, recipient permissions, lighting revisions and plugin edits. Sharing final bytes blindly can deliver incorrect data. [Leaf 0308 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0308-Optimize-chunk-packet-construction.patch#L16-L43) · [Paper ClientboundLevelChunkPacketData L12](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch#L12-L19)

### Block break progress and network flushing

Leaf reuses a block break progress packet while checking each recipient separately. Paper’s connection layer also handles readiness, extra packets, ordering and flush consolidation. Shared objects can reduce construction work while per-player bytes still need separate measurement. A packet listener that mutates a shared object may affect the next recipient. [Leaf 0056 L24](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0056-Reduce-block-destruction-packet-allocations.patch#L24-L46) · [Paper 0005 L57](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L57-L80) · [Paper 0005 L380](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L380-L394)

### Save serialization and read-back validation

C2ME pre-encodes common NBT field names, manages off-heap buffers in a dedicated writer and offers optional read-back checks. Lower heap allocation brings costs for growth, release and error handling. Successful parsing still requires semantic comparison of block entities, scheduled ticks and world versions. Paper’s save format and writer remain untouched. [C2ME-fabric ChunkDataSerializer L88](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/ChunkDataSerializer.java#L88-L113) · [C2ME-fabric NbtWriter L49](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L49-L65) · [C2ME-fabric NbtWriter L533](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L533-L544) · [C2ME-fabric ValidationUtils L32](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/utils/ValidationUtils.java#L32-L50)

## Publicly described commercial approaches

Product pages describe advertised behavior. They cannot verify internal cache keys, locking, compatibility or speedup claims. The four examples below are comparisons only. No product code has been imported.

| Product | Public description | Behavior and cost to check |
|---|---|---|
| [CryoHoppers](https://builtbybit.com/resources/cryohoppers-ultra-fast-hoppers.114141/) | Batch transfers and direct movement along hopper chains to the destination. | Fewer intermediate transfers can change comparator signals, diversion and arrival ticks. Measure time per thousand items and intermediate slots. |
| [ProHopper](https://builtbybit.com/resources/prohopper-folia-support.82057/) | Server-wide hopper transfer interval changes. | Shorter intervals can increase work per second. Record throughput and CPU cost per item together. |
| [Custom Hopper](https://builtbybit.com/resources/custom-hopper-next-gen-collection.70524/) | Timed or instant collection across a chunk. | Dropped items may live for less time, while range and pickup priority change. Check water-based sorting and player pickup. |
| [VisibilityFirewall](https://builtbybit.com/resources/visibilityfirewall-anti-xray-anti-es.142310/) | Filters outgoing world and entity data based on direction and occlusion. | Visibility can differ by recipient. Testing occlusion and restoring visibility also cost CPU. Measure traffic and server time separately. |

## How to verify that less work is done

1. Keep the Paper build, Java options, plugins and world copy fixed. Change only the component under test, warm up, then alternate repeated runs. Check which sites actually matched when using Core.
2. For villagers record sensor calls, hit positions and memory. For enchantments compare each slot result. For sleep cover real sleepers, faux sleepers and mixed groups. Investigate any behavior change first.
3. At equal workload compare thread CPU time, allocated bytes, GC pauses and median and 95th-percentile tick time. For networking record recipients, encoded bytes and packet count separately.
4. Separate misses, empty lists, first hits and last hits. If the JIT already removed the original allocation, the rewrite may have no measurable benefit. Bytecode verification and live performance are separate findings.
