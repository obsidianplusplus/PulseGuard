# Entities, paths and villages · 50
[简体中文](../zh-CN/entityops.md) · [English](../en/entityops.md)

Read the [compute service contract](compute.md) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/EntityKernels.java` and tests in `verify/lab/EntityCheck.java`.

Browse · [Chunks, terrain and lighting](worldops.md) · [Packets, NBT and interfaces](networkops.md) · [Inventories, redstone and collisions](machineops.md)

## E001 – E010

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

### Call signatures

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

## E011 – E020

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

### Call signatures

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

## E021 – E030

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

### Call signatures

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

## E031 – E040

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

### Call signatures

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

## E041 – E050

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

### Call signatures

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
