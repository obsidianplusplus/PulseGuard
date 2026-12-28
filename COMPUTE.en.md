# PulseGuard 7.1.0 · 200 compute operations

[简体中文](COMPUTE.md) · [English](COMPUTE.en.md)　/　[Wiki HTML](Wiki.html#en/compute) · [Wiki Markdown](wiki/en/compute.md)

[Paper performance toolkit](README.en.md) · [Command and settings reference](REFERENCE.en.md) · [Operator handbook](OPERATIONS.en.md) · [Technical handbook](TECHNICAL.en.md) · [Release notes](CHANGELOG.en.md)

<a id="pg-toc"></a>

## Contents

1. [200 compute operations in 7.1](#pg-compute)
2. [Entities, paths and villages · 50](#pg-entityops)
3. [Chunks, terrain and lighting · 50](#pg-worldops)
4. [Packets, NBT and interfaces · 50](#pg-networkops)
5. [Inventories, redstone and collisions · 50](#pg-machineops)

<a id="pg-compute"></a>

## 200 compute operations in 7.1

**All 200 start disabled.** The main plugin exposes `ComputeEngine`. A consuming plugin replaces its own scans, sorts, planning or encoding with selected methods. Only an explicit caller using verified, enabled operations changes that workload. Servers without callers can leave the service off. No new Paper methods are patched automatically.

| Group | Count | Examples |
|---|---|---|
| [E001–E050 Entities](#pg-entityops) | 50 | Shared routes, memory filters, targeting, villages and trading |
| [W001–W050 Worlds](#pg-worldops) | 50 | Chunk demand, dependencies, palettes, structures and lighting previews |
| [N001–N050 Networking](#pg-networkops) | 50 | Codecs, audience differences, NBT, registries, recipes and interfaces |
| [M001–M050 Machines](#pg-machineops) | 50 | Transfers, ingredient matching, steady circuits, collision batches and fluids |

Three-digit IDs identify the 7.1 service. Two-digit IDs like M02 refer to [previously integrated 7.0 changes](wiki/en/directions.md). Counts remain separate. The service needs no Core. The startup agent remains at 7.0.0. Related class and method names in Paper 26.4.1 #90 are context only.

### Trying the four example integrations

1. Keep backups of your world, plugins and settings. Stop a staging copy, replace the main plugin with `plugins/PulseGuard-7.1.0.jar` and leave `PulseGuard-Checks-7.1.0.jar` in the server root. The verifier executes the supplied JAR. Use only trusted project artifacts.
2. Optionally copy `examples/PulseGuardComputeExample.jar` into `plugins` on staging. The player command `/pgsnapshot` requires `pgexample.snapshot`, defaulting to OP. Record fallback output before enabling the service.
3. Run this command offline from the server root using the server's Java version. It checks all 200 operations. Only after success does it print an argument for the requested IDs.

~~~sh
java -ea -Xmx384m -jar PulseGuard-Checks-7.1.0.jar plugins/PulseGuard-7.1.0.jar M002,E017,W003,N014
~~~

4. Put the complete printed `-Dpulseguard.compute=…` before `-jar`. Restart and confirm four operations registered. Repeat on stable inputs. M002 estimates space for an extra stack, E017 finds the nearest players by mode, W003 finds complete neighborhoods of loaded chunks and N014 selects nearby players. The example checks world and visibility, moves no items and forces no chunk loads. The remaining 196 require explicit consumers.
5. Replace the final argument with a comma-separated list of uppercase IDs or `all`. Start with the IDs your plugin uses. The verification value binds the exact JAR, Java feature release and selection. Generate a fresh value after any change. Stale, malformed or duplicate selections leave the service off while the plugin continues to run. This checks configuration freshness, not authenticity. If a loader rewrites the JAR, check the actual file and [mapping documentation](https://docs.papermc.io/paper/dev/userdev/).
6. Never retain old arguments after failed verification. Remove the compute argument and restart to disable. Old service references reject subsequent calls. `/pulse reload` does not toggle it. Core has its [own rollback](wiki/en/core.md).

### Integration for plugin authors

Use the main JAR as a compile-only dependency and declare `depend: [PulseGuard]`, or isolate optional access behind a bridge like `examples/ComputeExample.java`. Do not bundle service classes. The example below requires reciprocal graph edges. Rebuild after obstacle changes.

~~~java
ComputeEngine api = Bukkit.getServicesManager().load(ComputeEngine.class);
if (api == null || !api.available("E001")) return fallback.get();
try {
    return api.routeIslands(links);
} catch (IllegalStateException disabled) {
    return fallback.get();
}
~~~

- Read the service and world on the main thread and process stable snapshots. Keep callbacks pure. Callers own output buffers. Stage encoded writes and commit only after success to prevent duplicate sends.
- Planning models use limited inputs. Combat, trajectory, fluid, furnace and circuit previews must preserve real events, permissions and world updates. Revalidate state before acting. Never use unbounded player input as array sizes or search limits.
- Compare item totals, event order, packet bytes and P95/P99 MSPT. No multiplayer load test has been run.

### Isolated comparisons

JDK 25.0.5.1, fixed 384 MiB heap. Three processes, six warmup rounds and eleven alternating measurements each. Median of process medians including allocation and checksums. Excludes snapshot collection and service lookup. See `evidence/compute/world-*.txt` for readings.

| Scenario | Reference ns/op | Kernel ns/op |
|---|---|---|
| W001 · 192² chunks, 4 requests | 101,321.9 | 107,268.8 |
| W001 · Same area, 512 requests | 349,903.1 | 85,396.9 |
| W012 · 16,384 silent snapshot writes | 641,516.7 | 67,400.0 |
| W029 · 96² grid, 128 targets | 1,612,837.5 | 186,987.5 |

**Sparse W001 was slower** because the grid scan outweighed the saving. Use W012 only where intermediate writes are unobservable. Never coalesce redstone events with it. The remaining 197 operations have no individual timings. See [build and replay](wiki/en/build.md) and [previous measurements](wiki/en/performance.md).

[Contents](#pg-toc) · [Read this page](wiki/en/compute.md)

---

<a id="pg-entityops"></a>

## Entities, paths and villages · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/EntityKernels.java` and tests in `verify/lab/EntityCheck.java`.

Browse · [Chunks, terrain and lighting](#pg-worldops) · [Packets, NBT and interfaces](#pg-networkops) · [Inventories, redstone and collisions](#pg-machineops)

### E001 – E010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E001 | Route components · `routeIslands` | Union bidirectional static links to reject disconnected routes. Rebuild when traversal rules change | `PathFinder.findPath` |
| E002 | Binary cost search · `actionCosts` | Use deque ends for zero and unit edges instead of heap updates. Only valid for binary costs | `PathFinder.distance` |
| E003 | Shared next-hop map · `sharedNextHop` | Reverse BFS from goals answers all origins on unit edges. Ties follow discovery order | `PathNavigation.createPath` |
| E004 | Landmark lower bounds · `landmarkBounds` | Combine exact landmark distances for admissible goal bounds. Ignore missing cells and invalidate when the undirected graph changes | `PathFinder.getBestH` |
| E005 | Route displacement runs · `displacementRuns` | Store run endpoints and indices of equal integer displacement vectors. Reconstruct all steps before executing actions | `Path.getNodePos` |
| E006 | Clearance envelopes · `routeWidths` | A max heap computes bottleneck widths for many body sizes in one traversal. Caller certifies edge widths | `WalkNodeEvaluator.isNeighborValid` |
| E007 | Certified shortcut selection · `shortcutPlan` | Backward dynamic programming minimizes hops on certified forward shortcuts. Links must preserve required interactions | `PathNavigation.followThePath` |
| E008 | Replan overlap · `routeOverlap` | A prefix failure table finds suffix-prefix overlap in linear time. Node IDs must encode relevant action state | `Path.sameAs` |
| E009 | Patrol forecast · `patrolStates` | Binary lifting forecasts many steps in a deterministic patrol model. Only for plans without intermediate side effects | `Path.advance` |
| E010 | Loop-erased walks · `eraseDetours` | A node-position stack erases loops in linear time. Repeated states must be interchangeable without required stops | `PathNavigation.trimPath` |

#### Call signatures

~~~java
// E001
int[] routeIslands(int[][] links);
// E002
int[] actionCosts(int[][] links, int[][] cost, int source);
// E003
int[] sharedNextHop(int[][] incoming, int[] goals);
// E004
int[] landmarkBounds(int nodes, int[][] distances, int goal);
// E005
int[] displacementRuns(int[] x, int[] y, int[] z);
// E006
int[] routeWidths(int[][] links, int[][] widths, int source);
// E007
int[] shortcutPlan(int[][] forward);
// E008
int routeOverlap(int[] previous, int[] next);
// E009
int[] patrolStates(int[] successor, int[] starts, long[] steps);
// E010
int[] eraseDetours(int nodes, int[] walk);
~~~

### E011 – E020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E011 | Goal reservation · `reserveGoals` | Reserve up to 64 resource flags per goal in priority order. Only eligible non-preempting goals | `GoalSelector.goalContainsAnyFlags` |
| E012 | Parallel brain selection · `matchingMemories` | Represent agents as bit columns per memory, testing required and forbidden slots for up to 64 registered agents together | `Behavior.hasRequiredMemories` |
| E013 | Memory lifetime sweep · `liveMemories` | Sweep sorted starts and expiries to answer ordered population queries over half-open lifetimes | `Brain.forgetOutdatedMemories` |
| E014 | Cyclic schedule compilation · `dailySchedule` | Fill transition intervals once for direct tick lookup. Requires short, piecewise constant cyclic schedules | `Brain.updateActivityFromSchedule` |
| E015 | Weighted draws without replacement · `behaviorDraws` | A Fenwick tree resolves tickets and removes chosen weights. Requires a fresh valid ticket per draw without replacement | `ShufflingList.shuffle` |
| E016 | Shared visibility decisions · `firstVisible` | Memoize requested visibility checks across preference lists for one unchanged observer with identical rules | `NearestVisibleLivingEntities.findClosest` |
| E017 | Nearest per need · `nearestByNeed` | Visit only qualifying need bits and retain the first nearest per need. Up to 64 needs share one origin | `NearestVisibleLivingEntities.findAll` |
| E018 | Bounded threat ranking · `topThreats` | Keep a bounded heap for top integer scores, retaining encounter order on ties. Suited to small result limits | `TargetingConditions.test` |
| E019 | Integer view wedge · `inSightCone` | Test a closed 90-degree wedge by dot and cross products. Excludes zero offset and requires integer magnitudes at most one billion | `LookControl.setLookAt` |
| E020 | Sight history spans · `rememberSightings` | Extend positive observation runs by a fixed lifetime and union overlapping spans. Applicable to fixed-duration timelines | `Sensor.rememberPositives` |

#### Call signatures

~~~java
// E011
BitSet reserveGoals(long[] flags, long occupied);
// E012
long matchingMemories(long cohort, long[] present, int[] required, int[] forbidden);
// E013
int[] liveMemories(long[] starts, long[] expiries, long[] samples);
// E014
int[] dailySchedule(int period, int[] keys, int[] activities);
// E015
int[] behaviorDraws(int[] weights, long[] tickets);
// E016
int[] firstVisible(int identities, int[][] priority, IntPredicate visible);
// E017
int[] nearestByNeed(long[] qualified, long[] distanceSquared, int needs);
// E018
int[] topThreats(int[] scores, int limit);
// E019
BitSet inSightCone(int faceX, int faceZ, int[] dx, int[] dz);
// E020
BitSet rememberSightings(BitSet positives, int ticks, int hold);
~~~

### E021 – E030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E021 | Immunity hit increments · `immunityDeltas` | Track start and peak to calculate hit increments in one pass. Integer simulation with fixed windows and incremental excess damage only | `LivingEntity.hurtServer` |
| E022 | Rolling combat peak · `strongestRecentHit` | A monotone queue tracks peak hits over a trailing interval. Requires ordered timestamps and keeps the earliest tie | `CombatTracker.recordDamage` |
| E023 | Projectile motion powers · `flightPreview` | Square an affine motion transform for long unobstructed flights with constant drag and impulse. Approximate visualization only | `AbstractArrow.tick` |
| E024 | Piercing hit sequence · `piercingOrder` | Filter previously pierced and duplicate IDs in contact order. Stop at the first caller-certified blocking contact | `AbstractArrow.hitTargetsOrDeflectSelf` |
| E025 | Effect dominance frontier · `effectFrontier` | Discard dominated effects in descending lifetime order. Requires one effect kind with simultaneous starts and no refresh | `MobEffectInstance.downgradeToHiddenEffect` |
| E026 | Wear threshold lookup · `breakEvents` | Search cumulative wear for each first break event. Items must share resolved wear with no repairs | `LivingEntity.handleEquipmentChanges` |
| E027 | Reverse survival threshold · `requiredHealth` | Propagate required health backward instead of simulating every start. Deltas are resolved and healing has a fixed cap | `LivingEntity.heal` |
| E028 | Planar intercept preview · `aimPreview` | Solve the quadratic for the earliest nonnegative intercept. Only for constant-speed, gravity-free visualization, never hit decisions | `Projectile.getMovementToShoot` |
| E029 | Cooldown planning table · `attackBudget` | Reuse smaller damage thresholds to minimize total action delay. Independent repeatable attacks with fixed damage and delay only | `Player.attack` |
| E030 | Projectile origin chains · `ultimateOwners` | Memoize shared ownership tails without recursion. Resolve a fixed ownership snapshot and report cycles as unknown | `Projectile.getEffectSource` |

#### Call signatures

~~~java
// E021
int[] immunityDeltas(long[] ticks, int[] hits, long period);
// E022
int[] strongestRecentHit(long[] ticks, int[] hits, long duration);
// E023
Motion flightPreview(double position, double velocity, double drag, double impulse, long ticks);
// E024
int[] piercingOrder(int[] contacts, BitSet previous, BitSet blockedAt, int limit);
// E025
int[] effectFrontier(int[] power, long[] ttl);
// E026
int[] breakEvents(int[] wear, int[] durability);
// E027
int requiredHealth(int[] deltas, int maxHealth);
// E028
double aimPreview(double x, double z, double vx, double vz, double speed);
// E029
long[] attackBudget(int[] damage, int[] delay, int maxHealth);
// E030
int[] ultimateOwners(int[] parent);
~~~

### E031 – E040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E031 | Passenger subtree intervals · `passengerRanges` | Flatten a riding forest without recursion for contiguous descendant ranges. Reject cyclic mounts | `Entity.getIndirectPassengers` |
| E032 | Greedy XP denominations · `orbCounts` | Divide by descending denominations ending in one for greedy XP counts. Does not coalesce award events | `ExperienceOrb.getExperienceValue` |
| E033 | Orb candidate chains · `orbCandidateLinks` | Link candidates by XP and ID residue in encounter order. Recheck distance, liveness and events | `ExperienceOrb.scanForMerges` |
| E034 | Spawn energy cutoff · `passesSpawnPotential` | Preserve accumulation order and stop after the cap is exceeded. Requires positive squared distances and nonnegative charges | `PotentialCalculator.getPotentialEnergyChange` |
| E035 | Local cap projection · `localSpawnPlan` | Project single-category room once per distinct observer. Offline model with any observer below cap admitting the candidate | `LocalMobCapCalculator.canSpawn` |
| E036 | Spawn distance bands · `spawnBand` | Project observer spheres onto a scanline and subtract inner coverage. Integer nearest-distance checks only | `NaturalSpawner.isRightDistanceToPlayerAndSpawnPoint` |
| E037 | Breathing forecast · `airHorizon` | Skip constant-rate spans and locate the first negative air tick. Requires known rates and a fixed refill cap | `LivingEntity.decreaseAirSupply` |
| E038 | Pickup deadline planning · `pickupWindows` | Sweep unlock times with an expiry heap to schedule one item per opportunity. Planning only, earliest deadline first | `ItemEntity.playerTouch` |
| E039 | Breeding pair allocation · `crossFamilyPairs` | Offset contiguous family groups to build a maximum distinct-family pairing in linear time. Prefilter all other breeding conditions | `Animal.canMate` |
| E040 | Observer distance pruning · `closestObserver` | Search outward from a binary split, pruning by horizontal distance. Requires integer coordinates in one world and observers sorted by X | `Mob.checkDespawn` |

#### Call signatures

~~~java
// E031
MountOrder passengerRanges(int[] vehicle);
// E032
long[] orbCounts(long xp, int[] values);
// E033
int[] orbCandidateLinks(int[] values, int[] ids, int modulus);
// E034
boolean passesSpawnPotential(double[] charges, double[] squared, double cap);
// E035
BitSet localSpawnPlan(int[] room, int[][] players);
// E036
BitSet spawnBand(int size, int[] x, int[] dy, int[] dz, int minRadius, int maxRadius);
// E037
long airHorizon(int air, int maxAir, int[] rates, int[] lengths);
// E038
int[] pickupWindows(long[] unlock, long[] expires, long[] opportunities);
// E039
int[] crossFamilyPairs(int[] family);
// E040
int[] closestObserver(Point[] sorted, Point[] mobs);
~~~

### E041 – E050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E041 | Two-price trade sweep · `firstAffordable` | Sweep the first cost and query prefix minima by second cost. Match item types and components first. Original offer order breaks ties | `MerchantOffers.getRecipeFor` |
| E042 | Fixed-stock purchases · `stockPlan` | Buy in bulk in ascending price order to maximize units within budget. Requires interchangeable goods and fixed prices | `MerchantOffer.getUses` |
| E043 | Reputation decay jumps · `gossipAfterDays` | Compare against the last retained day before computing remaining values directly. Requires fixed daily decay without transfers | `GossipContainer.decay` |
| E044 | Sorted gossip transfer · `mergeRumors` | Merge sorted unique subject-topic keys and retain the larger value after a fixed loss. Incoming rumors must already be sampled | `GossipContainer.transferFrom` |
| E045 | Reachable bed assignment · `assignBeds` | Use augmenting paths for maximum distinct-bed assignment. Requires verified reachable beds. No POI claims are made | `VillagerMakeLove.takeVacantBed` |
| E046 | Meeting site radius · `meetingSite` | Precompute eight projection extrema to minimize the worst Manhattan distance. Does not account for traversal constraints | `Raid.moveRaidCenterToNearbyVillageSection` |
| E047 | Incremental raid health · `raidHealth` | Maintain a running total from absolute member updates. Fixed roster, integer health units and zero for departures | `Raid.getHealthOfLivingRaiders` |
| E048 | Wave strength partition · `wavePeak` | Binary search the feasible peak using greedy partitions. Ordered, nonnegative custom encounter plans only | `Raid.spawnGroup` |
| E049 | Streaming site sampling · `sampleSite` | Reservoir sample eligible records without collecting matches. One dedicated RNG draw per match and duplicates count separately | `PoiManager.getRandom` |
| E050 | Bounded food combinations · `foodTotals` | Binary-split the stock and shift a word of attainable food totals. Supports zero through 63 points without consuming items | `Villager.eatUntilFull` |

#### Call signatures

~~~java
// E041
int[] firstAffordable(int[] a, int[] b, int[] hasA, int[] hasB);
// E042
int[] stockPlan(int[] prices, int[] available, long budget);
// E043
int[] gossipAfterDays(int[] levels, int[] loss, int floor, long days);
// E044
Rumor[] mergeRumors(Rumor[] existing, Rumor[] incoming, int cost, int floor);
// E045
int[] assignBeds(int beds, int[][] choices);
// E046
int meetingSite(Point[] residents, Point[] choices);
// E047
long[] raidHealth(int[] initial, int[] member, int[] health);
// E048
long wavePeak(int[] strength, int waves);
// E049
int sampleSite(int[] candidates, IntPredicate usable, IntUnaryOperator nextInt);
// E050
long foodTotals(int[] value, int[] stock);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/entityops.md)

---

<a id="pg-worldops"></a>

## Chunks, terrain and lighting · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/WorldKernels.java` and tests in `verify/lab/WorldCheck.java`.

Browse · [Entities, paths and villages](#pg-entityops) · [Packets, NBT and interfaces](#pg-networkops) · [Inventories, redstone and collisions](#pg-machineops)

### W001 – W010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W001 | Overlapping chunk demand · `requestCoverage` | Accumulate four corner deltas per request on a bounded dense grid. | `ChunkHolderManager.addTicketAndLoadWithRadius` |
| W002 | Ticket level propagation · `ticketLevels` | Two scans propagate minimum levels across an unobstructed eight-neighbor field. | `ChunkHolderManager.performTicketUpdates` |
| W003 | Neighborhood readiness · `completeCenters` | Slide per-column missing counts across square dependencies. Outside cells are absent. | `ChunkTaskScheduler.checkNeighbour` |
| W004 | Conflict-free job lanes · `stripeLanes` | Reuse the earliest ending lane for independent interval jobs on one row. | `ChunkTaskScheduler.scheduleChunkTask` |
| W005 | Rolling world snapshot · `moveWindow` | Copy overlapping rows and sample only new cells when old data remains valid. | `RegionizedPlayerChunkLoader.updatePlayer` |
| W006 | Minimum chunk leases · `leaseStarts` | Start a fixed lease at each first uncovered access time in a sorted trace. Plans only, never alters tickets. | `ChunkHolderManager.addTicketAtLevel` |
| W007 | Dependency invalidation · `dirtyDependents` | Visit each reachable item once through shared and cyclic dependency links. | `ChunkHolderManager.addChangedStatuses` |
| W008 | Generation critical path · `stageStarts` | Compute earliest starts through a DAG with known durations and unlimited workers. | `ChunkTaskScheduler.scheduleChunkLoad` |
| W009 | Bounded disk read fusion · `readExtents` | Merge sorted disjoint reads within both gap and length budgets. Returns a plan only. | `RegionFile.readFully` |
| W010 | Contiguous sector search · `freeSectorRun` | Skip occupied runs in a fixed file snapshot while reserving both header sectors. | `RegionBitmap.allocate` |

#### Call signatures

~~~java
// W001
int[] requestCoverage(int w, int h, Rect[] requests);
// W002
int[] ticketLevels(int w, int h, int[] initial);
// W003
BitSet completeCenters(int w, int h, boolean[] present, int radius);
// W004
int[] stripeLanes(int[] from, int[] to);
// W005
int[] moveWindow(int w, int h, int[] old, int dx, int dz, IntBinaryOperator readNew);
// W006
long[] leaseStarts(long[] accesses,long duration);
// W007
BitSet dirtyDependents(int[][] dependents, BitSet changed);
// W008
long[] stageStarts(int[][] dependents, long[] durations);
// W009
Span[] readExtents(Span[] ordered, int maxGap, int maxLength);
// W010
int freeSectorRun(BitSet used, int capacity, int length);
~~~

### W011 – W020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W011 | Dead palette slots · `compactPalette` | Remap live slots in their original order in a detached palette. | `PalettedContainer.reencodeContents` |
| W012 | Discard superseded snapshot writes · `survivingEdits` | Walk silent edits backwards to keep the last write to each cell. Excludes eventful updates. | `PalettedContainer.setUnchecked` |
| W013 | Identical section sharing · `sectionRepresentatives` | Group section arrays by content hash and confirm exact equality before choosing a representative. | `SerializableChunkData.copyOf` |
| W014 | Layered column coding · `layerRuns` | Encode adjacent equal strata as end and value pairs for long uniform layers. | `NoiseBasedChunkGenerator.getBaseColumn` |
| W015 | Stable chunk ring order · `ringOrder` | Count offsets per bounded square ring and place requests stably without comparison sorting. | `ChunkPos.getChessboardDistance` |
| W016 | Region file batching · `groupRegions` | Group chunk indices by region into contiguous ranges with stable ordering and signed coordinates. | `MoonriseRegionFileIO.loadChunkData` |
| W017 | Optimal region file reuse · `minimumRegionOpens` | Evict the file needed farthest in the future to minimize cold-cache opens for a known trace of up to 262144 equal-cost requests. | `RegionFileStorage.getRegionFile` |
| W018 | Largest ready rectangle · `largestReadyArea` | A monotone skyline finds the largest fully ready rectangle in a static grid. | `ChunkGenerator.getWritableArea` |
| W019 | Aligned tile cover · `alignedCover` | Collapse complete sibling quadrants in a power-of-two selection into disjoint aligned tiles. | `ChunkPos.rangeClosed` |
| W020 | Chunk set intersection · `commonChunks` | Intersect signed ascending chunk lists using two cursors and suppress duplicate keys. | `ChunkHolderManager.getPluginChunkTickets` |

#### Call signatures

~~~java
// W011
Palette compactPalette(int[] ids, int[] slots);
// W012
int[] survivingEdits(int[] positions, int cells);
// W013
int[] sectionRepresentatives(int[][] sections);
// W014
int[] layerRuns(int[] values);
// W015
int[] ringOrder(int[] dx,int[] dz,int radius);
// W016
RegionGroups groupRegions(int[] cx,int[] cz);
// W017
int minimumRegionOpens(long[] requests,int capacity);
// W018
Rect largestReadyArea(int w,int h,boolean[] present);
// W019
Rect[] alignedCover(int side,boolean[] selected);
// W020
long[] commonChunks(long[] first, long[] second);
~~~

### W021 – W030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W021 | Density cell expansion · `interpolateCell` | Share trilinear intermediates across planes and rows of a half-open cell. | `DensityFunctions.linearUpscale` |
| W022 | Density band lookup · `densityBands` | Locate the first strictly greater threshold in a nondecreasing density table. | `DensityFunctions.intervalSelect` |
| W023 | Monotone spline queries · `splineLine` | Advance one Hermite segment cursor for sorted in-domain queries. | `CubicSpline.sample` |
| W024 | Active octave sampling · `sampleOctaves` | Accumulate active layers only when zero weights disable pure octave samplers. | `NormalNoise.buildOctaves` |
| W025 | Foundation reference level · `foundationMedian` | Select the lower median of signed terrain heights by radix without sorting them. | `NoiseBasedChunkGenerator.getBaseColumn` |
| W026 | Ridge span maxima · `ridgeMaxima` | Combine block prefix and suffix maxima for all equal-width placement spans in linear time. | `NoiseChunk.findColumnMaxY` |
| W027 | Overhang surface masks · `exposedTops` | Shift packed column masks across word boundaries to locate exposed tops under a supplied upper boundary. | `ChunkAccess.findBlocks` |
| W028 | Separable terrain smoothing · `smoothHeights` | Separate an integer smoothing kernel into two passes with clamped edges and one final floor operation for maps. | `GaussianSampler.sample` |
| W029 | Biome distance field · `biomeDistances` | Build lower parabola envelopes for exact nearest-match squared distances on a sampled plane. | `BiomeSource.findBiomeHorizontal` |
| W030 | Biome tile reduction · `tileBiomes` | Reuse generation-stamped counters across aligned map tiles and select the lowest biome ID on ties. | `ChunkAccess.collectBiomesInPalette` |

#### Call signatures

~~~java
// W021
double[] interpolateCell(int w,int h,int depth,double[] corners);
// W022
int[] densityBands(double[] values,double[] thresholds);
// W023
double[] splineLine(double[] knots,double[] values,double[] slopes,double[] xs);
// W024
double[] sampleOctaves(int cells,double[] weights,Octave sampler);
// W025
int foundationMedian(int[] heights);
// W026
int[] ridgeMaxima(int[] heights,int width);
// W027
long[] exposedTops(long[] solid,boolean solidAbove);
// W028
int[] smoothHeights(int w,int h,int[] heights);
// W029
long[] biomeDistances(int w,int h,boolean[] matches);
// W030
int[] tileBiomes(int w,int h,int[] ids,int types,int tile);
~~~

### W031 – W040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W031 | Sparse structure candidate scan · `structureCandidates` | Evaluate one deterministic candidate per overlapping placement region, up to 262144 regions. | `RandomSpreadStructurePlacement.getPotentialStructureChunk` |
| W032 | Jigsaw connector index · `connectorCandidates` | Index names and opposite facings for up to 65536 entries per side and 1048576 matches. Still check joint types and rotations. | `JigsawBlock.canAttach` |
| W033 | Batched template orientation · `orientTemplate` | Compile reflection and quarter turns into one affine map per coordinate batch, excluding block state changes. | `StructureTemplate.transform` |
| W034 | Ellipsoid row rasterization · `carveMask` | Set exact row spans of an integer ellipsoid with radii from 1 to 512 in a detached mask. | `WorldCarver.carveEllipsoid` |
| W035 | Vein sphere pruning · `visibleVeinSpheres` | Process integer vein spheres by descending radius and reject impossible containment per axis. Keep tangencies. | `OreFeature.doPlace` |
| W036 | Room shell construction · `roomShell` | Fill whole boundary or interior runs of a detached room template. Never replaces eventful placement. | `StructurePiece.generateBox` |
| W037 | Local support accumulation · `structureInfluence` | Clip compact odd square kernels to the destination and add rows in center order. | `Beardifier.sampleVolume` |
| W038 | Template symmetry reduction · `footprintSymmetries` | Identify distinct rotations and reflections of binary footprints up to eight by eight. Excludes block orientations. | `StructureTemplate.calculateRelativePosition` |
| W039 | Template elevation constraints · `fittingOffsets` | Intersect anchor bounds in offset space instead of trying every vertical placement. Translation only. | `JigsawPlacement.isStartTooCloseToWorldHeightLimits` |
| W040 | Bounded terrain seam blend · `seamLine` | Slide both ends of a sorted seam and blend only in-range samples by inverse squared distance. | `Blender.blendOffsetAndFactor` |

#### Call signatures

~~~java
// W031
Cell[] structureCandidates(Rect area,int spacing,CellOffset source);
// W032
int[][] connectorCandidates(int[] targets,int[] facing,int[] names,int[] incoming);
// W033
int[] orientTemplate(int[] xz, int px,int pz,int turns,boolean mirrorX);
// W034
BitSet carveMask(int w,int h,int depth,int cx,int cz,int cy,int rx,int rz,int ry);
// W035
BitSet visibleVeinSpheres(Sphere[] balls);
// W036
int[] roomShell(int w,int h,int depth,int border,int inside);
// W037
double[] structureInfluence(int w,int h,Cell[] centers,int side,double[] kernel);
// W038
int footprintSymmetries(int side,long occupied);
// W039
Optional<HeightRange> fittingOffsets(int[] localY,int[] lower,int[] upper);
// W040
double[] seamLine(int length,int[] positions,double[] heights,int radius,double fallback);
~~~

### W041 – W050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W041 | Map horizon sweep · `sunlightMask` | Sweep the upper horizon at a rational sun angle instead of tracing every ray. Axis-aligned map rendering only. | `StarLightInterface.getSkyLightValue` |
| W042 | Direct sky attenuation · `skyColumns` | Stop each descending column at zero light, before lateral spreading in preview data. | `SkyStarLightEngine.tryPropagateSkylight` |
| W043 | Packed brightness merge · `brightness` | Merge two packed light samples per byte after sky darkening without unpacking entire planes. | `StarLightInterface.getRawBrightness` |
| W044 | Light edge candidates · `lightSeams` | Compare touching faces and directional losses to identify potential increases. Decreases and shape checks remain separate. | `StarLightEngine.checkChunkEdge` |
| W045 | Sparse light delta scan · `changedLights` | Skip identical byte ranges with array mismatch searches, then identify changed nibbles precisely. | `SWMRNibbleArray.updateVisible` |
| W046 | Storm exposure queries · `stormExposure` | Merge overlapping weather intervals and answer repeated exposure queries using cumulative duration. | `ServerLevel.prepareWeather` |
| W047 | Precipitation exposure map · `uncoveredSamples` | Reuse the highest roof threshold for repeated tests in static 64-layer column masks. | `ServerLevel.tickPrecipitation` |
| W048 | Periodic environment integration · `periodicTicks` | Combine full periods and wrapped tails for deterministic environment previews, excluding random weather. | `ServerLevel.tickTime` |
| W049 | Snow history composition · `snowHistory` | Compose uniform snow and melt deltas into one saturated shift for many preview columns. | `SnowAndFreezeFeature.place` |
| W050 | Map path clipping · `borderPaths` | Clip path segments in parameter space for map rendering with a closed border. Excludes movement decisions. | `WorldBorder.isWithinBounds` |

#### Call signatures

~~~java
// W041
BitSet sunlightMask(int w,int h,int[] heights,int rise,int run);
// W042
byte[] skyColumns(int columns,int depth,byte[] absorption);
// W043
byte[] brightness(byte[] blocks,byte[] sky,int dark);
// W044
BitSet lightSeams(byte[] first,byte[] second,byte[] enterFirst,byte[] enterSecond);
// W045
BitSet changedLights(byte[] before,byte[] after);
// W046
long[] stormExposure(Span[] events,Span[] queries);
// W047
BitSet uncoveredSamples(long[] opaque,int[] columns,int[] y);
// W048
long[] periodicTicks(boolean[] pattern,long[] begins,long[] lengths);
// W049
int[] snowHistory(int[] initial,int[] changes,int maximum);
// W050
Segment[] borderPaths(Segment[] paths,double minX,double minZ,double maxX,double maxZ);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/worldops.md)

---

<a id="pg-networkops"></a>

## Packets, NBT and interfaces · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/NetworkKernels.java` and tests in `verify/lab/NetworkCheck.java`.

Browse · [Entities, paths and villages](#pg-entityops) · [Chunks, terrain and lighting](#pg-worldops) · [Inventories, redstone and collisions](#pg-machineops)

### N001 – N010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N001 | Short VarInt read · `readVarInt` | Decode one or two bytes inline and return value with cursor. Reject truncated or oversized input | `VarInt.read` |
| N002 | Incremental frame slicing · `scanFrames` | Emit complete nonempty ranges under the length limit and retain an incomplete tail | `Varint21FrameDecoder.decode` |
| N003 | UTF-8 size preflight · `utf8Length` | Count standard UTF-8 bytes without encoding a copy, using JDK replacement for lone surrogates | `Utf8String.write` |
| N004 | In-place frame prefix · `prependFrame` | Place the length in three reserved bytes before the body without moving its payload | `Varint21LengthFieldPrepender.encode` |
| N005 | Segmented zlib output · `deflateSlices` | Stream slices of one payload through a dedicated compressor with bounded scratch storage | `CompressionEncoder.encode` |
| N006 | Sorted watcher changes · `watcherDelta` | Merge two strictly increasing watcher ID sets and emit exits and entries without temporary sets | `ServerEntity.sendPairingData` |
| N007 | Sparse metadata enumeration · `dirtyMetadata` | Visit only set metadata bits in wire order without clearing the 255-field snapshot | `SynchedEntityData.packDirty` |
| N008 | Light payload classification · `lightMasks` | Classify up to 64 expanded layers into absent, dark and payload masks using bulk comparison | `ClientboundLightUpdatePacketData.prepareSectionData` |
| N009 | Packed section window · `sectionWindow` | Compare widened local coordinates in three isolated lanes and retain duplicate order. Query plugin snapshots only, never suppress server updates | `ClientboundSectionBlocksUpdatePacket.runUpdates` |
| N010 | Packed UUID payload · `writeUuids` | Write UUIDs in big-endian order at unaligned offsets without per-ID views. Caller provides the count | `FriendlyByteBuf.writeUUID` |

#### Call signatures

~~~java
// N001
long readVarInt(byte[] data, int at, int limit) throws EOFException;
// N002
int scanFrames(byte[] src, int begin, int end, int maxPayload, Slice sink);
// N003
long utf8Length(String text);
// N004
int prependFrame(byte[] output, int body, int length);
// N005
void deflateSlices(ByteBuffer[] slices, Deflater deflater, byte[] scratch, OutputStream out) throws IOException;
// N006
void watcherDelta(int[] oldIds, int[] newIds, IntConsumer removed, IntConsumer added);
// N007
int dirtyMetadata(long[] words, IntConsumer field);
// N008
LightMasks lightMasks(byte[][] layers, long requested);
// N009
int sectionWindow(short[] local, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int[] indices);
// N010
int writeUuids(UUID[] values, byte[] dst, int offset);
~~~

### N011 – N020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N011 | Expanded light packing · `packLight` | Pack eight values per wide write for exactly 4096 valid light samples in storage order | `DataLayer.getData` |
| N012 | Map damage bounds · `mapDamage` | Bound changed pixels by row mismatch and a shrinking reverse search on 128-square snapshots | `MapItemSavedData.setColorsDirty` |
| N013 | Fixed-point motion base · `movementBase` | Reuse a quantized base and pack three deltas, signaling absolute movement outside short range | `VecDeltaCodec.tryEncode` |
| N014 | Radius audience lookup · `nearbyReceivers` | Binary-search an X-sorted world snapshot before strict sphere tests. Apply viewer policy separately | `PlayerList.broadcast` |
| N015 | Gathering-write plan · `gatherRanges` | Plan consecutive writes under byte and vector targets without crossing flush barriers or splitting payloads | `Connection.flushQueue` |
| N016 | Versioned slot diff · `slotChanges` | Skip stable version ranges and verify changed slots only. Requires exact revision stamps, never hashes | `AbstractContainerMenu.broadcastChanges` |
| N017 | Per-context broadcast reuse · `broadcastVariants` | Encode an immutable payload once per full approved context in a broadcast. Never share personal bytes | `ServerBossEvent.broadcast` |
| N018 | Text filter spans · `maskRuns` | Fill consecutive filtered UTF-16 ranges in bulk. Full message suppression remains separate | `FilterMask.apply` |
| N019 | Direct section layout · `encodeSections` | Compute bounded offsets and encode sections directly into one array. Reject mismatched end positions | `ClientboundLevelChunkPacketData.calculateChunkSize` |
| N020 | Authorized audience union · `uniqueAudience` | Union authorized dense-ID groups in encounter order using caller scratch space. Never combine distinct events | `PlayerList.broadcastAll` |

#### Call signatures

~~~java
// N011
void packLight(byte[] source, byte[] payload, int offset);
// N012
Rectangle mapDamage(byte[] before, byte[] after);
// N013
MovementBase movementBase(double x, double y, double z);
// N014
void nearbyReceivers(double[] xs, double[] ys, double[] zs, double x, double y, double z, double radius, IntConsumer emit);
// N015
void gatherRanges(int[] sizes, BitSet barriers, int bytes, int vectors, Slice emit);
// N016
<T> int slotChanges(long[] previous, long[] current, IntFunction<T> oldValue, IntFunction<T> newValue, BiPredicate<T,T> equivalent, IntConsumer changed);
// N017
<T> void broadcastVariants(int[] variantByViewer, int variants, IntFunction<T> encode, BiConsumer<Integer,T> send);
// N018
String maskRuns(String text, BitSet filter);
// N019
byte[] encodeSections(int count, IntUnaryOperator size, int maxBytes, SectionWriter writer);
// N020
int uniqueAudience(int[][] groups, int[] dst, BitSet marked);
~~~

### N021 – N030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N021 | Modified UTF tag writer · `writeModifiedUtf` | Preflight the 65535-byte bound and write modified UTF directly, preserving NUL and surrogate units | `StringTag.write` |
| N022 | Bounded NBT payload skipping · `skipTagPayload` | Skip fixed-width lists and arrays in validated snapshots with a depth cap. Keep original quota checks | `TagType.skip` |
| N023 | NBT integer windows · `intArraySlice` | Validate declared extent and decode a contiguous big-endian slice without allocating the full array | `IntArrayTag.getAsIntArray` |
| N024 | Unordered scalar requirements · `matchScalars` | Track missing scalar requirements with duplicate witnesses allowed. Excludes nested tags | `NbtUtils.compareNbt` |
| N025 | Compiled direct selectors · `directTagPath` | Compile keys and signed indices without intermediate match lists. Leave predicates to the full evaluator | `NbtPathArgument.parse` |
| N026 | Persistent compound merge · `mergeTags` | Copy changed branches of immutable acyclic compounds and replace lists as a unit | `CompoundTag.merge` |
| N027 | Typed list specialization · `collectTagList` | Select the exact primitive destination before filling homogeneous values. Mixed inputs preserve order | `NbtOps.createList` |
| N028 | Path key spans · `unquotedKeyEnd` | Return the exclusive end of an unquoted path key without allocating a substring or cursor | `NbtPathArgument.readUnquotedName` |
| N029 | Compressed tag membership index · `invertTags` | Invert deduplicated membership rows into contiguous tag ranges by holder ID. Rebuild on reload | `MappedRegistry.refreshTagsInHolders` |
| N030 | Sparse registry pages · `registryPages` | Allocate 256-entry pages only where sparse nonnegative IDs exist. Scope to a single registry epoch | `IdMapper.byId` |

#### Call signatures

~~~java
// N021
int writeModifiedUtf(String value, byte[] dst, int at) throws UTFDataFormatException;
// N022
int skipTagPayload(byte[] src, int start, int limit, int type, int depthBudget) throws IOException;
// N023
void intArraySlice(byte[] src, int lengthOffset, int first, int count, int[] dst, int out);
// N024
<T> boolean matchScalars(List<T> pattern, List<T> actual);
// N025
Function<Object,Object> directTagPath(Object... steps);
// N026
Map<String,Object> mergeTags(Map<String,Object> base, Map<String,Object> overlay);
// N027
Object collectTagList(Object[] values);
// N028
int unquotedKeyEnd(String input, int from);
// N029
TagRows invertTags(int holders, int[][] membership);
// N030
<T> IntFunction<T> registryPages(int[] ids, T[] values);
~~~

### N031 – N040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N031 | Flattened component lookup · `componentView` | Flatten a dense prototype and unique overrides once for repeated immutable lookups. Null removes a component | `PatchedDataComponentMap.get` |
| N032 | Stable component partition · `patchOrder` | Use the presence count to partition source indices in one pass, preserving addition and removal order | `DataComponentPatch.split` |
| N033 | Known pack selection · `registryPayloads` | Skip payload encoding only for exact peer-confirmed pack identities while retaining every registry position | `RegistrySynchronization.packRegistry` |
| N034 | Identifier syntax scan · `identifierBoundary` | Validate namespace and path characters while locating the colon without substring allocation | `Identifier.tryBySeparator` |
| N035 | Registry holder intervals · `holderRuns` | Compress sorted unique holder IDs to closed runs and binary-search membership for long contiguous spans | `HolderSet.contains` |
| N036 | Command wire numbering · `commandOrder` | Build bidirectional BFS numbering for a pre-authorized dense graph with children before redirects | `ClientboundCommandsPacket.enumerateNodes` |
| N037 | Linear dependency validation · `acyclicLinks` | Use indegrees and reusable queues for linear cycle detection. Check child and redirect relations separately | `ClientboundCommandsPacket.validateEntries` |
| N038 | Literal suggestion bounds · `literalRange` | Binary-search an exact case-sensitive prefix range in naturally sorted authorized literals | `SuggestionBox.fillUsableCommands` |
| N039 | Incremental scoreboard ranks · `scoreRanks` | Update competition ranks with a Fenwick tree over a declared score domain. Rebuild on domain changes | `Scoreboard.listPlayerScores` |
| N040 | Initial roster grouping · `teamRosters` | Group an initial player-to-team snapshot by first team appearance. Do not combine live team events | `ServerScoreboard.addPlayersToTeam` |

#### Call signatures

~~~java
// N031
<T> IntFunction<T> componentView(T[] prototype, int[] ids, T[] overrides);
// N032
int patchOrder(BitSet present, int count, int[] index);
// N033
<P,T> List<Optional<T>> registryPayloads(List<P> origins, Set<P> confirmed, IntFunction<T> encode);
// N034
int identifierBoundary(String text);
// N035
IntPredicate holderRuns(int[] ids);
// N036
int commandOrder(int[][] links, int root, int[] byNode, int[] byWire);
// N037
boolean acyclicLinks(int[][] edges, int[] degree, int[] queue);
// N038
long literalRange(String[] sorted, String prefix);
// N039
ScoreRanks scoreRanks(int[] possibleScores, int[] playerScores);
// N040
void teamRosters(int[] teamByPlayer, BiConsumer<Integer,List<Integer>> emit);
~~~

### N041 – N050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N041 | Stable recipe display rows · `stableRecipeRows` | Find the longest increasing sequence of previous positions to retain the most ordered rows. Unique immutable display IDs in plugin views only | `RecipeManager.listDisplaysForRecipe` |
| N042 | Recipe display expansion · `recipeDisplays` | Enumerate known recipes over feature-filtered display rows, reading highlights once per recipe | `ServerRecipeBook.sendInitialRecipeBook` |
| N043 | Compiled advancement requirements · `advancementTest` | Compile up to 64 criteria into bit-parallel AND-of-OR tests, retaining empty-group failure | `AdvancementRequirements.test` |
| N044 | Shared advancement ancestry · `dirtyAncestors` | Stop climbing parent-first trees at the first marked ancestor. Visibility is evaluated separately | `PlayerAdvancements.markForVisibilityUpdate` |
| N045 | Resolved text spans · `styleRuns` | Group contiguous literal spans by fully resolved style including click and hover attributes | `FormattedText.composite` |
| N046 | Reverse code point window · `suffixStart` | Read just the requested trailing code points and return a UTF-16 index. Not a grapheme or formatting parser | `StringDecomposer.iterateBackwards` |
| N047 | Compiled translation placeholders · `translation` | Compile positional, sequential and escaped percent tokens for plain strings. Other formats require full rendering | `TranslatableContents.decomposeTemplate` |
| N048 | Distinct macro bindings · `macroArguments` | Resolve each distinct name once from a pure snapshot and restore placeholder order without executing commands | `MacroFunction.lookupValues` |
| N049 | Bounded JSON string sizing · `jsonLiteralFits` | Stop on exceeding a JSON literal budget with short escapes and no HTML escaping. Keep full book validation | `WrittenBookContent.isPageTooLarge` |
| N050 | Budgeted text traversal · `boundedText` | Walk a parent-first plain text tree with explicit scratch stacks and stop at a UTF-16 budget. No style evaluation | `Component.getString` |

#### Call signatures

~~~java
// N041
int[] stableRecipeRows(int[] previous, int[] desired);
// N042
void recipeDisplays(int[][] byRecipe, BitSet known, BitSet highlights, DisplaySink emit);
// N043
LongPredicate advancementTest(int[][] anyOf);
// N044
BitSet dirtyAncestors(int[] parents, int[] changed);
// N045
void styleRuns(int[] resolvedStyles, Slice consume);
// N046
int suffixStart(String text, int maxCodePoints);
// N047
Function<String[],String> translation(String template);
// N048
Function<Function<String,String>,String[]> macroArguments(String[] placeholders);
// N049
boolean jsonLiteralFits(String text, int bytes);
// N050
String boundedText(String[] text, int[][] children, int root, int maxChars, int[] path, int[] cursor);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/networkops.md)

---

<a id="pg-machineops"></a>

## Inventories, redstone and collisions · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/MechanicsKernels.java` and tests in `verify/lab/MechanicsCheck.java`.

Browse · [Entities, paths and villages](#pg-entityops) · [Chunks, terrain and lighting](#pg-worldops) · [Packets, NBT and interfaces](#pg-networkops)

### M001 – M010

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

#### Call signatures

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

### M011 – M020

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

#### Call signatures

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

### M021 – M030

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

#### Call signatures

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

### M031 – M040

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

#### Call signatures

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

### M041 – M050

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

#### Call signatures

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

[Contents](#pg-toc) · [Read this page](wiki/en/machineops.md)

---
