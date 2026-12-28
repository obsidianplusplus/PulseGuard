package io.pulseguard;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;

class RegionWalkTest {
    static final UUID ID=new UUID(0,31);
    static final Pregenerator.Area area=new Pregenerator.Area(ID,"test",-32,31,3);
    enum Status { GENERATED, PARTIAL, NOT_GENERATED, OUTDATED }
    @Test void coversNegativeAndPositiveEdgesAndEveryChunkExactlyOnce(){
        for(int radius:new int[]{1,16,31,32,33,65,128}){
            var a=new Pregenerator.Area(ID,"test",-17,30,radius);
            var walk=new RegionWalk(a);
            var points=new HashSet<Pregenerator.Point>();
            Set<Long> regions=new HashSet<>();
            long prev=Long.MAX_VALUE;
            for(int i=0;i<a.total();i++){
                var p=walk.at(i);
                assertTrue(points.add(p));
                assertTrue(Math.abs(p.x()-a.x())<=radius&&Math.abs(p.z()-a.z())<=radius);
                long key=((long)(p.x()>>5)<<32)|((p.z()>>5)&0xffffffffL);
                if(key!=prev)assertTrue(regions.add(key));
                prev=key;
            }
            assertEquals(a.total(),points.size());
        }
    }
    @Test void restoreRegionOrderEvenAfterSeveralSkips(){
        var q=new Pregenerator.Queue();
        assertTrue(q.start(area,true));
        for(int i=0;i<17;i++){assertNotNull(q.advance(true));q.skipLoaded();}
        var copy=Pregenerator.Snapshot.parse(q.snapshot().encode());
        var r=new Pregenerator.Queue();
        assertTrue(r.from(copy,"another name"));
        assertNull(r.advance(true));r.pause(false);
        assertEquals(new RegionWalk(area).at(17),r.advance(true));
        assertTrue(q.status().contains("已载入 17"));
    }
    @Test void freshWorldChoiceSurvivesRestart(){
        var q=new Pregenerator.Queue();q.start(area,true,true);q.advance(true);q.skipLoaded();
        var snap=Pregenerator.Snapshot.parse(q.snapshot().encode());
        assertTrue(snap.fresh());assertTrue(snap.region());
        var r=new Pregenerator.Queue();r.from(snap,"test");r.pause(false);
        assertEquals(new RegionWalk(area).at(1),r.advance(true));
        assertTrue(r.status().contains("新图"));
    }
    @Test void existingPg2KeepsItsOriginalRing(){
        var r=new Pregenerator.Queue();
        assertTrue(r.from(Pregenerator.Snapshot.parse("PG2 "+ID+" -32 31 3 2"),"test"));
        r.pause(false);assertEquals(area.at(2),r.advance(true));
    }
    @Test void skipOnlyAnExactGeneratedResult(){
        for(Object state:new Object[]{Status.GENERATED,Status.PARTIAL,Status.NOT_GENERATED,Status.OUTDATED,"GENERATED",null}){
            var q=new Pregenerator.Queue();q.start(area);q.advance(true);
            q.checking(CompletableFuture.completedFuture(state));
            assertEquals(area.at(state==Status.GENERATED?1:0),q.advance(true));
            assertEquals(state==Status.GENERATED?1:0,q.snapshot().completed());
        }
    }
    @Test void failedProbeNeverAdvancesAndDoesNotCircumventAPause(){
        var q=new Pregenerator.Queue();q.start(area);q.advance(true);
        q.checking(CompletableFuture.failedFuture(new IllegalStateException()));
        q.pause(true);assertNull(q.advance(true));q.pause(false);assertNull(q.advance(false));
        assertEquals(area.at(0),q.advance(true));
        assertTrue(q.status().contains("回退"));
        q.submitted(CompletableFuture.completedFuture("generated"));
        assertNull(q.advance(true));assertEquals(1,q.snapshot().completed());
    }
    @Test void aStoppedTaskDrainsButDoesNotSkipForTheNextTask(){
        var q=new Pregenerator.Queue();q.start(area);q.advance(true);
        var f=new CompletableFuture<Status>();
        q.checking(f);q.stop("stop");assertFalse(q.start(area));f.complete(Status.GENERATED);
        assertNull(q.advance(true));assertTrue(q.start(area));assertEquals(area.at(0),q.advance(true));
    }
    @Test void noOrdinaryChunkRequestsForExistingTerrain(){
        var q=new Pregenerator.Queue();q.start(area,true);
        int count=0;
        while(q.advance(true)!=null){
            if(++count%2==0)q.skipLoaded();else q.checking(CompletableFuture.completedFuture(Status.GENERATED));
        }
        assertEquals(area.total(),count);
        assertTrue(q.status().contains("异步加载请求 0"));
        assertTrue(q.status().contains("已完成"));
    }
    @Test void hotspotCountsDoNotCrossWorldOrEpoch(){
        var table=new Hotspots(2);var b=new UUID(0,32);
        assertEquals(1,table.hit(ID,0,-1,Hotspots.Kind.REDSTONE));
        assertEquals(2,table.hit(ID,0,-1,Hotspots.Kind.REDSTONE));
        assertEquals(1,table.hit(b,0,-1,Hotspots.Kind.REDSTONE));
        assertEquals(0,table.hit(b,0,0,Hotspots.Kind.REDSTONE));
        table.rotate();assertEquals(1,table.hit(b,0,-1,Hotspots.Kind.REDSTONE));
        table.clear();assertEquals(1,table.hit(b,0,-1,Hotspots.Kind.REDSTONE));
    }

    @Test void compressedWalkMatchesOriginalTileOrderAtEveryPositionAndOnSeeks() throws Exception {
        var order=RegionWalk.class.getDeclaredField("ORDER");
        order.setAccessible(true);
        int[] curve=(int[])order.get(null);
        for(int radius:new int[]{1,5,32,45,128})for(int inner:new int[]{-2,-1,0,radius-1}){
            var a=new Pregenerator.Area(java.util.UUID.randomUUID(),"w",-73,139,radius,inner);
            var walk=new RegionWalk(a);
            int n=0;
            for(int z=(a.z()-radius)>>5;z<=(a.z()+radius)>>5;z++)
                for(int x=(a.x()-radius)>>5;x<=(a.x()+radius)>>5;x++)for(int code:curve){
                    int cx=x*32+(code&31),cz=z*32+(code>>5);
                    if(Math.abs(cx-a.x())>radius||Math.abs(cz-a.z())>radius||!a.includes(cx,cz))continue;
                    if((n&127)==0)walk.at(a.total()-1);
                    assertEquals(new Pregenerator.Point(cx,cz),walk.at(n++));
                }
            assertEquals(a.total(),n);
        }
    }
    @Test void fullTilesNeedNoPerPositionArray(){
        var a=new Pregenerator.Area(java.util.UUID.randomUUID(),"w",0,0,128);
        var walk=new RegionWalk(a);
        assertEquals(513,walk.storedPositions());
        assertEquals(66049,a.total());
    }
}
