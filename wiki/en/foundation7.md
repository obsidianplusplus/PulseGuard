# Spatial scans, scheduled ticks and common algorithms
[简体中文](../zh-CN/foundation7.md) · [English](../en/foundation7.md)

**Scope**　F07 / F09 / F15 are conditional paths excluded from the 51. See the [catalog](directions.md) for caller and input limitations.

The 15 changes here use the `foundation` group of [Core](core.md). Add `-Dpulseguard.core.disable=foundation` before `-jar` and restart to exclude the group. Check [spark](https://docs.papermc.io/paper/profiling/) for CPU or allocation pressure in the relevant calls before comparing runs.

## Block scans and coordinates

| ID | Technique | Boundary cases |
|---|---|---|
| F01 | `Cursor3D.advance` increments X, carries to Y at the row end and to Z at the plane end. This removes two divisions and two remainders per normal position | Preserve order, edge classification and stopping position. Invalid width or height and negative counter overflow use the original code |
| F02 | `SectionPos.blockToSection` keeps the upper 22 X bits, moves the Z field in one step and sign-extends Y separately | Tests cover all 4,096 packed heights and random horizontal coordinates |
| F03 | `Mth.wrapDegrees` bypasses floating remainder for inputs in [-180,180) | 180 still becomes -180. Signed zero, infinities and NaN are checked without sacrificing angle precision |
| F04 | `Mth` derives bit lengths from leading zeros. Rounding up uses n−1. Rounding down uses the highest set bit | Nonpositive logarithms call the host. Preserve 32-bit overflow for capacity bounds. Three related methods count as one technique |
| F05 | `ARGB.average` keeps common bits and shifts differing bits after masking the low bit of each channel | Equivalent to independent integer averages including alpha, with no approximate palette |

## Plain text, line endings and filtering

- **F06 Formatting**. `StringUtil.stripColor` searches for the marker before creating a regular expression matcher. Keep the complete Paper pattern when a marker is present. Heavily formatted text can pay for the extra search.
- **F07 Lines**. Count CRLF once while retaining lone CR, LF, vertical tab, form feed, NEL and both Unicode separators. Only the final character is needed for suffix detection. Empty strings still have zero lines.
- **F08 Filtering**. Call the host character policy and allocate a builder only on the first rejected character. Append whole accepted ranges. Preserve optional LF and UTF-16 surrogate behavior. Chat checks and protocol limits remain in place.

## Containers and queues

- **F09 Dynamic clearing**. An exact `NonNullList` backed by a plain `ArrayList` with no default value can clear the backing array directly. This avoids repeated front shifts. Fixed slots, subclasses and custom lists use the original. This does not speed up every chest.
- **F10 Ring storage**. `ArrayListDeque` handles ordinary wrapping with a range check or subtraction and retains remainder for other cases. Growth copies up to two segments after normalizing the possibly oversized head. Subclasses keep individual reads.
- **F11 Tick lookup**. An empty `LevelChunkTicks` position index and an exact `BlockPos` allow a false result without building a probe. Mutable positions and subclasses keep their original position-copy semantics. Nonempty indexes use normal lookup.
- **F12 Tick serialization**. For zero or one active entry, copy pending records and convert the single active tick if present. Preserve `lastSaved`, relative delay and queue contents. Multiple active entries keep the host ordering. [Lithium scheduling](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/tick_scheduler/LevelChunkTicksMixin.java) and [Moonrise dirty tracking](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/chunk_system/LevelChunkTicksMixin.java) informed this review. The queue and storage protocol stay intact.

## Maps, random choice and entity indexes

- **F13 Map pixels**. Copy the viewer's current dirty rectangle by row, with a single copy for full width and direct reads for one column. Each result remains independent. [Paper map rendering](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/world/level/saveddata/maps/MapItemSavedData.java.patch) and [Lithium framed maps](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/entity/framed_maps/MapItemSavedData$HoldingPlayerMixin.java) highlight the importance of viewer state. Tests cover 3,000 rectangles without third-party map renderers.
- **F14 Large weighted tables**. At construction, `WeightedList.Compact` builds cumulative upper bounds for at least 128 valid entries using one extra int per entry. Test the first bucket then find the first bound strictly above the ticket by binary search. Preserve zero weights, random calls and ticket mapping. Small tables, invalid weights and invalid tickets retain linear selection. See [Paper selectors](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/util/random/WeightedList.java.patch) and [Leaf membership checks](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0239-Use-HashedList-on-WeightedList.patch). Building a table for one draw may cost more than it saves.
- **F15 Entity buckets**. With only the base type in `ClassInstanceMultiMap`, check the base class and update its list directly. Once a second index exists, restore general updates for all buckets. Compare [Lithium class groups](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/entity_class_groups/ClassInstanceMultiMapMixin.java). No world entity cache is retained.

## Replay

Use `verify/FoundationProbe.java` in the [build environment](build.md) with the same commands as `CodecProbe`, substituting the class and output names. Each endpoint exercises 945 cursor volumes, 150,000 packed and numeric inputs, 10,000 strings, 5,000 deque operations, 5,806 tickets, lists, type indexes and scheduled ticks. The probe loads 20 transformed sites. Map pixels are tested separately in `FoundationTest`. See [timings](performance.md).
