package io.pulseguard;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MachineBudgetTest {
    private static final UUID ID=new UUID(11,22);

    private static boolean at(MachineBudget b,long tick) { return b.hit(ID,"mine",1,3,4,tick); }

    @Test void exactCoordinatesAndNegativeGridBoundaries() {
        MachineBudget b=new MachineBudget(64,3,3,1,10);
        assertFalse(b.hit(ID,"a",-1,0,-8,0));
        assertTrue(b.hit(ID,"a",-8,7,-1,0));
        assertFalse(b.hit(ID,"a",-9,7,-1,0));
        assertFalse(b.hit(ID,"a",-8,8,-1,0));
        assertFalse(b.hit(ID,"a",0,7,-1,0));
        assertFalse(b.hit(new UUID(0,1),"b",-8,7,-1,0));
        assertEquals(new MachineBudget.Hot("a",-8,0,-8,8,2,1,0L),b.hottest(0));
        b.unload(ID);
        assertEquals("b",b.hottest(0).world());
        b.clear();
        assertNull(b.hottest(0));
    }

    @Test void tokenRefillPreservesFractionsWithoutFixedWindowBurst() {
        MachineBudget b=new MachineBudget(64,0,3,2,20);
        assertFalse(at(b,199));
        assertFalse(at(b,199));
        assertTrue(at(b,200));
        assertTrue(at(b,205));
        assertFalse(at(b,206));
        assertFalse(at(b,213));
        assertFalse(at(b,219));
        assertTrue(at(b,219));
        assertEquals(1,b.trips); // rejections at 200, 205 and 219 fall within 20 ticks
        assertEquals(8,b.hottest(220).count());
        assertEquals(6,b.hottest(400).count());
        assertNull(b.hottest(600));
    }

    @Test void escalatingBreakersAllowRecoveryProbeAndEventuallyReset() {
        MachineBudget b=new MachineBudget(64,0,20,5,10);
        for(int i=0;i<5;i++) assertFalse(at(b,0));
        long t=0;
        for(int pause:new int[]{10,20,40,80,80}) {
            for(int i=0;i<3;i++) assertTrue(at(b,t));
            assertEquals(pause,b.hottest(t).waiting());
            t+=pause;
            assertTrue(at(b,t-1));
            assertFalse(at(b,t));
        }
        assertEquals(5,b.trips);
        for(int i=0;i<5;i++) assertFalse(at(b,t+105));
        for(int i=0;i<3;i++) assertTrue(at(b,t+105));
        assertEquals(10,b.hottest(t+105).waiting());

        // A long cool-off does not discard an otherwise idle cell before its recovery probe.
        MachineBudget longPause=new MachineBudget(64,0,20,5,100);
        for(int i=0;i<5;i++) assertFalse(at(longPause,0));
        long elapsed=0;
        for(int pause:new int[]{100,200,400,800}) {
            for(int i=0;i<3;i++) assertTrue(at(longPause,elapsed));
            assertEquals(pause,longPause.hottest(elapsed).waiting());
            elapsed+=pause;
            assertFalse(at(longPause,elapsed));
        }
        assertTrue(at(longPause,elapsed));
    }

    @Test void fullSetsFailOpenWithoutEvictingActiveCooldowns() {
        MachineBudget b=new MachineBudget(4,0,1,1,100);
        for(int x=0;x<4;x++) assertFalse(b.hit(ID,"a",x,0,0,0));
        assertFalse(b.hit(ID,"a",4,0,0,1));
        assertEquals(1,b.missed);
        assertTrue(b.hit(ID,"a",0,0,0,1));
        assertFalse(b.hit(ID,"a",4,0,0,400));
        assertEquals(1,b.missed);
        assertTrue(b.hit(ID,"a",4,0,0,401));
    }

    @Test void millionAttemptsHaveBoundedInterventionAndNoCrossWorldState() {
        MachineBudget b=new MachineBudget(64,0,2,8,10);
        for(int i=0;i<1_000_000;i++) at(b,2);
        assertEquals(1_000_000,b.total);
        assertEquals(999992,b.hits);
        assertEquals(1,b.trips);
        assertFalse(b.hit(new UUID(0,0),"other",1,3,4,2));
        assertEquals(0,b.missed);
    }
}
