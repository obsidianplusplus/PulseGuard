# Chunks, terrain and lighting · 50
[简体中文](../zh-CN/worldops.md) · [English](../en/worldops.md)

Read the [compute service contract](compute.md) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/WorldKernels.java` and tests in `verify/lab/WorldCheck.java`.

Browse · [Entities, paths and villages](entityops.md) · [Packets, NBT and interfaces](networkops.md) · [Inventories, redstone and collisions](machineops.md)

## W001 – W010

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

### Call signatures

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

## W011 – W020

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

### Call signatures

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

## W021 – W030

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

### Call signatures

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

## W031 – W040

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

### Call signatures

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

## W041 – W050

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

### Call signatures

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
