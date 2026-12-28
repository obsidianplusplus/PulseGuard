# Packets, NBT and interfaces · 50
[简体中文](../zh-CN/networkops.md) · [English](../en/networkops.md)

Read the [compute service contract](compute.md) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/NetworkKernels.java` and tests in `verify/lab/NetworkCheck.java`.

Browse · [Entities, paths and villages](entityops.md) · [Chunks, terrain and lighting](worldops.md) · [Inventories, redstone and collisions](machineops.md)

## N001 – N010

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

### Call signatures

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

## N011 – N020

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

### Call signatures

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

## N021 – N030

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

### Call signatures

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

## N031 – N040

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

### Call signatures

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

## N041 – N050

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

### Call signatures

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
