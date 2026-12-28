package io.pulseguard.core;

import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.core.NetworkTemplates.*;
import org.junit.jupiter.api.Test;

class NetworkPassTest {
    static final class Tile extends Positioned {
        final int x,z,d;
        int calls;
        Tile(int x,int z,int d){this.x=x;this.z=z;this.d=d;}
        int minX(){return x-d-1;}
        int minZ(){return z-d-1;}
        int viewDistance(){return d;}
        boolean squareIntersects(Positioned p){
            Tile t=(Tile)p;
            return Math.abs(t.x-x)<=d+t.d+2&&Math.abs(t.z-z)<=d+t.d+2;
        }
        boolean contains(int x,int z){
            calls++;
            int dx=Math.max(Math.abs(x-this.x)-2,0),dz=Math.max(Math.abs(z-this.z)-2,0);
            return dx*dx+dz*dz<d*d;
        }
    }
    record Change(boolean add,Pos position){}
    @Test void orderedViewDeltaIncludesEdgesAndRadiusChanges(){
        Random random=new Random(1881);
        for(int i=0;i<1400;i++){
            Tile before=new Tile(-33,32,1+random.nextInt(32));
            Tile after=new Tile(random.nextInt(42)-54,random.nextInt(42)+11,1+random.nextInt(32));
            var expected=new ArrayList<Change>();var actual=new ArrayList<Change>();
            if(before.squareIntersects(after)){
                for(int x=Math.min(before.minX(),after.minX());x<=Math.max(before.x+before.d,after.x+after.d)+1;x++){
                    for(int z=Math.min(before.minZ(),after.minZ());z<=Math.max(before.z+before.d,after.z+after.d)+1;z++){
                        boolean was=before.contains(x,z),now=after.contains(x,z);
                        if(was!=now)expected.add(new Change(now,new Pos(x,z)));
                    }
                }
            }
            before.calls=after.calls=0;
            assertEquals(before.squareIntersects(after),difference(before,after,
                p->actual.add(new Change(true,p)),p->actual.add(new Change(false,p))));
            assertEquals(expected,actual);
            assertEquals(0,before.calls+after.calls);
        }
    }
    @Test void viewFallbacksKeepOriginalWorkForUnusualShapesAndCoordinates(){
        Tile before=new Tile(0,0,4);
        for(View after:List.of(new View(){},new Tile(0,0,0),new Tile(0,0,129),new Tile(4000000,0,1))){
            assertFalse(difference(before,after,p->fail(),p->fail()));
        }
        assertTrue(difference(before,before,p->fail(),p->fail()));
        assertEquals(-1,around(before,0,0,0,0,-1,0));
        assertEquals(-1,around(before,Integer.MIN_VALUE,0,0,0,0,0));
        assertEquals(-1,around(new View(){},0,0,0,0,0,0));
    }
    @Test void rectangleNearestPointMatchesScanWithExactlyOneProbe(){
        Random r=new Random(9981);
        for(int i=0;i<3500;i++){
            Tile a=new Tile(-3,4,1+r.nextInt(25));
            int x=r.nextInt(80)-40,z=r.nextInt(80)-40;
            int west=r.nextInt(12),east=r.nextInt(12),north=r.nextInt(12),south=r.nextInt(12);
            boolean expected=false;
            for(int dx=-west;dx<=east;dx++)for(int dz=-north;dz<=south;dz++)expected|=a.contains(x+dx,z+dz);
            a.calls=0;
            assertEquals(expected?1:0,around(a,x,z,west,east,north,south));
            assertEquals(1,a.calls);
        }
    }
    @Test void preserveOriginalEncoderForLimitsNonAsciiAndTightBuffers(){
        Buf b=new Buf(){
            int writableBytes(){return 30;}
            boolean isReadOnly(){return false;}
            Buf writeBytes(byte[] value){throw new AssertionError();}
        };
        assertFalse(ascii(b,"abc",2));
        assertFalse(ascii(b,"abc",-1));
        assertFalse(ascii(b,"x".repeat(26),26));
        assertFalse(ascii(b,"你好",2));
        assertFalse(ascii(b,"\udfff",1));
        assertFalse(ascii(b,new StringBuilder("abc"),10));
    }
    @Test void mapFallbackPreservesSideEffectsOrderAndFreshMissingValues(){
        Map<String,Tag> data=new LinkedHashMap<>();
        var first=new Tags();var second=new Compound();
        data.put("z",first);data.put("a",second);
        var it=entries(data);
        assertEquals("z",it.next().getKey());assertEquals("a",it.next().getKey());assertFalse(it.hasNext());
        assertSame(first,list(data,"z"));assertSame(second,compound(data,"a"));
        assertNotSame(list(data,"a"),list(data,"a"));assertNotSame(compound(data,"z"),compound(data,"z"));
        assertNotSame(compound(data,"none"),compound(data,"none"));
        assertEquals(2,data.size());
        assertNull(numericCopy(new ArrayList<>(Collections.nCopies(12,first))));
        assertNull(numericCopy(List.of(second)));
    }
    @Test void exactKeyGrammarAndPlainEscaping(){
        var expected=Pattern.compile("[A-Za-z._]+[A-Za-z0-9._+-]*");
        for(int i=0;i<=Character.MAX_VALUE;i++){
            for(String key:new String[]{Character.toString((char)i),"_"+(char)i}){
                assertEquals(expected.matcher(key).matches(),identifierKey(key));
            }
        }
        assertFalse(identifierKey(""));
        for(String s:List.of("","abc","é", "我的世界", "🎮", " [x] ", "a".repeat(4096))){
            var out=new StringBuilder("prefix=");
            assertTrue(quote(s,out));assertEquals("prefix=\""+s+"\"",out.toString());
        }
        for(String s:List.of("x\n","'","\"","\\","\0","\u001f")){
            var out=new StringBuilder("prefix=");
            assertFalse(quote(s,out));assertEquals("prefix=",out.toString());
        }
    }
    @Test void fullCapacityReadPreservesLimitsPositionAndMark(){
        for(var data:List.of(ByteBuffer.allocate(48),ByteBuffer.allocateDirect(48),ByteBuffer.allocate(48).asReadOnlyBuffer())){
            data.position(3).mark().position(7);
            assertSame(data,source(data));
            data.limit(18);
            var expanded=source(data);
            assertNotSame(data,expanded);
            assertEquals(48,expanded.limit());assertEquals(0,expanded.position());
            expanded.get(0,new byte[48],0,48);
            assertEquals(7,data.position());assertEquals(18,data.limit());assertEquals(3,data.reset().position());
        }
    }
    @Test void anonymousCompoundWritesOriginalTagAndEndMarker()throws IOException{
        Tag value=new Tag(){
            public byte getId(){return 3;}
            public void write(DataOutput out)throws IOException{out.writeInt(45);}
        };
        var bytes=new ByteArrayOutputStream();
        var out=new DataOutputStream(bytes);
        writeElement((byte)10,value,out);
        assertArrayEquals(new byte[]{3,0,0,0,0,0,45,0},bytes.toByteArray());
        bytes.reset();writeElement((byte)3,value,out);
        assertArrayEquals(new byte[]{0,0,0,45},bytes.toByteArray());
    }
    @Test void primitiveSliceOperationsPreserveBackingArrayAndElementOrder(){
        for(int size=1;size<=96;size++){
            byte[] bytes=new byte[size];int[] ints=new int[size];long[] longs=new long[size];
            for(int i=0;i<size;i++){bytes[i]=(byte)i;ints[i]=i;longs[i]=i;}
            for(int cut=0;cut<size;cut++){
                byte[] b=removeBytes(bytes,cut);int[] n=removeInts(ints,cut);long[] l=removeLongs(longs,cut);
                assertEquals(size-1,b.length);assertEquals(size-1,n.length);assertEquals(size-1,l.length);
                for(int i=0;i<size-1;i++){
                    int value=i<cut?i:i+1;
                    assertEquals(value,b[i]);assertEquals(value,n[i]);assertEquals(value,l[i]);
                }
                assertEquals(cut,bytes[cut]);assertEquals(cut,ints[cut]);assertEquals(cut,longs[cut]);
            }
        }
    }
}
