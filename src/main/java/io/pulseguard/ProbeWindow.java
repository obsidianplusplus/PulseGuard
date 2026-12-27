package io.pulseguard;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

/**
 * Main-thread FIFO of speculative read-only metadata. A slot is never a generation request.
 * Every slot corresponds to a consecutive position in the current walk. Nothing here writes
 * progress. The queue owner alone may commit the front, even if the tail completes first.
 */
final class ProbeWindow {
    static final int CAPACITY = 8;
    static final int TIMEOUT = 100;
    private final CompletableFuture<?>[] futures = new CompletableFuture<?>[CAPACITY];
    private final long[] sent = new long[CAPACITY];
    private int head, size, target, hits;
    private boolean adaptive;

    void reset(boolean regional) {
        clear();
        adaptive = regional;
        target = regional ? 2 : 1;
        hits = 0;
    }

    int size() { return size; }
    int target() { return target; }
    boolean canAdd() { return size < target; }

    // A null slot means that this target was already fully loaded on the main thread.
    void add(CompletableFuture<?> future, long tick) {
        if (size >= CAPACITY) throw new IllegalStateException("pre-generation probe window overflow");
        int tail = (head + size++) & (CAPACITY - 1);
        futures[tail] = future;
        sent[tail] = tick;
    }
    long deadline() { return sent[head] + TIMEOUT; }
    CompletableFuture<?> take() {
        if (size == 0) throw new IllegalStateException("empty pre-generation probe window");
        CompletableFuture<?> f = futures[head];
        futures[head] = null;
        head = (head + 1) & (CAPACITY - 1);
        size--;
        return f;
    }
    void resolved(boolean generated) {
        if (!adaptive) return;
        if (!generated) {
            target = Math.max(1, target / 2);
            hits = 0;
        } else if (target < CAPACITY && ++hits >= target) {
            target *= 2;
            hits = 0;
        }
    }
    void clear() {
        Arrays.fill(futures,null);
        head = size = 0;
    }
}
