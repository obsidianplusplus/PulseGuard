# Collisions, rays and nearest points
[简体中文](../zh-CN/collision.md) · [English](../en/collision.md)

Collision handling first finds nearby candidates, then determines where a line, movement or point meets geometry. Version 6.0 targets three geometry operations in the second stage. The server retains its entity counts, candidate lists, pushing rules, damage and redstone trigger rules. If finding nearby entities dominates the profile, the gain here may be small.

## Enabling, checking and rolling back

Follow [Core installation](core.md) and place `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`. Farm and machine interventions can stay disabled. Check `/pulse core` and the [site list](sites.md). Full coverage requires both `AABB` and `VoxelShape` to load and match their input and output fingerprints. These counters indicate class transformations, without measuring call frequency.

To roll back, stop the server, remove the startup argument and restart. Neither `/pulse mode observe` nor `/pulse reload` can undo startup transformations. Verify other agents modifying hit detection or spatial calculations separately.

## Three ways to reduce computation or allocation

### Defer projection in ray and plane intersection

`AABB.clipPoint` first obtains the ray parameter `t` at a candidate face. The original implementation also projects onto two other axes before testing `t`. The first projection now runs only if `0 < t < current best`. The second runs only when the first lies within its allowed range. Intersections behind the origin, beyond the segment or behind a nearer hit avoid two multiplications and two additions. Rejecting the first projection saves the second. Face order, strict comparisons, the original `1.0E-7` tolerance and the condition for storing the nearest distance stay unchanged.

### Answer the swept collision question directly

`AABB.collidedAlongVector` only asks whether there is a hit. Box inflation, both endpoint containment checks and candidate order stay intact. When both endpoints lie outside, the specialized test examines the corresponding entry face in X, Y, Z order and stops on the first valid hit. This avoids a nearest-intersection search, the single-element distance array and construction of a hit vector and Optional. Only the Boolean `clip(...).isPresent()` branch qualifies.

Subclasses of the box or either endpoint retain the original virtual call. Rays returning coordinates or direction still search for the nearest intersection. Small movements, endpoint contact and starts inside the box retain their original comparisons and containment rules.

### Materialize only the winning point on complex shapes

`VoxelShape.closestPointTo` continues to obtain the box list from the shape and clamp X, Y and Z in the same order before comparing squared distances. A new best candidate updates three local doubles. The result vector is constructed after traversal. Five successive improvements yield one vector construction instead of five. Actual heap allocation depends on JIT behavior.

Each version uses its existing `Mth.clamp` or `Math.clamp`. Equal distances keep the first candidate. An empty shape or lack of distances strictly below Double.MAX_VALUE yields an empty result. No result is shared across worlds, times or entities.

## Comparison with plugin and server sources

| GitHub example | Scope | Decision for this release |
|---|---|---|
| [Moonrise VoxelShapeMixin](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/VoxelShapeMixin.java#L871-L897) | Find the nearest point by traversing previously computed shape boxes | Retain the existing Paper shape reuse and defer result vector construction |
| [Leaf EntityCollisionCache](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/src/main/java/org/dreeam/leaf/world/EntityCollisionCache.java#L7-L21) | Clearable lists of candidate shapes and entity boxes | Reusing these lists requires reentrancy and invalidation checks. This release uses method-local values |
| [TAB CollisionManager](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/shared/src/main/java/me/neznamy/tab/shared/features/nametags/CollisionManager.java#L60-L111) | Compare collision rules and update viewer scoreboard teams as needed | This is a rules and synchronization mechanism. PulseGuard keeps existing player team collision rules |

## Comparison on real runtime classes

On JDK 25, `GeometryProbe` ran on Paper 1.21.11 #133 and 26.4.1 #90 runtime classes before and after the isolated collision transformations. Each build tested 100,000 inputs covering ray results, swept hits and nearest points of a compound shape. The first 2,197 starting positions form a Cartesian product of 13 component values including signed zero, the tolerance and adjacent floating-point values, infinities and NaN. Results include Booleans and raw double bits of each present vector component.

| Build | Ray hits | Swept hits | Nearest points | Output files for that build |
|---|---|---|---|---|
| 1.21.11 #133 | 4,357 | 8,354 | 98,803 | Byte-for-byte match |
| 26.4.1 #90 | 4,357 | 8,354 | 98,803 | Byte-for-byte match |

Compare only within one build. Versions can produce different bytes due to underlying implementation changes. No Paper world was started and player movement TPS was not measured. Separate JUnit checks cover ties, subclass dispatch, invalid inputs and construction of just one result vector.

### Reproduce from source

[Build the source](build.md) and set `PAPER_CP` to the actual generated server core, matching API and complete runtime libraries. Run these Bash commands from the source root to compare the original classes against the full Core in a fresh temporary directory. On Windows adjust environment syntax, use semicolon classpath separators and compare hashes with Get-FileHash in PowerShell.

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none -cp "$PAPER_CP" -d "$probe_dir" verify/GeometryProbe.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/base.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/core.bin"
cmp "$probe_dir/base.bin" "$probe_dir/core.bin"
~~~

Check that Core fingerprints match the selected build. Untransformed runs can also produce identical bytes. For missing classes, check whether the launcher was used alone or runtime dependencies were omitted. The source archive contains original result summaries in `evidence/core/6.0.0/geometry-summary.txt`.

## Checks on a live server

1. Compare the plugin alone and the plugin with Core on identical world copies and plugins. Build a repeating route through slabs, fences, trapdoors and corners. Skim walls, cross edges and fire projectiles along walls.
2. Check projectile hit faces, boats and minecarts at edges, protection rules and anti-cheat decisions. Verify timing for pressure plates and redstone. Include P95, P99, geometry stack share and allocation rate in the performance record.
3. When the corresponding calls are absent from hot stacks, hit counts cannot predict a speedup. Roll back on clipping, incorrect target blocks or increased rubber-banding. Keep coordinates, velocity, block orientation and reproduction steps. See the [field guide](fieldguide.md).
