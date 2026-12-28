package io.pulseguard.core;

import java.util.*;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

class MobPassTest {
    record Candidate(int id,double distance){}
    @Test void rankingIsStableAndReadsKeysOnceInDenseGroups(){
        Random r=new Random(577);
        for(int n:new int[]{0,1,2,31,32,33,37,63,64,65,127,237,511,4096,65536}){
            var input=new ArrayList<Candidate>();
            for(int i=0;i<n;i++){
                double key=switch(i%17){
                    case 0->Double.NaN;
                    case 1->-0.0;
                    case 2->+0.0;
                    case 3->Double.POSITIVE_INFINITY;
                    case 4->Double.NEGATIVE_INFINITY;
                    default->r.nextInt(32);
                };
                input.add(new Candidate(i,key));
            }
            var expected=new ArrayList<>(input);
            expected.sort(Comparator.comparingDouble(Candidate::distance));
            int[] reads={0};
            MobCode.rank(input,c->{reads[0]++;return c.distance;});
            if(n>=32)assertEquals(n,reads[0]);
            assertEquals(expected,input);
        }
    }
    @Test void rankingPreservesCustomSortAndAlreadyOrderedGroups(){
        class Special extends ArrayList<Integer>{
            int sorts;
            public void sort(Comparator<? super Integer> c){sorts++;super.sort(c);}
        }
        var list=new Special();
        for(int i=70;i>=0;i--)list.add(i);
        MobCode.rank(list,Integer::doubleValue);
        assertEquals(1,list.sorts);
        var plain=new ArrayList<>(list);
        MobCode.rank(plain,Integer::doubleValue);
        assertEquals(list,plain);
    }
    @Test void retiredNodesAreDetachedOnlyWithinUsedHeap(){
        Object[] heap={new Object(),new Object(),new Object(),new Object()};
        Object[] old=heap.clone();
        MobCode.release(heap,0);MobCode.release(heap,1);
        assertArrayEquals(old,heap);
        MobCode.release(heap,3);
        assertSame(old[0],heap[0]);assertNull(heap[1]);assertNull(heap[2]);assertSame(old[3],heap[3]);
    }
    @Test void fillsWholeShapesSlabsAndPartialRows(){
        Random r=new Random(615);
        for(int i=0;i<1800;i++){
            int sx=1+r.nextInt(11),sy=1+r.nextInt(13),sz=1+r.nextInt(42);
            int a=r.nextInt(sx),b=i%3==0?0:r.nextInt(sy),c=i%2==0?0:r.nextInt(sz);
            int x1=a+r.nextInt(sx-a+1),y1=i%3==0?sy:b+r.nextInt(sy-b+1),z1=i%2==0?sz:c+r.nextInt(sz-c+1);
            var actual=new BitSet();var expected=new BitSet();
            assertTrue(MobCode.fill(actual,sx,sy,sz,a,b,c,x1,y1,z1));
            for(int x=a;x<x1;x++)for(int y=b;y<y1;y++)for(int z=c;z<z1;z++)expected.set((x*sy+y)*sz+z);
            assertEquals(expected,actual);
        }
    }
    @Test void unrepresentableRangesFallBackBeforeWriting(){
        BitSet bits=new BitSet();
        assertFalse(MobCode.fill(bits,8,8,8,0,0,0,8,9,8));
        assertFalse(MobCode.fill(bits,8,8,8,-1,0,0,1,1,1));
        assertFalse(MobCode.fill(bits,Integer.MAX_VALUE,2,2,0,0,0,1,1,1));
        assertTrue(MobCode.fill(bits,1,1,0,0,0,0,1,1,0));
        assertTrue(bits.isEmpty());
    }
    @Test void columnSearchCannotUseBitsBelongingToAnotherRow(){
        var p=new MobCode.Packed();
        p.xSize=2;p.ySize=3;p.zSize=130;p.storage=new BitSet();
        p.storage.set(129);p.storage.set(260);
        assertEquals(130,MobCode.column(p,MobCode.Axis.Z,0,1,false));
        assertEquals(0,MobCode.column(p,MobCode.Axis.Z,0,1,true));
        p.storage.set(130);p.storage.set(259);
        assertEquals(0,MobCode.column(p,MobCode.Axis.Z,0,1,false));
        assertEquals(130,MobCode.column(p,MobCode.Axis.Z,0,1,true));
        assertEquals(130,MobCode.column(p,MobCode.Axis.Z,-1,0,false));
        assertEquals(0,MobCode.column(p,MobCode.Axis.Z,0,3,true));
    }
    @Test void columnFallbackForOtherAxesSparseVolumesAndShortDepth(){
        var p=new MobCode.Packed();p.xSize=16;p.ySize=16;p.zSize=256;p.storage=new BitSet();
        p.storage.set(65535);
        assertEquals(-1,MobCode.column(p,MobCode.Axis.Z,0,0,false));
        assertEquals(-1,MobCode.column(p,MobCode.Axis.Z,15,15,true));
        assertEquals(-1,MobCode.column(p,new MobCode.Axis(),0,0,true));
        assertEquals(-1,MobCode.column(new MobCode.Grid(),MobCode.Axis.Z,0,0,true));
        p.zSize=1;
        assertEquals(-1,MobCode.column(p,MobCode.Axis.Z,0,0,true));
    }
    @Test void projectionKeepsRoundingAndZeroAxisIdentity(){
        var v=new MobCode.Vector(0.25,-2,3);
        for(double x:new double[]{0.0,-0.0,1,-1,Double.MIN_VALUE,Double.MAX_VALUE,Double.NaN,Double.POSITIVE_INFINITY}){
            for(double y:new double[]{0.0,-0.0,-1,2,Double.MIN_NORMAL}){
                var axis=new MobCode.Vector(x,y,-0.0);
                var actual=MobCode.project(v,axis);
                if(axis.lengthSqr()==0){assertSame(axis,actual);continue;}
                var expected=axis.scale(v.dot(axis)).scale(1.0/axis.lengthSqr());
                assertEquals(expected.x,actual.x);assertEquals(expected.y,actual.y);assertEquals(expected.z,actual.z);
            }
        }
    }
    @Test void customVectorOperationsRemainVirtual(){
        int[] scales={0};
        var axis=new MobCode.Vector(1,0,0){
            @Override MobCode.Vector scale(double s){scales[0]++;return super.scale(s);}
        };
        var result=MobCode.project(new MobCode.Vector(2,1,1),axis);
        assertEquals(1,scales[0]);assertEquals(2,result.x);
    }
    static final class Item extends MobCode.Stack{
        final int count;Item(int count){this.count=count;}
        int getCount(){return count;}
        int getMaxStackSize(){return 64;}
    }
    static class Inventory implements MobCode.Container{
        int count,capacity=10,available=5;
        final List<Integer> visits=new ArrayList<>();
        public int getContainerSize(){count++;return capacity;}
        public MobCode.Stack getItem(int slot){visits.add(slot);return new Item(slot==available?63:64);}
    }
    @Test void flatSlotsReadSizeOnceAndStopAtFirstAvailable(){
        var inv=new Inventory();
        assertFalse(MobCode.full(inv,null));assertEquals(1,inv.count);
        assertEquals(List.of(0,1,2,3,4,5),inv.visits);
        inv.capacity=0;assertTrue(MobCode.full(inv,null));
        inv.capacity=-1;assertThrows(ArrayIndexOutOfBoundsException.class,()->MobCode.full(inv,null));
    }
    @Test void sidedSlotsKeepDuplicatesAndFaceOrder(){
        var dir=new MobCode.Direction();
        class Sided extends Inventory implements MobCode.Sided{
            public int[] getSlotsForFace(MobCode.Direction d){
                assertSame(dir,d);return new int[]{9,8,9,5,1};
            }
        }
        var inv=new Sided();assertFalse(MobCode.full(inv,dir));assertEquals(0,inv.count);
        assertEquals(List.of(9,8,9,5),inv.visits);
    }
    @Test void hopperOffsetUsesStrictIntersectionAtTouchingFaces(){
        var box=new MobCode.Box();box.maxX=box.maxY=box.maxZ=1;
        var h=new MobCode.Hopper(){MobCode.Box getSuckAabb(){return box;}};
        assertTrue(MobCode.intake(box,0,0,0,h));
        assertFalse(MobCode.intake(box,1,0,0,h));
        assertTrue(MobCode.intake(box,Math.nextDown(1.0),0,0,h));
        assertFalse(MobCode.intake(box,0,-1,0,h));
        assertFalse(MobCode.intake(box,Double.NaN,0,0,h));
        var mod=new MobCode.Box(){
            MobCode.Box move(double x,double y,double z){return this;}
            boolean intersects(MobCode.Box other){return other==box;}
        };
        assertTrue(MobCode.intake(mod,1,2,3,h));
    }
    @Test void emptyOrMismatchedDescriptionsDoNotProduceEdits()throws Exception{
        for(String name:List.of("entity/ai/sensing/Sensing","entity/ai/attributes/AttributeInstance","level/pathfinder/BinaryHeap",
                "level/pathfinder/WalkNodeEvaluator","phys/Vec3","phys/shapes/BitSetDiscreteVoxelShape",
                "level/block/entity/HopperBlockEntity","entity/item/ItemEntity")){
            ClassNode c=new ClassNode();c.name="net/minecraft/world/"+name;
            assertTrue(MobPass.scope(c.name));
            for(String method:List.of("<init>","calculateValue","clear","hasCollisions","checkNeighbourBlocks",
                    "withFilledBounds","projectedOn","isFullContainer","entityInside","areMergable")){
                c.methods.add(new MethodNode(ACC_PUBLIC,method,"()V",null,null));
            }
            List<String> sites=new ArrayList<>();
            MobPass.rewrite(c,sites);assertTrue(sites.isEmpty());
        }
    }
}
