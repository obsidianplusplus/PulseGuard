package io.pulseguard;

import io.pulseguard.Pregenerator.Area;
import io.pulseguard.Pregenerator.Point;
import io.pulseguard.Pregenerator.Queue;
import io.pulseguard.Pregenerator.Snapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShapeWalkTest {
    private static final UUID WORLD=new UUID(31,32);
    private static Area shape(int outer,int inner) {
        return new Area(WORLD,"test",-33,31,outer,inner);
    }

    @Test void exactDiskAndAnnulusCountsForEveryLegalRadius() {
        // Independent count by visiting individual chunk centers.
        int[] disks=new int[129];
        for(int r=0;r<=128;r++) {
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
                if(x*x+z*z<=r*r)disks[r]++;
            if(r==0)continue;
            assertEquals(disks[r],shape(r,-1).total());
            for(int inner=0;inner<r;inner++)
                assertEquals(disks[r]-disks[inner],shape(r,inner).total());
        }
        assertEquals(5,shape(1,-1).total());
        assertEquals(4,shape(1,0).total());
        assertEquals(197,shape(8,-1).total());
        assertEquals(148,shape(8,4).total());
        assertEquals(51_433,shape(128,-1).total());
        assertEquals(816,shape(128,127).total());
    }

    @Test void clippedWalkPreservesRegionOrderAcrossSignedCoordinates() {
        for(int r:new int[]{1,5,31,32,33,128}) {
            var square=new Area(WORLD,"test",-33,31,r);
            var full=new RegionWalk(square);
            for(int inner:new int[]{-1,0,r/2,r-1}) {
                var a=shape(r,inner);
                var walk=new RegionWalk(a);
                int kept=0;
                for(int i=0;i<square.total();i++) {
                    Point p=full.at(i);
                    double d=Math.hypot(p.x()-a.x(),p.z()-a.z());
                    if(d<=r&&d>inner)assertEquals(p,walk.at(kept++));
                }
                assertEquals(a.total(),kept);
                assertThrows(IndexOutOfBoundsException.class,()->walk.at(a.total()));
            }
        }
    }

    @Test void excludesInnerBoundaryAndKeepsOuterBoundary() {
        var a=shape(10,5);
        assertFalse(a.includes(a.x(),a.z()));
        assertFalse(a.includes(a.x()-3,a.z()+4));
        assertTrue(a.includes(a.x()+4,a.z()-4));
        assertTrue(a.includes(a.x()+6,a.z()-8));
        assertFalse(a.includes(a.x()+6,a.z()-9));
        assertTrue(shape(10,-1).includes(a.x(),a.z()));
        assertFalse(shape(10,0).includes(a.x(),a.z()));
    }

    @Test void validatesWholeChunkFootprintAndCoordinateLimits() {
        for(int hole:new int[]{-1,4}) {
            Area a=shape(5,hole);
            double cx=a.x()*16+8,cz=a.z()*16+8;
            assertTrue(a.inside(cx,cz,176));
            assertFalse(a.inside(cx,cz,175.99));
            assertFalse(a.inside(cx+1,cz,176));
            assertFalse(a.inside(cx,cz-1,176));
            int edge=29_999_984/16;
            assertDoesNotThrow(()->new Area(WORLD,"edge",edge-6,-edge+5,5,hole));
            assertThrows(IllegalArgumentException.class,()->new Area(WORLD,"edge",edge-5,0,5,hole));
            assertThrows(IllegalArgumentException.class,()->new Area(WORLD,"edge",0,-edge+4,5,hole));
        }
    }

    @Test void rejectsImpossibleShapesModesAndCheckpointOffsets() {
        assertThrows(IllegalArgumentException.class,()->shape(0,-1));
        assertThrows(IllegalArgumentException.class,()->shape(129,-1));
        assertThrows(IllegalArgumentException.class,()->shape(8,-3));
        assertThrows(IllegalArgumentException.class,()->shape(8,8));
        assertThrows(IllegalArgumentException.class,()->new Queue().start(shape(8,-1),false));
        assertThrows(IllegalArgumentException.class,()->new Queue().start(shape(8,1),true,true));
        assertThrows(IllegalArgumentException.class,()->new Snapshot(WORLD,0,0,8,0,false,false,4));
        assertThrows(IllegalArgumentException.class,()->new Snapshot(WORLD,0,0,8,0,true,true,-1));
        for(String tail:List.of("0","0 -2","0 8","0 9","-1 -1","197 -1","148 4","0 4 5"))
            assertThrows(IllegalArgumentException.class,()->Snapshot.parse("PG6D "+WORLD+" -33 31 8 "+tail));
    }

    @Test void restoresSameNextChunkAndAllRemainingWorkWhileDroppingUnconfirmedProbes() {
        for(int hole:new int[]{-1,0,4,7}) {
            Area a=shape(8,hole);
            var walk=new RegionWalk(a);
            var q=new Queue(()->0L);
            assertTrue(q.start(a,true));
            for(int i=0;i<11;i++){
                assertEquals(walk.at(i),q.advance(true));
                q.skipLoaded();
            }
            var queried=new ArrayList<Point>();
            var head=new CompletableFuture<Object>();
            q.dispatch(q.advance(true),new GenerationProbe.Access(){
                public boolean supportsState(){return true;}
                public boolean loaded(Point p){return false;}
                public CompletableFuture<?> state(Point p){
                    queried.add(p);
                    return queried.size()==1?head:CompletableFuture.completedFuture(State.GENERATED);
                }
                public CompletableFuture<?> load(Point p){throw new AssertionError("unexpected chunk load");}
            });
            assertEquals(List.of(walk.at(11),walk.at(12)),queried);
            assertNull(q.advance(true));
            String saved=q.snapshot().encode();
            assertEquals("PG6D "+WORLD+" -33 31 8 11 "+hole,saved);
            var restored=new Queue(()->0L);
            assertTrue(restored.from(Snapshot.parse(saved),"renamed"));
            assertNull(restored.advance(true));
            restored.pause(false);
            assertNull(restored.advance(false));
            assertEquals(saved,restored.snapshot().encode());
            for(int i=11;i<a.total();i++){
                assertEquals(walk.at(i),restored.advance(true));
                restored.skipLoaded();
            }
            assertNull(restored.advance(true));
            assertTrue(restored.status().contains(a.total()+"/"+a.total()));
            assertThrows(IllegalStateException.class,restored::snapshot);
        }
    }

    private enum State { GENERATED }

    @Test void legacySquareCheckpointsKeepExactEncodingAndOrder() {
        Area a=new Area(WORLD,"test",-33,31,8);
        for(String format:List.of("PG2","PG3R","PG3F")) {
            String saved=format+" "+WORLD+" -33 31 8 210";
            var snap=Snapshot.parse(saved);
            assertEquals(saved,snap.encode());
            assertEquals(Area.SQUARE,snap.inner());
            Queue q=new Queue();
            assertTrue(q.from(snap,"renamed"));
            q.pause(false);
            assertEquals(format.equals("PG2")?a.at(210):new RegionWalk(a).at(210),q.advance(true));
        }
    }
}
