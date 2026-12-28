# 51 server optimizations introduced in 7.0
[简体中文](../zh-CN/directions.md) · [English](../en/directions.md)

Counted by distinct work avoided. Existing 6.0 features, monitoring, rate limits, switches and repeated applications of a technique are excluded. Five run in the plugin. Another 46 use [Core](core.md). Offline P04 and eight conditional Core changes appear separately at the end, keeping their original identifiers for traceability.

| Checked builds | Plugin | Core | Total | Difference |
|---|---|---|---|---|
| A–D · 1.21.11 – 26.2 | 5 | 45 | 50 | W12 unavailable |
| E–H · 26.3 – 26.4.1 | 5 | 46 | 51 | W12 included |

The totals describe available techniques. Actual use depends on gameplay, configuration, class loading and exclusions. P01 requires drop processing, P02 regional pregeneration, P03 shared reads, P05 a decoration command and P06 player view management. See the [build matrix](compatibility.md) and [measurements](performance.md).

## Entities, paths, collisions and hoppers · 13

[How it works and how to roll back](mob7.md) · `mob`

| ID | Area | Change |
|---|---|---|
| M01 | Sensing | Start visibility sets small and grow as needed to reduce empty slots per mob |
| M02 | Sensing | Precompute distances for stable merge ranking of all nearby candidates |
| M03 | Attributes | Sanitize the base directly when all modifier sets are empty |
| M04 | Paths | Resolve stateless path result comparators once on demand |
| M05 | Paths | Release stale open-set references so old node chains can be collected |
| M06 | Paths | Classify neighbor hazards using a lookup table |
| M07 | Paths | Bind collision callbacks once per evaluator |
| M08 | Voxels | Fill contiguous bit ranges when constructing solid boxes |
| M09 | Voxels | Find occupied column limits by jumping over clear bits |
| M10 | Motion | Compute projected vectors without intermediate vector objects |
| M11 | Hoppers | Walk contiguous slots directly for standard inventories |
| M12 | Hoppers | Fuse intake translation and intersection tests |
| M13 | Items | Reject mismatched materials before expensive merge checks |

## Worlds, sections and structures · 9

[How it works and how to roll back](world7.md) · `world`

| ID | Area | Change |
|---|---|---|
| W01 | Biomes | Reuse coordinate prefixes across eight biome corners |
| W02 | Climate | Specialize the seven climate axes in distance calculations |
| W05 | Sections | Avoid counter maintenance for unchanged block states |
| W07 | Fluids | Store nearby hole decisions in bits for one spread operation |
| W08 | Block states | Use the property index to find its successor |
| W09 | Structures | Check membership directly in the immutable piece list |
| W10 | Structures | Accumulate a structure envelope in one pass |
| W11 | Templates | Return existing classified template entries directly |
| W12 | Heightmaps | Track unresolved heights by bit mask on builds E–H |

## Packets, NBT and identifiers · 12

[How it works and how to roll back](network7.md) · `network`

| ID | Area | Change |
|---|---|---|
| N03 | Packets | Write short ASCII strings directly into the output buffer |
| N04 | Packets | Encode enum sets directly into the wire mask |
| N05 | NBT | Reuse a traversal-local map entry cursor |
| N06 | NBT | Copy immutable scalar elements as a batch into an independent list |
| N07 | NBT | Resolve child lists and compounds without extra wrappers |
| N08 | SNBT | Check bare key grammar in one pass |
| N09 | SNBT | Append quoted values directly to the output builder |
| N10 | Buffers | Read complete ranges by absolute index without duplicate views |
| N11 | Identifiers | Reuse short identifier strings within each instance |
| N12 | Localization | Fuse language key concatenation to avoid intermediate strings |
| N13 | NBT | Emit anonymous compound wrappers inline for mixed lists |
| N14 | NBT | Remove primitive elements by copying two slices |

## Shared calculations, scheduling, maps and data structures · 12

[How it works and how to roll back](foundation7.md) · `foundation`

| ID | Area | Change |
|---|---|---|
| F01 | Volume scans | Advance the cursor by carry instead of dividing at every position |
| F02 | Coordinates | Reuse aligned bits when converting packed blocks to sections |
| F03 | Rotation | Bypass floating remainder for angles already in range |
| F04 | Sizing | Compute bit lengths and capacity bounds using leading zeros |
| F05 | Colors | Average four channels in parallel without cross-channel carries |
| F06 | Formatting | Prefilter formatting markers before creating a matcher |
| F08 | Text filtering | Allocate on first rejection and append accepted runs |
| F10 | Deque | Use bounded index wrapping and two contiguous copies on growth |
| F11 | Tick lookups | Avoid allocating a probe when the scheduled index is empty |
| F12 | Tick saves | Serialize zero or one queued tick without sorting and retain pending records |
| F13 | Maps | Copy dirty pixels by row or one contiguous full-width span |
| F14 | Random choice | Search cumulative bounds in large weighted tables without changing tickets |

## Plugin · 5

[How it works and how to roll back](features.md)

| ID | Area | Change |
|---|---|---|
| P01 | Drops | Index open recipients by material and rank live positions with bit counts |
| P02 | Pregeneration | Share full tile order and store only clipped boundary coordinates |
| P03 | Chunk reads | Reclaim cancelled waiter slots and skip world resolution for abandoned reads |
| P05 | Decorations | Reuse bubble-column checks for overlapping armor stands within one batch |
| P06 | Player views | Retain indexed queue nodes instead of removing and reinserting UUIDs on rotation |

## Changes excluded from the 51

| Identifier | Purpose | Reason for exclusion |
|---|---|---|
| P04 | [Offline region survey](tools.md) reads record headers in physical sector order | Runs offline, outside the server loop |
| W03, W04 | [Sky sources](world7.md) bulk fill and maximum | `ChunkAccess.initializeLightSources` immediately returns at both endpoints. This does not establish an improvement to the live lighting engine |
| W06 | [Palette counting](world7.md) | No caller on older builds. The newer biome path differs from ordinary section recounting |
| N01, N02 | [View differences and rectangles](network7.md) | No caller found for N01. On F–H, only a same-name internal reference was found for N02. No packet reduction for player movement is established |
| F07 | [Multiline text](foundation7.md) | No standard server caller found |
| F09 | [Dynamic list clearing](foundation7.md) | Requires a specific dynamic list. Common chests have fixed slots. Routine clearing of a qualifying list is unconfirmed |
| F15 | [Entity type buckets](foundation7.md) | The legacy manager differs from the Paper entity index. Routine use during entity changes is unconfirmed |

All eight builds were inspected for references by name, including inheritance and interface dispatch. `evidence/core/*.callers.tsv` shows potential direct caller counts and examples. Static references cannot prove runtime reachability, fast-path conditions or significant load. F06 may only run when reading a server code of conduct. F14 needs at least 128 weighted entries. Choose measurements that reflect actual workloads.
