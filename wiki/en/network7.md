# Chunk tracking, networking and NBT
[简体中文](../zh-CN/network7.md) · [English](../en/network7.md)

**Scope**　N01 / N02 are conditional paths excluded from the 51. See the [catalog](directions.md) for caller and input limitations.

These optimizations target visibility calculations, outbound fields, NBT and resource identifiers. Install [Core](core.md), restart and inspect `network` with `/pulse core`. The plugin also works on its own. Section conversion and variable-length integers from 6.0 remain in [chunk and packet](networkio.md). Each ID identifies a distinct computation or storage technique. Applying the same method to several array types retains a single ID.

## Chunk tracking

### N01 Compute view differences by column

When a player changes chunks, `ChunkTrackingView.difference` reports the coordinates entering and leaving view in order. For intersecting footprints the original checks both views for every cell of the bounding rectangle. At a fixed X, accepted Z coordinates in a standard `Positioned` view form one continuous interval. Core computes the two endpoints for each view, emitting only the non-overlapping portions in coordinate order. Using `d² − 1` for radius d accounts for strict inequality. The two-chunk margin and X and Z traversal order stay intact.

| Equal radii, one chunk east | Original containment checks | Columns processed | Unchanged add and remove calls |
|---|---|---|---|
| 8 | 760 | 20 | 38 |
| 16 | 2,520 | 36 | 70 |
| 32 | 9,112 | 68 | 134 |

These are operation counts for the stated geometry. Each column still requires range calculations and all callbacks still execute. The specialization covers intersecting standard views at distances 1 through 128 with both center coordinates within ±2,000,000. Other inputs retain the original path. Benefits may be small for short distances and large jumps.

### N02 Test the nearest point of a rectangle

When `containsChunkAround` asks whether a rectangle contains any visible chunk, clamp each coordinate of the view center to the corresponding rectangle bounds. Visibility is monotonic in each axis distance. One original `contains` call therefore suffices. A 9×9 region wholly outside the footprint drops from 81 tests to one. Of the checked builds, only 26.4 #71 and 26.4.1 #74 and #90 have this entry point. Custom views, negative margins, margins above 1,024 per side and unusual coordinates use the original code.

Both operations keep the recipients, view radius and callback order intact. They leave tickets, simulation distance and terrain generation alone. Some Paper paths use Moonrise for chunk management and may bypass these methods. Check [Paper ChunkMap integration](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/server/level/ChunkMap.java.patch#L72-L94) and the live call stack before assuming coverage.

## Outbound encoding

### N03 Write short ASCII strings directly

`Utf8String.write` originally allocates a temporary ByteBuf, encodes into it and then copies into the destination. For ASCII, UTF-8 byte count equals string length. With an immutable String of up to 4,096 characters, valid character and byte limits, and writable space of at least length plus five, write the VarInt length and ASCII data directly. Non-ASCII text, mutable sequences, excessive input, read-only buffers and tight boundaries retain the original encoder. The character check trades an extra scan for avoiding an intermediate buffer and copy.

### N04 Build enum masks directly

`FriendlyByteBuf.writeEnumSet` retains declaration order for membership tests. It sets bits directly in the final byte array, avoiding a temporary BitSet, its internal long array and a conversion. The first constant uses the low bit of the first byte. Unused high bits remain clear. Only exact FriendlyByteBuf and RegistryFriendlyByteBuf classes participate. Subclasses keep the original overridable calls.

[Velocity outbound strings](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/ProtocolUtils.java#L317-L321) illustrate calculating length before writing. These changes preserve framing, compression thresholds, encryption and inbound checks. Nothing is shared between players. The target is packet construction CPU and temporary memory. Wire byte counts remain the same.

## NBT containers

### N05 Reuse a local entry cursor

`CompoundTag.sizeInBytes` and ordinary `write(DataOutput)` use a reusable cursor for exact fastutil Object2ObjectOpenHashMap storage. Size accounting avoids creating one entry object per element. Writing obtains values directly without looking up each key again. Each entry is consumed before advancing. Order, named writes and the end marker remain intact. Other maps and subclasses keep their own traversal. See [Paper copying](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/nbt/CompoundTag.java.patch#L27-L35) and [Moonrise serialization](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/CompoundTagMixin.java#L38-L65).

### N06 Bulk copy immutable scalar lists

`ListTag.copy` checks lists backed by an exact ArrayList with at least eight entries. If all elements share the same exact type among IntTag, ByteTag, LongTag and StringTag, their `copy` methods simply return themselves. Copy the reference array in bulk, returning an independent mutable list. The type check remains linear but avoids per-element copies and appends. Mutable arrays, nested containers, nulls and mixed values keep deep copying.

### N07 Resolve typed child containers directly

`getCompoundOrEmpty` and `getListOrEmpty` inspect the type after the original lookup and return the matching container itself. The successful path previously wrapped it in an Optional and immediately unwrapped it. Missing or mismatched values still produce a fresh empty container. Defaults are never shared across calls.

## SNBT and binary data

### N08 Scan the key grammar once

`StringTagVisitor` retains the case-insensitive checks for true and false and substitutes a direct scan for a verified fixed ASCII pattern. Initial characters allow letters, period and underscore. Subsequent positions also permit digits, plus and minus. This avoids a Matcher allocation per key. Empty keys, non-ASCII characters and special symbols still trigger escaping.

### N09 Append text directly to the destination

`StringTagVisitor.visitString` passes its destination builder to `StringTag.quoteAndEscape`. Plain text without control characters, quotes or backslashes is appended as a whole, avoiding a temporary builder and string. Escaped characters retain the original quote selection and encoding rules. A special character near the end can make the precheck costly.

### N10 Use absolute byte buffer reads

`NbtOps.createByteList` reads the full capacity. If limit equals capacity, read by absolute index into a new array without a duplicate view. A narrower limit still requires a duplicate with its own limit cleared. The original position, mark and limit survive. The result remains an independent copy.

## Resource identifiers

### N11 Reuse short identifier text

`Identifier.toString` lazily retains a `namespace:path` result up to 128 characters long. The immutable identifier gains a reference field. Short text may remain live until the identifier is collected. There are no global roots. Concurrent first readers can compute identical values independently. Compared with [Leaf identifier caching](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0272-Cache-identifier-toString-and-hash.patch#L27-L38), this stores only short strings and leaves hashing alone.

### N12 Fuse localization key concatenation

For `Identifier.toLanguageKey` with a prefix or both affixes, combine two string concatenations into one using the namespace and path fields directly. Dot separators and null conversion semantics remain intact. This avoids an intermediate `namespace.path` without retaining any language or player state. Only expected separators and parameter signatures qualify.

## Writing lists and editing arrays

### N13 Inline anonymous compound wrappers

Ordinary `ListTag.write(DataOutput)` encodes non-compound elements in mixed lists using empty-name wrappers. Write the same type, empty name, value and end marker directly, avoiding a temporary CompoundTag and single-entry map. Existing empty-name wrappers still receive another layer. Ordinary compounds pass through. See [Moonrise list writing](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/ListTagMixin.java#L65-L89). Dedicated Moonrise write paths bypass this optimization.

### N14 Move primitive slices directly

When deleting an element from ByteArrayTag, IntArrayTag or LongArrayTag, allocate a destination with the known primitive type after the original element access and bounds check. Copy the two surviving slices directly, avoiding generic array type dispatch. A fresh array and copying the remaining elements are still necessary. Order, return value and observations through the old array remain unchanged.

## Verification and rollback

- `NetworkPassTest` compares the coordinate-by-coordinate view algorithm, rectangle boundaries, every UTF-16 code unit in both key positions, escaping, buffer marks, container fallbacks and array deletion order.
- For each of 1.21.11 #133 and 26.4.1 #90, compare real unmodified and transformed classes using 2,048 view changes, 195 UTF-8 cases, all 131,072 subsets of a 17-constant enum and 512 compound NBT and identifier rounds. The newer endpoint also ran 65,536 rectangle cases. Each build produced byte-identical before and after outputs.
- `verify/NetworkProbe.java` requires matching implementation classes and runtime libraries. Follow the [probe build instructions](build.md) and pass one output filename. The probe bootstraps registries without launching the server main. Run once each with and without the Core argument, compare binary files and check that `transformed` changes from false to true.
- On a staging copy, test movement across chunks, teleports, item persistence, scoreboards and protocol translation. Add `-Dpulseguard.core.disable=network` before `-jar` and restart to exclude this group. Whole-class fallback can exclude other changes in FriendlyByteBuf as well. Live throughput, MSPT and bandwidth still require comparable workloads.
