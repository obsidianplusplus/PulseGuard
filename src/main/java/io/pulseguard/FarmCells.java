package io.pulseguard;

import java.util.*;

/** Main-thread only. The section index holds coordinates, not Bukkit references. */
final class FarmCells {
    static final int PERIOD = 100;
    record Key(UUID world, String name, int x, int y, int z, boolean villagers) {}
    record Row(Key key, int distinct, int paths, int skipped) {}
    enum Cause { BREED, NATURAL, SPAWNER }

    static final class Cell {
        // A UUID maps to one of 512 bits. Collisions can only reduce measured density.
        private final long[] bits = new long[8];
        private long epoch;
        private int current, last, paths, lastPaths, skipped, lastSkipped;
        private final int[] attempts = new int[Cause.values().length];

        Cell(long epoch) { this.epoch = epoch; }
        void advance(long next) {
            if (epoch==next) return;
            boolean contiguous=next==epoch+1;
            last=contiguous?current:0;
            lastPaths=contiguous?paths:0;
            lastSkipped=contiguous?skipped:0;
            current=paths=skipped=0;
            Arrays.fill(bits,0L);
            Arrays.fill(attempts,0);
            epoch=next;
        }
        void touch(UUID id, boolean path) {
            if (path && paths<Integer.MAX_VALUE) paths++;
            int b=mix(id)&511;
            long mask=1L<<(b&63);
            if ((bits[b>>>6]&mask)==0) {
                bits[b>>>6]|=mask;
                current++;
            }
        }
        int distinct() { return Math.max(current,last); }
        boolean excess(Cause kind, int budget) {
            if (budget<=0) return false;
            int index=kind.ordinal();
            if (attempts[index]<budget) {
                attempts[index]++;
                return false;
            }
            return true;
        }
        void skip() { skipped++; }
        Row row(Key key, long now) {
            if (epoch==now) return new Row(key,distinct(),paths+lastPaths,skipped+lastSkipped);
            if (epoch==now-1) return new Row(key,current,paths,skipped);
            return null;
        }
    }

    private final LinkedHashMap<Key,Cell> live=new LinkedHashMap<>(128,0.75f,true);
    private final int capacity;
    private long overflow;
    FarmCells(int capacity) { this.capacity=capacity; }

    Cell get(Key key, long tick, boolean create) {
        long epoch=tick/PERIOD;
        Cell cell=live.get(key);
        if (cell==null) {
            if (!create) return null;
            if (live.size()>=capacity) {
                // Access order keeps the oldest visible at the head. Do not scan for victims.
                if (live.firstEntry().getValue().epoch>=epoch-1) {
                    overflow++;
                    return null;
                }
                live.pollFirstEntry();
            }
            cell=new Cell(epoch);
            live.put(key,cell);
        } else cell.advance(epoch);
        return cell;
    }
    long overflow() { return overflow; }
    void unload(UUID id) { live.keySet().removeIf(k -> k.world.equals(id)); }
    void clear() { live.clear(); }

    List<Row> leaders(long tick,int limit) {
        Comparator<Row> order=Comparator.comparingInt(Row::distinct)
                .thenComparingInt(Row::paths).thenComparingInt(Row::skipped);
        PriorityQueue<Row> heap=new PriorityQueue<>(order);
        for (var e:live.entrySet()) {
            Row row=e.getValue().row(e.getKey(),tick/PERIOD);
            if (row==null || row.distinct==0) continue;
            if (heap.size()<limit) heap.add(row);
            else if (order.compare(row,heap.element())>0) { heap.remove(); heap.add(row); }
        }
        List<Row> rows=new ArrayList<>(heap);
        rows.sort(order.reversed());
        return rows;
    }

    private static int mix(UUID id) {
        long x=id.getLeastSignificantBits()^Long.rotateLeft(id.getMostSignificantBits(),23);
        x=(x^(x>>>33))*0xff51afd7ed558ccdL;
        x=(x^(x>>>33))*0xc4ceb9fe1a85ec53L;
        return (int)(x^(x>>>33));
    }

    static final class Paths {
        private static final int SIZE=8192;
        private final UUID[] mobs=new UUID[SIZE], worlds=new UUID[SIZE];
        private final int[] x=new int[SIZE], y=new int[SIZE], z=new int[SIZE];
        private final long[] last=new long[SIZE], protectedUntil=new long[SIZE];

        void protect(UUID id, long tick, int grace) {
            int i=mix(id)&(SIZE-1);
            // A collision only gives another entity the same exemption.
            protectedUntil[i]=Math.max(protectedUntil[i],tick+grace);
            mobs[i]=null;
        }
        boolean protectedAt(UUID id, long tick) {
            return tick<protectedUntil[mix(id)&(SIZE-1)];
        }
        boolean repeated(UUID id, UUID world, int tx,int ty,int tz, long tick, int gap) {
            int i=mix(id)&(SIZE-1);
            if (gap<=0 || tick<protectedUntil[i]) return false;
            if (id.equals(mobs[i]) && world.equals(worlds[i])
                    && tx==x[i] && ty==y[i] && tz==z[i]
                    && tick>=last[i] && tick-last[i]<gap) return true;
            mobs[i]=id; worlds[i]=world;
            x[i]=tx; y[i]=ty; z[i]=tz; last[i]=tick;
            return false;
        }
        void forget() {
            Arrays.fill(mobs,null);
            Arrays.fill(worlds,null);
        }
    }
}
