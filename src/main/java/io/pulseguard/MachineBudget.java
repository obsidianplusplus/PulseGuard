package io.pulseguard;

import java.util.Arrays;
import java.util.UUID;

/**
 * One main-thread table per signal. Four candidate slots, no scanning on a miss.
 * The key retains full signed block coordinates. Block, chunk and world objects never escape.
 */
final class MachineBudget {
    private static final int WAYS=4;
    private static final int RETENTION=400; // two 200 tick reporting windows
    private static final int SCALE=20; // fixed point tokens; one event costs 20 credits
    private static final int REJECT_THRESHOLD=3;
    private static final int PROBE_TICKS=100;

    record Hot(String world, int x, int y, int z, int side, int count, int hits, long waiting) {}

    private static final class Cell {
        UUID world;
        String name;
        int x,y,z,credits,rejects,backoff;
        long last, firstReject, until, epoch;
        int count,hits,previousCount,previousHits;

        void reset(UUID id,String name,int x,int y,int z,int full,long tick) {
            this.world=id; this.name=name;
            this.x=x; this.y=y; this.z=z;
            last=tick; epoch=tick/200;
            credits=full; until=firstReject=0;
            count=hits=previousCount=previousHits=rejects=backoff=0;
        }

        void record(long tick) {
            long now=tick/200;
            if (now!=epoch) {
                previousCount=epoch==now-1?count:0;
                previousHits=epoch==now-1?hits:0;
                epoch=now;
                count=hits=0;
            }
            if (count<Integer.MAX_VALUE) count++;
        }

        boolean restricted(long tick,int refill,int full,int pause) {
            long elapsed=tick-last;
            last=tick;
            // Cooling traffic does not extend the pause. One event gets through at recovery.
            if (until>tick) return true;
            if (until>0 && tick-until>=PROBE_TICKS) {
                until=0;
                backoff=0;
            }
            if (until>0 && tick-elapsed<until) {
                credits=SCALE;
            } else {
                credits=(int)Math.min(full,credits+elapsed*refill);
            }
            if (credits>=SCALE) {
                credits-=SCALE;
                return false;
            }
            if (rejects==0 || tick-firstReject>=20) {
                firstReject=tick;
                rejects=0;
            }
            if (++rejects>=REJECT_THRESHOLD) {
                until=tick+((long)pause<<backoff);
                backoff=Math.min(backoff+1,3);
                rejects=0;
            }
            return true;
        }
    }

    private final Cell[] slots;
    private final int shift,rate,full,pause;
    long total,hits,missed,trips;

    MachineBudget(int capacity,int shift,int rate,int burst,int pause) {
        if (capacity<WAYS || capacity>8192 || Integer.bitCount(capacity)!=1 ||
                shift<0 || shift>4 || rate<1 || rate>100000 || burst<1 || burst>100000 ||
                pause<1 || pause>100) throw new IllegalArgumentException("无效的机器限流参数");
        slots=new Cell[capacity];
        this.shift=shift;
        this.rate=rate;
        this.full=burst*SCALE;
        this.pause=pause;
    }

    private int start(UUID world,int x,int y,int z) {
        long h=world.getMostSignificantBits()^Long.rotateLeft(world.getLeastSignificantBits(),23);
        h^=x*0x9e3779b97f4a7c15L ^ y*0xc2b2ae3d27d4eb4fL ^ z*0x165667b19e3779f9L;
        h=(h^(h>>>33))*0xff51afd7ed558ccdL;
        return ((int)(h^(h>>>33)) & (slots.length/WAYS-1))*WAYS;
    }

    /** Returns a projected throttle decision. The listener separately checks permission to act. */
    boolean hit(UUID id,String name,int x,int y,int z,long tick) {
        total++;
        x>>=shift; y>>=shift; z>>=shift;
        int first=start(id,x,y,z);
        Cell c=null;
        int available=-1;
        for (int i=first;i<first+WAYS;i++) {
            Cell slot=slots[i];
            if (slot==null || (tick-slot.last>=RETENTION && tick-slot.until>=PROBE_TICKS)) {
                if (available<0) available=i;
            } else if (slot.x==x && slot.z==z && slot.y==y && id.equals(slot.world)) {
                c=slot;
                break;
            }
        }
        if (c==null) {
            if (available<0) { missed++; return false; }
            c=slots[available];
            if (c==null) slots[available]=c=new Cell();
            c.reset(id,name,x,y,z,full,tick);
        }
        c.record(tick);
        long before=c.until;
        if (!c.restricted(tick,rate,full,pause)) return false;
        if (before!=c.until) trips++;
        hits++;
        if (c.hits<Integer.MAX_VALUE) c.hits++;
        return true;
    }

    /** On demand only. Report one location per family and its live cooldown. */
    Hot hottest(long tick) {
        long epoch=tick/200;
        Cell leader=null;
        int count=0,excess=0;
        for (Cell cell:slots) {
            if (cell==null || cell.epoch<epoch-1) continue;
            int n=cell.count, h=cell.hits;
            if (cell.epoch==epoch) {
                n=(int)Math.min(Integer.MAX_VALUE,(long)n+cell.previousCount);
                h=(int)Math.min(Integer.MAX_VALUE,(long)h+cell.previousHits);
            }
            if (h>excess || (h==excess && n>count)) {
                leader=cell;
                count=n;
                excess=h;
            }
        }
        return leader==null?null:new Hot(leader.name,leader.x<<shift,leader.y<<shift,leader.z<<shift,
                1<<shift,count,excess,Math.max(0,leader.until-tick));
    }

    void unload(UUID world) {
        for (int i=0;i<slots.length;i++) {
            if (slots[i]!=null && world.equals(slots[i].world)) slots[i]=null;
        }
    }
    void clear() { Arrays.fill(slots,null); }
}
