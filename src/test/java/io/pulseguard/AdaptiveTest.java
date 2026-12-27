package io.pulseguard;

import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdaptiveTest {
    private final Options defaults=Options.read(new YamlConfiguration());
    @Test void localPressureDebouncesAndResets() {
        var p=new ChunkFlow.Pressure();
        p.sample(true);
        assertFalse(p.high());
        p.sample(true);
        assertEquals(1,p.extra());
        p.sample(true);p.sample(true);p.sample(true);
        assertEquals(2,p.extra());
        p.sample(false);
        assertEquals(2,p.extra());
        for(int i=0;i<7;i++)p.sample(false);
        assertEquals(0,p.score);
        assertFalse(ChunkFlow.above(50000,0));
        assertTrue(ChunkFlow.above(10,10));
    }
    @Test void generationGateHonorsHeapPlayersAndTickConditions() {
        YamlConfiguration c=new YamlConfiguration();
        c.set("chunks.pregen-max-players",10);
        var flow=new ChunkFlow(Options.read(c),Set.of());
        assertTrue(flow.safe(true,30,9));
        assertFalse(flow.safe(false,30,9));
        assertFalse(flow.safe(true,90,9));
        assertFalse(flow.safe(true,30,11));
        assertTrue(flow.safe(true,30,10));
    }
    @Test void clientSignalIgnoresBriefLagAndTravel() {
        var s=new ClientBudget.Signal();
        for(int i=0;i<2;i++) assertEquals(ClientBudget.Reason.FREE,s.measure(0,290,false,Governor.Band.BUSY,defaults));
        assertEquals(ClientBudget.Reason.LATENCY,s.measure(0,275,false,Governor.Band.CRITICAL,defaults));
        assertEquals(ClientBudget.Reason.FREE,s.measure(0,720,false,Governor.Band.NORMAL,defaults));
        assertEquals(ClientBudget.Reason.AWAY,s.measure(300,20,false,Governor.Band.NORMAL,defaults));
        assertEquals(ClientBudget.Reason.FREE,s.measure(300,20,true,Governor.Band.NORMAL,defaults));
        assertEquals(4,ClientBudget.State.target(16,4,32));
        assertEquals(3,ClientBudget.State.target(14,6,3));
    }
    @Test void optionalLimitsRejectNonsense() {
        YamlConfiguration c=new YamlConfiguration();
        c.set("chunks.world-limits.lobby",2500);
        assertEquals(2500,Options.read(c).budgets().get("lobby"));
        c.set("network.high-ping-ms",-2);
        assertThrows(IllegalArgumentException.class,()->Options.read(c));
        c.set("network.high-ping-ms",300);
        c.set("network.enabled","no");
        assertThrows(IllegalArgumentException.class,()->Options.read(c));
    }
    @Test void burstNeedsMultipleDistinctSlowTicksAndRecovers() {
        var f=new BurstFuse(125,8,80);
        f.update(8000);
        assertFalse(f.active());
        for(int i=0;i<22;i++)f.update(12);
        for(int i=0;i<7;i++)assertFalse(f.update(130));
        assertTrue(f.update(150));
        for(int i=0;i<90;i++)f.update(15);
        assertTrue(f.active());
        for(int i=0;i<3;i++)f.update(15);
        assertFalse(f.active());assertEquals(1,f.trips());
        var off=new BurstFuse(0,5,10);
        for(int i=0;i<500;i++)off.update(500);
        assertFalse(off.active());
    }
    @Test void equalDurationBenchAndMixedModeCancellation() {
        var t=new Trial();
        assertTrue(t.start(true,120,"OBSERVE").contains("先"));
        t.start(false,10,"OBSERVE");
        for(int i=0;i<200;i++)t.tick(i%10==0?120:30,10,"OBSERVE");
        assertFalse(t.recording());
        t.start(true,120,"ADAPTIVE");
        for(int i=0;i<200;i++)t.tick(21,12,"ADAPTIVE");
        String lines=String.join(" ",t.lines());
        assertTrue(lines.contains("-18.00 ms"),lines);
        assertTrue(lines.contains("差异"));
        t.start(true,120,"ADAPTIVE");t.tick(400,2,"OBSERVE");
        assertFalse(t.recording());assertTrue(t.lines().getFirst().contains("模式改变"));
    }
    @Test void traceContainsNoMethodArgumentsAndStops() {
        StackTraceElement[] frames={new StackTraceElement("java.lang.Thread","sleep","Thread.java",10),
                new StackTraceElement("net.minecraft.World","tick","World.java",3),
                new StackTraceElement("example.task.Builder","run","Builder.java",4)};
        assertEquals("example.task.Builder.run  → net.minecraft.World.tick",LagTrace.key(frames));
        var t=new LagTrace(80);
        assertFalse(t.start(9));
        try{assertTrue(t.start(10)); assertFalse(t.start(60)); t.begin();t.end();}
        finally{t.stop();}
        assertFalse(t.running());
    }
    @Test void localReportNeverInjectsWorldNamesOrCode() {
        var row=new Vitals.Point(50,25,45,70,98,3,"BUSY",54,0,5,300,21,4);
        var body=LocalReport.render(Map.of("热点 <X>",List.of("foo & <script>x()</script>")),List.of(row),"test");
        assertTrue(body.contains("foo &amp; &lt;script&gt;"));
        assertFalse(body.contains("<script>"));
        assertTrue(body.contains("<polyline"));
        assertTrue(body.contains("45.00"));
        assertTrue(body.contains("default-src 'none'"));
    }
    @Test void checkpointResumesOnlyAfterApprovalAndRetriesPending() {
        var area=new Pregenerator.Area(UUID.randomUUID(),"test",-25,100,4);
        var queue=new Pregenerator.Queue();
        assertThrows(IllegalStateException.class,queue::snapshot);
        queue.start(area);
        assertEquals(area.at(0),queue.advance(true));
        queue.submitted(java.util.concurrent.CompletableFuture.completedFuture("chunk"));
        for(int i=0;i<4;i++)queue.advance(true);
        queue.submitted(new java.util.concurrent.CompletableFuture<>());
        var snapshot=Pregenerator.Snapshot.parse(queue.snapshot().encode());
        assertEquals(1,snapshot.completed());
        var recovered=new Pregenerator.Queue();
        assertTrue(recovered.from(snapshot,"test"));
        assertNull(recovered.advance(true));
        recovered.pause(false);
        assertEquals(area.at(1),recovered.advance(true));
        assertThrows(IllegalArgumentException.class,()->Pregenerator.Snapshot.parse("PG2 "+area.id()+" 0 0 2 500"));
    }
}
