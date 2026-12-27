package io.pulseguard;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ControlTest {
    private static Governor normal() { return new Governor(32,41,52,2,4); }
    private void ticks(Governor g,int n,double ms) { for(int i=0;i<n;i++) g.record(ms); }

    @Test void warmupAndOutliers() {
        var g=normal();
        ticks(g,199,10);
        assertFalse(g.safeToGenerate());
        g.record(10);
        assertTrue(g.safeToGenerate());
        g.record(20000);
        assertFalse(g.safeToGenerate());
        ticks(g,99,10);
        assertEquals(10,g.sample().p95());
        assertEquals(20000,g.sample().peak());
        assertEquals(1,g.sample().late());
        ticks(g,110,10);
        assertEquals(Governor.Band.NORMAL,g.band());
        assertFalse(g.record(Double.NaN));
        assertFalse(g.record(-1));
    }
    @Test void hysteresisAndCooldown() {
        var g=normal();
        ticks(g,299,55);
        assertEquals(Governor.Band.NORMAL,g.band());
        g.record(55);
        assertEquals(Governor.Band.BUSY,g.band());
        ticks(g,200,55);
        assertEquals(Governor.Band.CRITICAL,g.band());
        ticks(g,400,20);
        assertEquals(Governor.Band.CRITICAL,g.band());
        ticks(g,100,20);
        assertEquals(Governor.Band.BUSY,g.band());
        ticks(g,400,20);
        assertEquals(Governor.Band.NORMAL,g.band());
        g.record(45);
        ticks(g,39,12);
        assertFalse(g.safeToGenerate());
        g.record(12);
        assertTrue(g.safeToGenerate());
    }
    @Test void periodicTailPressureIsNotHiddenByMean() {
        Governor g=normal();
        for(int i=0;i<600;i++) g.record(i%10==0?90:15);
        assertTrue(g.sample().average()<32);
        assertEquals(90,g.sample().p95());
        assertEquals(Governor.Band.CRITICAL,g.band());
    }
    @Test void propertyFloorAndExternalOwner() {
        var k=new WorldTuner.Knob();
        var current=new AtomicLong(8);
        for(int i=0;i<10;i++) k.revise(current::get,current::set,8,5,1,false);
        assertEquals(5,current.get());
        assertTrue(k.owned());
        current.set(7);
        k.revise(current::get,current::set,5,2,1,false);
        assertTrue(k.conflict());
        k.release(current::get,current::set);
        assertEquals(7,current.get());
    }
    @Test void originalBelowFloorDoesNotIncrease() {
        var prop=new WorldTuner.Knob();
        var current=new AtomicLong(3);
        prop.revise(current::get,current::set,5,6,1,false);
        assertEquals(3,current.get());
        assertFalse(prop.owned());
        current.set(0);
        prop.revise(current::get,current::set,0,0,3,true);
        assertEquals(0,current.get());
    }
    @Test void pathBudgetRejectsOnlyRepeatsAndFailsOpenOnCollision() {
        var budget=new PathBudget(4);
        var a=new UUID(0,7); var b=new UUID(7,0);
        assertFalse(budget.suppress(a,3));
        assertTrue(budget.suppress(a,6));
        assertFalse(budget.suppress(a,7));
        assertFalse(budget.suppress(b,7));
        assertFalse(budget.suppress(a,7));
        budget.clear();
        assertFalse(budget.suppress(a,7));
    }
}
