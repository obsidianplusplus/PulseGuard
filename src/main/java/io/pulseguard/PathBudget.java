package io.pulseguard;

import java.util.*;

/** Per-mob spacing, no persistent entity modifications or world references. */
final class PathBudget {
    private final UUID[] ids=new UUID[8192];
    private final long[] last=new long[ids.length];
    private final int gap;
    PathBudget(int gap) { this.gap=gap; }
    boolean suppress(UUID id,long tick) {
        int i=(id.hashCode() ^ (id.hashCode()>>>16)) & (ids.length-1);
        // Collisions evict an old entry. Never use another mob's budget.
        if (id.equals(ids[i]) && tick>=last[i] && tick-last[i]<gap) return true;
        ids[i]=id;
        last[i]=tick;
        return false;
    }
    void clear() { Arrays.fill(ids,null); }
}
