package io.pulseguard;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * Main-thread only. One slot covers all event kinds in one world/chunk.
 * The caller rotates the windows every 200 ticks (10 seconds at 20 TPS).
 */
public final class Hotspots {
    public enum Kind { REDSTONE, PISTON, NATURAL, SPAWNER, DROPS, HOPPER, TNT, CHUNKS, FIREWORK }

    public record Row(UUID world, int x, int z, Kind kind, int count) {}

    private static final Kind[] KINDS = Kind.values();
    private static final int STRIDE = KINDS.length;

    private static final class Window {
        final UUID[] worlds;
        final long[] chunks;
        final int[] counts;
        int size;

        Window(int cap) {
            worlds = new UUID[cap];
            chunks = new long[cap];
            counts = new int[cap * STRIDE];
        }

        void reset() {
            Arrays.fill(worlds, 0, size, null);
            Arrays.fill(counts, 0, size * STRIDE, 0);
            size = 0;
        }

        Row row(int cell) {
            int index = cell / STRIDE;
            long chunk = chunks[index];
            return new Row(worlds[index], (int) (chunk >>> 32), (int) chunk,
                    KINDS[cell % STRIDE], counts[cell]);
        }
    }

    // Only the live window needs a lookup table. Zero denotes an empty slot.
    private final int[] slots;
    private Window current;
    private Window previous;
    private long missed;

    public Hotspots(int cap) {
        if (cap < 0 || cap > (Integer.MAX_VALUE - STRIDE) / STRIDE) {
            throw new IllegalArgumentException("Invalid chunk capacity: " + cap);
        }
        // Power of two, no more than 50% full, so probing always finds a free slot.
        slots = new int[Integer.highestOneBit(Math.max(1, 2 * cap - 1)) << 1];
        current = new Window(cap);
        previous = new Window(cap);
    }

    /** Returns zero for an untracked chunk at capacity. This path allocates no keys. */
    public int hit(UUID world, int chunkX, int chunkZ, Kind kind) {
        Objects.requireNonNull(world);
        int offset = kind.ordinal();
        long chunk = ((long) chunkX << 32) | (chunkZ & 0xffff_ffffL);
        int mask = slots.length - 1;
        int slot = hash(chunk, world) & mask;
        Window w = current;
        int index;
        while ((index = slots[slot] - 1) >= 0) {
            if (w.chunks[index] == chunk && world.equals(w.worlds[index])) {
                int cell = index * STRIDE + offset;
                if (w.counts[cell] < Integer.MAX_VALUE) {
                    w.counts[cell]++;
                }
                return w.counts[cell];
            }
            slot = (slot + 1) & mask;
        }
        if (w.size == w.worlds.length) {
            if (missed < Long.MAX_VALUE) {
                missed++;
            }
            return 0;
        }
        index = w.size++;
        slots[slot] = index + 1;
        w.worlds[index] = world;
        w.chunks[index] = chunk;
        w.counts[index * STRIDE + offset] = 1;
        return 1;
    }

    // Mix both signed coordinates, including long lines of chunks with the same Z.
    private static int hash(long chunk, UUID world) {
        long h = chunk ^ world.getMostSignificantBits() ^ Long.rotateLeft(world.getLeastSignificantBits(), 17);
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        h = (h ^ (h >>> 27)) * 0x94d049bb133111ebL;
        return (int) (h ^ (h >>> 31));
    }

    public long missed() {
        return missed;
    }

    public void rotate() {
        if(current.size>0)Arrays.fill(slots,0);
        Window recycled = previous;
        previous = current;
        current = recycled;
        current.reset();
        missed = 0;
    }

    public void clear() {
        current.reset();
        previous.reset();
        Arrays.fill(slots, 0);
        missed = 0;
    }

    /**
     * Uses the last completed window, or the live one if that window is empty.
     * A null filter ranks all chunk/kind pairs. Ties use chunk insertion order
     * followed by kind declaration order. Only the requested leaders are retained.
     */
    public List<Row> top(int limit, Kind filter) {
        Window w = previous.size == 0 ? current : previous;
        if (limit <= 0 || w.size == 0) {
            return List.of();
        }
        PriorityQueue<Integer> leaders = new PriorityQueue<>(Math.min(limit, 32), (a, b) -> {
            int order = Integer.compare(w.counts[a], w.counts[b]);
            return order != 0 ? order : Integer.compare(b, a);
        });
        int step = filter == null ? 1 : STRIDE;
        int start = filter == null ? 0 : filter.ordinal();
        int end = w.size * STRIDE;
        for (int cell = start; cell < end; cell += step) {
            int count = w.counts[cell];
            if (count == 0) {
                continue;
            }
            if (leaders.size() == limit) {
                if (count <= w.counts[leaders.element()]) {
                    continue;
                }
                leaders.remove();
            }
            leaders.add(cell);
        }
        Row[] rows = new Row[leaders.size()];
        for (int i = rows.length - 1; i >= 0; i--) {
            rows[i] = w.row(leaders.remove());
        }
        return List.of(rows);
    }
}
