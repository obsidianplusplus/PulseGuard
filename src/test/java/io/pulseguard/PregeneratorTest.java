package io.pulseguard;

import io.pulseguard.Pregenerator.Area;
import io.pulseguard.Pregenerator.Point;
import io.pulseguard.Pregenerator.Queue;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PregeneratorTest {
    private static final UUID WORLD = new UUID(1, 2);
    private static final Area SMALL = area(0, 0, 1);

    @Test void unloadDropsPendingOnlyForMatchingWorld() {
        Queue q=new Queue();
        assertTrue(q.start(SMALL));
        q.advance(true);
        q.submitted(new CompletableFuture<>());
        q.unload(new UUID(11, 22));
        assertFalse(q.start(SMALL));
        q.unload(WORLD);
        assertTrue(q.start(SMALL));
    }

    private static Area area(int x, int z, int radius) {
        return new Area(WORLD, "world", x, z, radius);
    }

    @Test
    void squareSpiralNeverRepeatsOrSkipsChunks() {
        Area a = area(-18, -200, 128);
        assertEquals(66_049, a.total());
        assertEquals(new Point(-18, -200), a.at(0));
        HashSet<Point> visited = new HashSet<>();
        Point previous = null;
        for (int i = 0; i < a.total(); i++) {
            Point p = a.at(i);
            assertTrue(visited.add(p));
            assertTrue(Math.abs(p.x() - a.x()) <= a.radius());
            assertTrue(Math.abs(p.z() - a.z()) <= a.radius());
            if (previous != null) {
                assertEquals(1, Math.abs(p.x() - previous.x()) + Math.abs(p.z() - previous.z()));
            }
            previous = p;
        }
        assertThrows(IndexOutOfBoundsException.class, () -> a.at(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> a.at(a.total()));
    }

    @Test
    void allBlockEdgesMustFitIncludingNegativeAndExtremeCoordinates() {
        assertTrue(SMALL.inside(8, 8, 48));
        assertFalse(SMALL.inside(8, 8, 47.99));
        assertFalse(SMALL.inside(8.01, 8, 48));
        assertFalse(SMALL.inside(8, 7.99, 48));
        assertEquals(9, area(-1_874_998, 1_874_997, 1).total());
        assertThrows(IllegalArgumentException.class, () -> area(-1_874_999, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> area(0, 1_874_998, 1));
        assertThrows(IllegalArgumentException.class, () -> area(Integer.MIN_VALUE, 0, 128));
        assertThrows(IllegalArgumentException.class, () -> area(0, Integer.MAX_VALUE, 128));
        assertThrows(IllegalArgumentException.class, () -> area(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> area(0, 0, 129));
    }

    @Test
    void disabledByDefaultAndBothPauseConditionsMustClear() {
        Queue q = new Queue();
        for (int i = 0; i < 100; i++) assertNull(q.advance(true));
        assertTrue(q.start(SMALL));
        assertFalse(q.start(SMALL));
        assertNull(q.advance(false));
        q.pause(true);
        assertNull(q.advance(true));
        q.pause(false);
        assertNull(q.advance(false));
        assertEquals(SMALL.at(0), q.advance(true));
        CompletableFuture<Object> request = new CompletableFuture<>();
        q.submitted(request);
        for (int i = 0; i < 500; i++) assertNull(q.advance(true));
        q.pause(true);
        request.complete(new Object());
        assertNull(q.advance(true));
        assertTrue(q.status().contains("1/9"));
        q.pause(false);
        assertNull(q.advance(false));
        assertEquals(SMALL.at(1), q.advance(true));
    }

    @Test
    void immediateCompletionsRespectFourTickCadenceAndFinishExactlyOnce() {
        Queue q = new Queue();
        assertTrue(q.start(SMALL));
        int count = 0;
        for (int tick = 0; tick < 60; tick++) {
            Point p = q.advance(true);
            if (p == null) continue;
            assertEquals(count * 4, tick);
            assertEquals(SMALL.at(count++), p);
            q.submitted(CompletableFuture.completedFuture(p));
        }
        assertEquals(9, count);
        assertTrue(q.status().contains("已完成"));
        assertTrue(q.status().contains("9/9"));
    }

    @Test
    void stopWaitsForOutstandingWorkAndCannotBypassThrottle() {
        Queue q = new Queue();
        q.start(SMALL);
        q.advance(true);
        CompletableFuture<Object> pending = new CompletableFuture<>();
        q.submitted(pending);
        q.stop("已停止");
        assertFalse(q.start(SMALL));
        assertFalse(pending.isCancelled());
        pending.complete(new Object());
        assertNull(q.advance(true));
        assertTrue(q.start(SMALL));
        assertNull(q.advance(true));
        assertNull(q.advance(true));
        assertEquals(SMALL.at(0), q.advance(true));
    }

    @Test
    void missingFailedAndCancelledResultsAllStopWithoutSkippingAhead() {
        CompletableFuture<Object> cancelled = new CompletableFuture<>();
        cancelled.cancel(false);
        for (CompletableFuture<?> result : List.of(cancelled, CompletableFuture.completedFuture(null),
                CompletableFuture.failedFuture(new IllegalStateException()))) {
            Queue q = new Queue();
            q.start(SMALL);
            q.advance(true);
            q.submitted(result);
            for (int i = 0; i < 10; i++) assertNull(q.advance(true));
            assertTrue(q.status().contains("终止"));
            assertTrue(q.status().contains("0/9"));
            assertTrue(q.start(SMALL));
        }
    }

    @Test
    void closeDetachesWithoutCancellingServerWork() {
        Queue q = new Queue();
        q.start(SMALL);
        q.advance(true);
        CompletableFuture<Object> pending = new CompletableFuture<>();
        q.submitted(pending);
        q.close();
        assertTrue(pending.complete(new Object()));
        assertFalse(q.start(SMALL));
        assertNull(q.advance(true));
        assertFalse(q.status().contains("world"));
    }
}
