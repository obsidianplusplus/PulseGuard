package io.pulseguard.core;

import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.core.FoundationModels.*;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

final class FoundationTest {
    @Test void cursorCarriesAndStopsAtTheLastCoordinate(){
        for(int w=1;w<=9;w++)for(int h=1;h<=6;h++){
            Cursor c=new Cursor();c.width=w;c.height=h;c.end=w*h*4;
            for(int i=0;i<c.end;i++){
                assertTrue(c.advance());
                assertEquals(i%w,c.x);assertEquals(i/w%h,c.y);assertEquals(i/w/h,c.z);
            }
            assertFalse(c.advance());assertFalse(c.advance());
        }
    }
    @Test void sectionCoordinatesIncludeNegativeHeights(){
        Random random=new Random(787);
        for(int y=-2048;y<2048;y++){
            int x=random.nextInt(),z=random.nextInt();
            long packed=((long)x&67108863L)<<38|((long)z&67108863L)<<12|(y&4095L);
            long expected=((x>>4)&4194303L)<<42|((z>>4)&4194303L)<<20|((y>>4)&1048575L);
            assertEquals(expected,Section.blockToSection(packed));
        }
    }
    @Test void degreeBoundsSignedZeroAndSpecialInputs(){
        for(double v:new double[]{-720,-360,-180,Math.nextUp(-180D),-0D,0D,179.9,180,360,
                Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NaN,Double.MAX_VALUE}){
            double y=v%360;if(y>=180)y-=360;if(y< -180)y+=360;
            assertEquals(y,MathOps.wrapDegrees(v));
        }
    }
    @Test void leadingBitsAtPowerBoundaries(){
        for(int i=0;i<31;i++)for(int d=-1;d<=1;d++){
            int n=(1<<i)+d,v=n-1;
            for(int j=1;j<=16;j*=2)v|=v>>j;
            assertEquals(v+1,MathOps.smallestEncompassingPowerOfTwo(n));
            if(n>0){
                int floor=0;for(int k=n;k>1;k>>>=1)floor++;
                assertEquals(floor,MathOps.log2(n));
                assertEquals(floor+((n&(n-1))==0?0:1),MathOps.ceillog2(n));
            }
        }
    }
    @Test void packedAverageNeverCarriesBetweenChannels(){
        Random random=new Random(47);
        for(int i=0;i<65536;i++){
            int a=random.nextInt(),b=random.nextInt(),avg=0;
            for(int shift=0;shift<32;shift+=8)
                avg|=(((a>>>shift&255)+(b>>>shift&255))/2)<<shift;
            assertEquals(avg,Colors.average(a,b));
        }
    }
    @Test void exactLineGrammarAndTextRuns(){
        Pattern line=Pattern.compile("\\r\\n|\\v"),end=Pattern.compile("(?:\\r\\n|\\v)$");
        String pool="\r\n\u000b\f\u0085\u2028\u2029\u0000§A\ud800\udfff";
        String plain="no color codes";assertSame(plain,Text.stripColor(plain));
        for(int i=0;i<pool.length();i++)for(int j=0;j<pool.length();j++){
            String s="abc"+pool.charAt(i)+pool.charAt(j);
            assertEquals(1+line.matcher(s).results().count(),Text.lineCount(s));
            assertEquals(end.matcher(s).find(),Text.endsWithNewLine(s));
            for(boolean allow:new boolean[]{true,false}){
                StringBuilder b=new StringBuilder();
                for(char c:s.toCharArray())if(Text.isAllowedChatCharacter(c)||allow&&c=='\n')b.append(c);
                assertEquals(b.toString(),Text.filterText(s,allow));
            }
        }
        assertEquals(0,Text.lineCount(""));assertFalse(Text.endsWithNewLine(""));
    }
    @Test void inventoryOnlyClearsExactDynamicLists(){
        Inventory inv=new Inventory();inv.list=new ArrayList<>(List.of(1,2,3));
        inv.clear();assertTrue(inv.list.isEmpty());
        inv.defaultValue=1;assertThrows(AssertionError.class,inv::clear);
        inv.defaultValue=null;inv.list=new LinkedList<>();
        assertThrows(AssertionError.class,inv::clear);
    }
    @Test void ringGrowthCopiesWrappedAndUnwrappedSegments(){
        Ring ring=new Ring();ring.contents=new Object[]{1,2,3,4,5};ring.size=5;
        for(int i=0;i<30;i++){
            ring.head=i;
            Object[] out=new Object[7];ring.copyCount(out,5);
            for(int k=0;k<5;k++){
                assertEquals((k+i)%5,ring.getIndex(k));assertEquals(1+(k+i)%5,out[k]);
            }
            assertNull(out[5]);
        }
    }
    @Test void tickSnapshotPreservesPendingBeforeQueueAndNeverDrainsIt(){
        ChunkTicks t=new ChunkTicks();t.tickQueue=new ArrayDeque<>();t.ticksPerPosition=Set.of();
        assertFalse(t.hasScheduledTick(new Block(),"x"));
        assertThrows(AssertionError.class,()->t.hasScheduledTick(new Block(){},"x"));
        Saved a=new Saved(),b=new Saved();t.pendingTicks=List.of(a);
        assertEquals(List.of(a),t.pack(5L));assertEquals(5L,t.lastSaved);
        t.tickQueue.add(new Scheduled(){@Override Saved toSavedTick(long now){assertEquals(6,now);return b;}});
        assertEquals(List.of(a,b),t.pack(6L));assertEquals(1,t.tickQueue.size());
        t.tickQueue.add(new Scheduled());assertThrows(AssertionError.class,()->t.pack(7L));
    }
    @Test void dirtyMapRectanglesUseOriginalOrderAndIsolateTheBuffer(){
        MapView map=new MapView();byte[] pixels=new byte[16384];
        Random r=new Random(918723);r.nextBytes(pixels);
        for(int i=0;i<3000;i++){
            int x=i==0?0:r.nextInt(128),y=i==0?0:r.nextInt(128);
            map.minDirtyX=x;map.minDirtyY=y;
            map.maxDirtyX=i==0?127:x+r.nextInt(128-x);
            map.maxDirtyY=i==0?127:y+r.nextInt(128-y);
            var p=map.createPatch(pixels);
            assertNotSame(pixels,p.pixels);
            assertEquals(x,p.x);assertEquals(y,p.y);
            for(int dy=0;dy<p.height;dy++)for(int dx=0;dx<p.width;dx++)
                assertEquals(pixels[x+dx+(y+dy)*128],p.pixels[dx+dy*p.width]);
        }
    }
    @Test void weightedBucketsPreserveZeroWeightsAndTicketBoundaries(){
        Selector s=new Selector();s.entries=new Weighted[257];
        Arrays.setAll(s.entries,i->new Weighted(i,i%11));
        s.pulseguard$ends=s.pulseguard$prefix();
        int ticket=0;
        for(var entry:s.entries)for(int k=0;k<entry.weight();k++)assertEquals(entry.value(),s.get(ticket++));
        assertThrows(AssertionError.class,()->s.get(-1));
        s.entries[5]=new Weighted(5,Integer.MAX_VALUE);
        assertNull(s.pulseguard$prefix());
        s.entries=new Weighted[127];assertNull(s.pulseguard$prefix());
    }
    @Test void secondaryEntityIndexesAlwaysUseOriginalMutation(){
        Types t=new Types();t.byClass=new HashMap<>();t.baseClass=Number.class;
        t.allInstances=new ArrayList<>();t.byClass.put(Number.class,t.allInstances);
        assertTrue(t.add(1));assertFalse(t.add("no"));assertTrue(t.remove(1));
        t.byClass.put(Integer.class,new ArrayList<>());
        assertThrows(AssertionError.class,()->t.add(1));
        assertThrows(AssertionError.class,()->t.remove(1));
    }
}
