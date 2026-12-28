# Inventories, redstone and collisions · 50
[简体中文](../zh-CN/machineops.md) · [English](../en/machineops.md)

Read the [compute service contract](compute.md) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/MechanicsKernels.java` and tests in `verify/lab/MechanicsCheck.java`.

Browse · [Entities, paths and villages](entityops.md) · [Chunks, terrain and lighting](worldops.md) · [Packets, NBT and interfaces](networkops.md)

## M001 – M010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M001 | Hopper slot pairing · `firstTransfer` | Intersect permitted receiver masks in source order. Up to 64 slots per side. | `HopperBlockEntity.hopperPush` |
| M002 | Stack insertion plan · `planInsertion` | Fill partial stacks then empty slots in two scans. Supply exact component identities and capacity. | `AbstractContainerMenu.moveItemStackTo` |
| M003 | Bulk withdrawal · `bulkWithdrawal` | Resolve an entire demand vector in one pass. Return no plan if stock is short. | `Inventory.removeItem` |
| M004 | Comparator suffix repair · `repairFullness` | Reuse the exact float prefix before the earliest changed slot. Preserve addition order. | `AbstractContainerMenu.getRedstoneSignalFromContainer` |
| M005 | Failed transfer reuse · `feasibilityRuns` | Reuse only consecutive failed pure feasibility checks. Revisions cover both inventories, rules and side. Never skip events. | `HopperBlockEntity.tryMoveItems` |
| M006 | Drag allocation · `dragShares` | Iterate selected slots only. Cap each equal share independently and return sparse deltas. | `AbstractContainerMenu.clicked` |
| M007 | Crafter tiers · `crafterSlots` | Intersect fill tiers with admission bits for batches of minimum-slot requests. | `CrafterBlockEntity.smallerStackExist` |
| M008 | Ingredient rejection · `recipeCandidates` | Discard recipes requiring absent tags through an inverted index. Confirm survivors separately. | `RecipeManager.getRecipeFor` |
| M009 | Pattern orientation · `shapedMatch` | Crop occupied bounds and test both orientations in one pass. Up to 64 ingredient IDs. | `ShapedRecipe.matches` |
| M010 | Flexible craft count · `craftLimit` | Evaluate Hall constraints on up to 12 slots for interchangeable inputs across crafts. | `StackedItemContents.getBiggestCraftableStack` |

### Call signatures

~~~java
// M001
int firstTransfer(int[] kinds, long sources, long open, long[] accept);
// M002
Insertion planInsertion(int[] ids, int[] space, int kind, int amount);
// M003
int[] bulkWithdrawal(int[] ids, int[] amounts, int[] demand);
// M004
float[] repairFullness(float[] prefixes, int start, int[] counts, int[] capacities);
// M005
boolean[] feasibilityRuns(long[] revisions, IntPredicate allowed);
// M006
int[] dragShares(long selected, int[] room, int carried);
// M007
int[] crafterSlots(long[] tiers, long[] acceptable);
// M008
long[] recipeCandidates(long[] active, long[][] needs, BitSet present);
// M009
boolean shapedMatch(int[] cells, int width, long[] pattern, int columns, boolean mirror);
// M010
int craftLimit(long[] choices, int[] counts, int cap);
~~~

## M011 – M020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M011 | Furnace horizon · `smeltWindow` | Advance fixed-recipe projections to the next fuel, input or output boundary. Supply usable burn steps, not raw lit ticks. | `AbstractFurnaceBlockEntity.serverTick` |
| M012 | Fuel selection · `fuelCost` | Split fuel counts into binary bundles for minimum overshoot in a bounded subset sum. | `AbstractFurnaceBlockEntity.getBurnDuration` |
| M013 | Potion composition · `brewBatch` | Compose a fixed brewing chain once per distinct starting potion. | `BrewingStandBlockEntity.doBrew` |
| M014 | Stonecutter grouping · `stonecutOrder` | Group dense input IDs by stable counting distribution without comparison sorting. | `RecipeManager.stonecutterRecipes` |
| M015 | Craft dependencies · `materialCost` | Aggregate shared recipe dependencies in reverse topological order for acyclic unit yields. | `StackedItemContents.canCraft` |
| M016 | Steady wire strength · `dustLevels` | Propagate from high to low using strength buckets on a fixed graph. Steady state only. | `RedstoneWireEvaluator.getIncomingWireSignal` |
| M017 | Feedback groups · `feedbackGroups` | Locate strongly connected feedback circuits in two iterative passes on directed edges. | `CollectingNeighborUpdater.runUpdates` |
| M018 | Pulse envelope · `unionPulses` | Merge high intervals sorted by start without materializing a per-tick array. | `RepeaterBlock.getDelay` |
| M019 | Torch window · `burnoutIndex` | Count toggles in an inclusive sliding window per torch. Report the earliest threshold hit. | `RedstoneTorchBlock.isToggledTooFrequently` |
| M020 | Piston displacement order · `reorderPush` | Copy three ranges once to reorder a push chain after collision. | `PistonStructureResolver.reorderListAtCollision` |

### Call signatures

~~~java
// M011
Smelt smeltWindow(int duration, int progress, int usableBurnSteps, int inputs, int room, int ticks);
// M012
int fuelCost(int[] values, int[] counts, int demand);
// M013
int[] brewBatch(int[] bottles, int[][] transforms);
// M014
int[] stonecutOrder(int[] input, int kinds);
// M015
long[] materialCost(int[] goals, int[][] components, int[][] quantities);
// M016
int[] dustLevels(int[][] out, int[] sources);
// M017
int[] feedbackGroups(int[][] forward);
// M018
long[] unionPulses(long[] starts, long[] ends);
// M019
int burnoutIndex(long[] ticks, int[] torches, long window, int threshold);
// M020
int[] reorderPush(int[] order, int pivot, int tail);
~~~

## M021 – M030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M021 | Sticky closure · `stickyClosure` | Expand at most 64 prefiltered attachment nodes in bit frontiers. Reject blocked or oversized pushes. | `PistonStructureResolver.addBranchingBlocks` |
| M022 | Tick stream merge · `mergeTicks` | Merge presorted sub-tick streams with a heap of heads and stable source ties. | `LevelTicks.collectTicks` |
| M023 | Comparator transfer · `comparatorTable` | Compile all signal inputs starting at the last locked node. Static transfer only. | `ComparatorBlock.calculateOutputSignal` |
| M024 | Other-source maximum · `otherPower` | Use the two largest strengths to answer every self-exclusion query in linear time. | `SignalGetter.getBestNeighborSignal` |
| M025 | Sensor planning · `sensorCapacity` | Find optimal ideal sensor intake with cooldown successors and suffix DP. Planning only. | `SculkSensorBlock.activate` |
| M026 | Beacon foundations · `beaconCenters` | Intersect shifted foundation rows for all beacon candidates on up to four complete layers. | `BeaconBlockEntity.updateBase` |
| M027 | Tripwire links · `linkedHooks` | Find the next hook by set bit and validate the entire span in a 64-cell row. | `TripWireHookBlock.calculateState` |
| M028 | Earliest update per position · `earliestUpdates` | Reduce coalescible requests by due time, priority and original order per position. | `LevelChunkTicks.schedule` |
| M029 | Rail circuit · `railCircuit` | Use two cursors for cycle entry and length on a deterministic track in constant extra space. | `RailState.connectTo` |
| M030 | Plate inverse thresholds · `plateThresholds` | Invert integer ceilings into minimum counts for all analog levels in an integer model. | `WeightedPressurePlateBlock.getSignalStrength` |

### Call signatures

~~~java
// M021
long stickyClosure(long initial, long[] attached, long blocked, int limit);
// M022
int[] mergeTicks(long[][] streams);
// M023
int[] comparatorTable(int[] sides, boolean[] subtract, int[] locked);
// M024
int[] otherPower(int[] strengths);
// M025
long sensorCapacity(long[] ticks, int[] power, int cooldown);
// M026
long[] beaconCenters(long[][] levels, int width);
// M027
long linkedHooks(long hooks, long string, int distance);
// M028
int[] earliestUpdates(long[] position, long[] due, int[] priority);
// M029
int[] railCircuit(int[] successor, int start);
// M030
int[] plateThresholds(int capacity);
~~~

## M031 – M040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M031 | Collision pairs · `boxPairs` | Sweep sorted integer extents and stop testing disjoint half-open boxes. | `CollisionUtil.getCollisions` |
| M032 | Layer meshing · `meshLayer` | Extend bit runs into disjoint solid plates on a full-cell layer. | `DiscreteVoxelShape.forAllBoxes` |
| M033 | Face coverage · `uncoveredSpan` | Compute uncovered width from two sorted interval sets without rasterization. | `Shapes.mergedFaceOccludes` |
| M034 | Cell ray · `voxelRay` | Trace a center ray with integer boundary comparisons. Corner-only side hits are excluded. | `BlockGetter.traverseBlocks` |
| M035 | Lane clipping · `clipLanes` | Binary search prefiltered blocking planes for multiple positive motions. | `Shapes.collide` |
| M036 | Box contact · `contactTime` | Intersect axis time intervals with early disjoint rejection. Contact counts as a hit. | `AABB.collidedAlongVector` |
| M037 | Clearance steps · `stepHeight` | Jump above excluded intervals in floor order to find a feasible step. | `Entity.collectCandidateStepUpHeights` |
| M038 | Cuboid difference · `subtractBox` | Partition integer cuboid difference into at most six disjoint pieces. | `Shapes.join` |
| M039 | Projected area · `shadowArea` | Sweep box boundaries on compressed coordinates for exact horizontal union area. | `VoxelShape.toAabbs` |
| M040 | Landing slabs · `landings` | Mask each capped column and use its highest solid bit for full-cube landings. | `VoxelShape.max` |

### Call signatures

~~~java
// M031
void boxPairs(Box[] boxes, LongConsumer pair);
// M032
List<Box> meshLayer(long[] solid);
// M033
long uncoveredSpan(int[] a, int[] b, int width);
// M034
int voxelRay(boolean[] solid, int width, int from, int to);
// M035
int[] clipLanes(int[] planes, int[] origins, int limit);
// M036
double contactTime(Box moving, Box obstacle, int dx, int dy, int dz);
// M037
int stepHeight(int[] ceilings, int[] floors, int height, int maxStep);
// M038
List<Box> subtractBox(Box a, Box cut);
// M039
long shadowArea(Box[] boxes);
// M040
int[] landings(long[] columns, int[] limits);
~~~

## M041 – M050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M041 | Drop distance · `slopeDistance` | Reverse a fixed passability graph from all drains to share shortest slope distances. | `FlowingFluid.getSlopeDistance` |
| M042 | Fluid sources · `sourcePairs` | Combine cardinal source masks and supplied support rules for two-neighbor eligibility. | `FlowingFluid.sourceNeighborCount` |
| M043 | Spill elevation · `spillLevels` | Priority flood from an open perimeter for minimum escape elevations on a static grid. | `FlowingFluid.getSpread` |
| M044 | Sponge footprint · `spongeReach` | Expand masked waves within one 64-cell plane for a candidate-only sponge footprint. | `SpongeBlock.removeWaterBreadthFirstSearch` |
| M045 | Flow gradient · `flowGradients` | Compute each shared height difference once for both endpoints of an integer flow field. | `FlowingFluid.getFlow` |
| M046 | Farmland hydration · `irrigated` | Expand sparse water into horizontal intervals and union neighboring bit rows on merged water layers. | `FarmlandBlock.randomTick` |
| M047 | Dripstone runs · `dripLengths` | Skip consecutive spike runs from tips for the longest valid segment per 64-layer column. | `PointedDripstoneBlock.findStalactiteTipAboveCauldron` |
| M048 | Support ordering · `detachOrder` | Produce child-first removal order from remaining child counts. Reject support cycles. | `SupportType.isSupporting` |
| M049 | Crop crowding · `crowdedCrops` | Shift crop rows to identify diagonal and dual-axis crowding without random draws. | `CropBlock.getGrowthSpeed` |
| M050 | Sorter availability · `pipelineReady` | Advance each stage by arrival events instead of idle ticks in a one-way virtual sorter. | `HopperBlockEntity.applyCooldown` |

### Call signatures

~~~java
// M041
int[] slopeDistance(int[][] upstream, int[] drains, int max);
// M042
long[] sourcePairs(long[] sources, long[] eligible);
// M043
int[] spillLevels(int[] bed, int width);
// M044
long spongeReach(long wet, int width, int height, int origin, int depth);
// M045
long[] flowGradients(int[] surface, int width);
// M046
boolean[] irrigated(boolean[] water, int width, int r);
// M047
int[] dripLengths(long[] tips, long[] spikes);
// M048
int[] detachOrder(int[] support);
// M049
long[] crowdedCrops(long[] crop);
// M050
long[] pipelineReady(long[] arrivals, int[] periods, long[] firstOpen);
~~~
