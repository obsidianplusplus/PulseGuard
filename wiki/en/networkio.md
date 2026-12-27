# Chunk data and packet encoding
[简体中文](../zh-CN/networkio.md) · [English](../en/networkio.md)

Separate disk latency, terrain generation, section conversion and outbound encoding. [Pregeneration](chunks.md) and [shared reads](travel.md) address requests. These [Core](core.md) changes target conversion and encoding. Check the `chunk` and `packet` groups with `/pulse core`.

## Avoid repeated work within a section

A local integer identifies a block state through a palette. The same state might move from ID 7 to ID 2 in another palette. Remembering the previous translation helps long runs, but alternating materials break those runs.

| Operation | Condition | Saving and cost |
|---|---|---|
| `SimpleBitStorage.unpack` | 4 through 16 bits per entry | Read each full word once, extract lanes with constant shifts and masks. Fewer loop operations and dependent shifts at the cost of a larger method |
| Other widths and tails | Partial word or other width | General loops keep unused bits at each word boundary and leave the rest of the destination untouched |
| `PalettedContainer.reencodeContents` | 4,096 entries and at least 12 transitions in the first 64 entries | Spend 256 ints, about 1 KiB, on a call-local translation table. Resolve IDs 0–255 on first use to preserve registration order |
| Other palettes | Wide IDs, long runs, small sections and unusual implementations | Wide IDs bypass the table. Sparse inputs and unknown palettes only remember the immediate previous ID. No sharing between sections |

In a test with 4,096 alternating A and B values and reversed target IDs, both source reads and destination lookups dropped from 4,096 to two. The table requires distinct palettes with exact source classes `LinearPalette / HashMapPalette` and target classes `HashMapPalette / GlobalPalette`. The change leaves disk operations and world formats intact. Servers with alternative serializers may bypass this call.

## Outbound buffer writes

| Data | Change | Constraints |
|---|---|---|
| VarInt and VarLong | Pack consecutive seven-bit groups and continuation flags into wider writes. Keep Paper's short VarInt forms | Requires a big-endian view with at least five or ten writable bytes respectively. Swapped views and tight buffers retain byte writes |
| VarLong length | Count groups from the leading zero count | Zero still takes one byte, negative values take ten |
| Fixed BitSet | Reuse the fresh `toByteArray` result if it already has the right length | Preserve validation, zero padding and empty sets |

For -1 with enough big-endian space, VarInt needs two buffer calls instead of five, VarLong three instead of ten. The wire still carries five or ten bytes. This preserves packet count, entity visibility, compression threshold, order and flush timing. For bandwidth pressure see [native transport, compression and send distance](tools.md).

## Research behind the choices

- [Lithium section compaction](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/serialization/SimpleBitStorageMixin.java) reuses ID translations during a conversion. An [older Moonrise patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0060-Moonrise-Bitstorage-optimisations.patch) illustrates other storage changes. Core retains the server storage object and fields, specializing unpacking and selected re-encodes.
- Compare [Paper VarInt](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/VarInt.java.patch), [Leaf writes](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0072-Optimize-VarInt-write-and-VarLong-write.patch) and [Velocity inbound framing](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/netty/MinecraftVarintFrameDecoder.java). This release changes outbound encoding while preserving framing, login state and encryption pipelines.
- [Paper Anti-Xray](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0024-Anti-Xray.patch) processes blocks in a sending context. [ProtocolLib](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/injector/packet/internal/IdCodecWrapper.java) and [PacketEvents](https://github.com/retrooper/packetevents/blob/cad88330864c6bd5c3a96f56d8bd7588afaa21d8/api/src/main/java/com/github/retrooper/packetevents/util/PacketEventsImplHelper.java) provide additional protocol hooks. Players may receive different content for a single coordinate, so there is no shared final packet cache.
- [Chunky circle selection](https://github.com/pop4959/Chunky/blob/91637c389a84057752bd74c29731c5975ec74d6a/common/src/main/java/org/popcraft/chunky/shape/Circle.java) informed region selection. [ViewDistanceTweaks](https://github.com/froobynooby/ViewDistanceTweaks/blob/4612810a458b388626b7d4de5af2994ea11a798b/src/main/java/com/froobworld/viewdistancetweaks/util/ChunkCounter.java) studies view coverage. Explicit ring expansion leaves player view distance alone.

## Verification and isolation

1. Compare identical builds with and without Core. `verify/CodecProbe.java` exercises heap, direct and little-endian buffers, partial writes on overflow, zero, negative numbers, exact widths, tails and palette object identity.
2. Each of 1.21.11 #133 and 26.4.1 #90 ran 600,022 integer encodings, 513 bitsets, 320 array cases and eight palettes of 4,096 entries. Each build produced identical before and after digests. See [timings](performance.md).
3. On a world copy, test negative coordinates, cross-chunk teleports, Anti-Xray, protocol translation and packet plugins at login. To isolate a problem, stop the server, add `-Dpulseguard.core.disable=packet` or `-Dpulseguard.core.disable=chunk` before `-jar` and restart.
