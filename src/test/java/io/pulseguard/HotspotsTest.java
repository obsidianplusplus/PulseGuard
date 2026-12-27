package io.pulseguard;

import io.pulseguard.Hotspots.Kind;
import io.pulseguard.Hotspots.Row;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotspotsTest {
    private static final UUID WORLD = new UUID(101, 202);
    private static final UUID OTHER = new UUID(202, 101);

    @Test
    void capacityAppliesToChunkKeysAndCountsEveryMiss() {
        Hotspots map = new Hotspots(2);
        assertEquals(1, map.hit(WORLD, -1, 0, Kind.PISTON));
        assertEquals(1, map.hit(OTHER, -1, 0, Kind.PISTON));
        assertEquals(0, map.hit(WORLD, 0, -1, Kind.PISTON));
        assertEquals(0, map.hit(WORLD, 0, -1, Kind.NATURAL));
        assertEquals(2, map.missed());
        assertEquals(2, map.hit(new UUID(101, 202), -1, 0, Kind.PISTON));
        assertEquals(1, map.hit(WORLD, -1, 0, Kind.NATURAL));
        assertEquals(List.of(
                new Row(WORLD, -1, 0, Kind.PISTON, 2),
                new Row(WORLD, -1, 0, Kind.NATURAL, 1),
                new Row(OTHER, -1, 0, Kind.PISTON, 1)), map.top(10, null));
        assertEquals(2, map.missed());
    }

    @Test
    void rotationKeepsExactlyOneCompleteWindowAndClearDropsBoth() {
        Hotspots map = new Hotspots(1);
        map.hit(WORLD, 1, 2, Kind.SPAWNER);
        map.hit(WORLD, 1, 2, Kind.SPAWNER);
        map.hit(WORLD, 1, 3, Kind.SPAWNER);
        List<Row> first = map.top(1, null);
        map.rotate();
        assertEquals(0, map.missed());
        assertEquals(1, map.hit(WORLD, 1, 3, Kind.DROPS));
        assertTrue(map.top(1, Kind.DROPS).isEmpty());
        assertEquals(first, map.top(1, null));
        map.rotate();
        assertEquals(List.of(new Row(WORLD, 1, 3, Kind.DROPS, 1)), map.top(1, null));
        assertEquals(1, map.hit(WORLD, 1, 2, Kind.SPAWNER));
        assertEquals(0, map.hit(OTHER, 1, 2, Kind.FIREWORK));
        map.clear();
        assertEquals(0, map.missed());
        assertTrue(map.top(10, null).isEmpty());
        assertEquals(1, map.hit(OTHER, 1, 2, Kind.FIREWORK));
        assertEquals(List.of(new Row(WORLD, 1, 2, Kind.SPAWNER, 2)), first);
    }

    @Test
    void fallsBackToCurrentAfterAnEmptyWindowAndPreservesSignedCoordinates() {
        Hotspots map = new Hotspots(2);
        map.hit(WORLD, -1, -1, Kind.REDSTONE);
        map.rotate();
        map.rotate();
        assertTrue(map.top(1, null).isEmpty());
        int x = Integer.MIN_VALUE;
        int z = Integer.MAX_VALUE;
        map.hit(WORLD, x, z, Kind.CHUNKS);
        map.hit(WORLD, z, x, Kind.CHUNKS);
        map.hit(WORLD, z, x, Kind.CHUNKS);
        assertEquals(List.of(new Row(WORLD, z, x, Kind.CHUNKS, 2),
                new Row(WORLD, x, z, Kind.CHUNKS, 1)), map.top(Integer.MAX_VALUE, null));
        assertTrue(map.top(0, null).isEmpty());
        assertTrue(map.top(-1, Kind.CHUNKS).isEmpty());
    }

    @Test
    void zeroCapacityAlwaysFailsOpenAndInvalidSizesAreRejected() {
        Hotspots map = new Hotspots(0);
        assertEquals(0, map.hit(WORLD, 7, 7, Kind.HOPPER));
        assertEquals(1, map.missed());
        assertTrue(map.top(3, null).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new Hotspots(-1));
        assertThrows(IllegalArgumentException.class, () -> new Hotspots(Integer.MAX_VALUE));
    }

    @Test
    void rotatingTableMatchesReferenceForCollisionsFiltersAndTies() {
        record Key(UUID world, int x, int z) {}
        int cap = 64;
        Hotspots map = new Hotspots(cap);
        Random random = new Random(99214L);
        Kind[] kinds = Kind.values();
        for (int window = 0; window < 12; window++) {
            Map<Key, int[]> reference = new LinkedHashMap<>();
            long missed = 0;
            for (int i = 0; i < 2_000; i++) {
                Key k = new Key(random.nextBoolean() ? WORLD : OTHER, random.nextInt(65) - 32, 0);
                Kind kind = kinds[random.nextInt(kinds.length)];
                if (!reference.containsKey(k) && reference.size() < cap) {
                    reference.put(k, new int[kinds.length]);
                }
                int[] row = reference.get(k);
                int expected = row == null ? 0 : ++row[kind.ordinal()];
                if (row == null) {
                    missed++;
                }
                assertEquals(expected, map.hit(k.world(), k.x(), k.z(), kind));
            }
            assertEquals(missed, map.missed());
            map.rotate();
            List<Row> expected = new ArrayList<>();
            reference.forEach((k, counts) -> {
                for (Kind kind : kinds) {
                    int count = counts[kind.ordinal()];
                    if (count > 0) {
                        expected.add(new Row(k.world(), k.x(), k.z(), kind, count));
                    }
                }
            });
            expected.sort(Comparator.comparingInt(Row::count).reversed());
            assertEquals(expected.stream().limit(13).toList(), map.top(13, null));
            for (Kind kind : kinds) {
                assertEquals(expected.stream().filter(r -> r.kind() == kind).limit(5).toList(),
                        map.top(5, kind));
            }
        }
    }
}
