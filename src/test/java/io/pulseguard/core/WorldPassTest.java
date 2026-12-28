package io.pulseguard.core;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.ClassNode;
import static org.objectweb.asm.Opcodes.*;
import static io.pulseguard.core.WorldKernel.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class WorldPassTest {
    static Packed packed(int bits,int size,Random r){
        var out=new Packed();out.width=bits;out.size=size;
        int n=64/bits;
        out.raw=r.longs((size+n-1)/n).toArray();
        return out;
    }

    @Test void sharedCornerPrefixesEqualIndependentSampling(){
        Random rand=new Random(8165);
        for(int trial=0;trial<5000;trial++){
            long seed=rand.nextLong();
            int x=rand.nextInt(),y=rand.nextInt(),z=rand.nextInt();
            double fx=rand.nextInt(4)*.25,fy=rand.nextInt(4)*.25,fz=rand.nextInt(4)*.25;
            int expected=-1;
            double best=Double.POSITIVE_INFINITY;
            for(int i=0;i<8;i++){
                int u=i>>2,v=(i>>1)&1,w=i&1;
                long s=seed;
                for(int j=0;j<2;j++)s=Step.next(Step.next(Step.next(s,x+u),y+v),z+w);
                double dx=fx-u+Zoom.getFiddle(s);
                double dy=fy-v+Zoom.getFiddle(s=Step.next(s,seed));
                double dz=fz-w+Zoom.getFiddle(Step.next(s,seed));
                double score=dz*dz+dy*dy+dx*dx;
                if(score<best){expected=i;best=score;}
            }
            assertEquals(expected,nearest(seed,x,y,z,fx,fy,fz));
        }
    }

    @Test void climatePreservesOverflowAndAxisOrder(){
        var order=new ArrayList<Long>();
        Axis fn=new Axis(){long distance(long n){order.add(n);return n-10;}};
        Axis[] axes=new Axis[7];Arrays.fill(axes,fn);
        var values=new long[]{Long.MAX_VALUE,0,1,2,Long.MIN_VALUE,-42,25};
        long expected=0;for(long n:values)expected+=(n-10)*(n-10);
        assertEquals(expected,axes(axes,values));
        assertEquals(Arrays.stream(values).boxed().toList(),order);
    }

    @Test void bulkLightingRetainsEveryUnusedBitAndMaxima(){
        var random=new Random(891);
        for(int bits=1;bits<=31;bits++)for(int n:new int[]{1,3,17,64,65,255,256,257}){
            Packed p=packed(bits,n,random);
            var sky=new Sky();sky.minY=-65;sky.heightmap=p;
            int before=Integer.MIN_VALUE;
            for(int i=0;i<n;i++)before=Math.max(before,p.get(i));
            assertEquals(sky.extendSourcesBelowWorld(before+sky.minY),maxSky(sky));
            long mask=(1L<<bits)-1;
            int value=(int)(random.nextLong() & mask);
            long[] expected=p.raw.clone();
            int lanes=64/bits;
            for(int i=0;i<n;i++){
                int shift=(i%lanes)*bits,w=i/lanes;
                expected[w]=(expected[w]&~(mask<<shift))|((long)value<<shift);
            }
            fillSky(sky,value+sky.minY);
            assertArrayEquals(expected,p.raw);
            assertEquals(sky.extendSourcesBelowWorld(value+sky.minY),maxSky(sky));
            fillSky(sky,sky.minY);
            assertEquals(Integer.MIN_VALUE,maxSky(sky));
        }
    }

    @Test void customLightStorageKeepsAllAccesses(){
        int[] writes={0},reads={0};
        var custom=new Packed(){
            public int get(int i){reads[0]++;return i;}
            public void set(int i,int v){writes[0]++;assertEquals(9,v);}
        };
        custom.size=256;var sky=new Sky();sky.minY=1;sky.heightmap=custom;
        fillSky(sky,10);assertEquals(256,maxSky(sky));
        assertEquals(256,writes[0]);assertEquals(256,reads[0]);
    }

    static final class Tally extends Counter {
        Map<Integer,Integer> map=new LinkedHashMap<>();
        int calls;
        int addTo(int id,int value){calls++;return map.merge(id,value,Integer::sum)-value;}
    }

    @Test void histogramRetainsFirstEncounterOrderAndTalliesEachIdOnlyOnce(){
        Random r=new Random(9273);
        for(int width=1;width<=12;width++){
            var input=packed(width,4096,r);
            var expected=new Tally();var result=new Tally();
            input.getAll(v->expected.addTo(v,1));
            histogram(input,v->result.addTo(v,1),result);
            assertEquals(expected.map,result.map);
            assertEquals(new ArrayList<>(expected.map.keySet()),new ArrayList<>(result.map.keySet()));
            assertEquals(width<=8?expected.map.size():4096,result.calls);
        }
        var alternating=packed(4,4096,r);
        Arrays.fill(alternating.raw,0x1010101010101010L);
        var result=new Tally();histogram(alternating,v->fail(),result);
        assertEquals(2,result.calls);assertEquals(Map.of(0,2048,1,2048),result.map);
    }

    static class Spot extends Position {int x,z;}
    @Test void spreadEncodesBothTruthValuesAndLeavesLongRangeKeysToTheHost(){
        int[] calls={0,0};
        Spread context=new Spread(){
            short getCacheKey(Position p){Spot s=(Spot)p;return (short)(((s.x+128)<<8)|((s.z+128)&255));}
            boolean lambda$isHole$0(Position p,short key){calls[0]++;return (key&1)==0;}
            boolean pulseguard$farHole(Position p,short key){calls[1]++;return (key&1)==0;}
        };
        var pos=new Spot();
        for(int pass=0;pass<3;pass++)for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            pos.x=x;pos.z=z;
            assertEquals((z&1)==0,hole(context,pos));
        }
        assertArrayEquals(new int[]{25,(81-25)*3},calls);
    }

    @Test void successorChecksIndexAndWrapsWithFallbackForUnrelatedProperties(){
        IntProp direct=new IntProp(){int getInternalIndex(Comparable<?> current){return (Integer)current-3;}};
        IntProp invalid=new IntProp(){int getInternalIndex(Comparable<?> current){return 0;}};
        Property other=new Property(){int getInternalIndex(Comparable<?> value){return fail();}};
        var items=List.of(3,4,5,6);
        for(var prop:List.of(direct,invalid,other))for(int i=3;i<=6;i++)
            assertEquals(i==6?3:i+1,advance(items,i,prop));
    }

    @Test void immutablePiecesStopOnFirstHitAndNeverRequireAnIterator(){
        int[] calls={0};
        List<Piece> pieces=new AbstractList<>(){
            public int size(){return 5;}
            public Iterator<Piece> iterator(){throw new AssertionError();}
            public Piece get(int i){
                return new Piece(){
                    Box getBoundingBox(){
                        calls[0]++;
                        return new Box(0,0,0,0,0,0){boolean isInside(Grid pos){return i==1;}};
                    }
                };
            }
        };
        assertTrue(inside(pieces,new Position()));
        assertEquals(2,calls[0]);
    }

    @Test void heightMaskCompletesEachColumnInPredicateOrder(){
        Kind first=new Kind(),second=new Kind(),third=new Kind();
        Set<Kind> types=new LinkedHashSet<>(List.of(first,second,third));
        int[] registered={0},reads={0},written={0};
        State state=new State(){boolean is(Block b){return false;}};
        Chunk chunk=new Chunk(){
            int getHighestSectionPosition(){return 0;}
            int getMinY(){return 0;}
            State getBlockState(Position p){reads[0]++;return state;}
            Column getOrCreateHeightmapUnprimed(Kind t){
                registered[0]++;
                int start=t==first?0:t==second?2:4;
                var entry=new Column(){
                    void setHeight(int x,int z,int y){
                        assertEquals(16-start,y);
                        assertEquals(start/2,written[0]++%3);
                    }
                };
                entry.isOpaque=v->(reads[0]-1)%5==start;
                return entry;
            }
        };
        prime(chunk,types);
        assertEquals(3,registered[0]);assertEquals(256*5,reads[0]);assertEquals(256*3,written[0]);
    }

    @Test void unexpectedHostOrIncompleteShapeIsLeftAlone()throws Exception{
        ClassNode n=new ClassNode();
        n.visit(V21,ACC_PUBLIC,"net/minecraft/world/level/lighting/ChunkSkyLightSources",null,"java/lang/Object",null);
        var m=n.visitMethod(ACC_PUBLIC,"fill","(I)V",null,null);
        m.visitInsn(RETURN);m.visitMaxs(0,2);m.visitEnd();
        List<String> sites=new ArrayList<>();WorldPass.rewrite(n,sites);
        assertTrue(sites.isEmpty());assertEquals(1,n.methods.size());
        assertFalse(WorldPass.scope("other/ChunkSkyLightSources"));
    }
}
