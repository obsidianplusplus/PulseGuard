package io.pulseguard.core;

import java.util.*;
import java.util.function.*;

/**
 * Source templates for WorldPass. The small nested types describe host descriptors only.
 * No references to these types survive in the transformed classes.
 */
final class WorldKernel {
    // These two stub bodies only exercise the template in tests. The output calls the
    // actual server's static methods. The order of every distance operation stays z,y,x.
    static class Zoom { static double getFiddle(long state){return ((state & 255)-128)/512.0;} }
    static class Step { static long next(long value,long offset){return 13*value+offset;} }
    static int nearest(long seed,int x,int y,int z,double fx,double fy,double fz){
        double best=Double.POSITIVE_INFINITY;
        int nearest=0;
        for(int a=0;a<2;a++){
            int u=x+a;
            long sx=Step.next(seed,u);
            for(int b=0;b<2;b++){
                int v=y+b;
                long sy=Step.next(sx,v);
                for(int c=0;c<2;c++){
                    int w=z+c;
                    long s=Step.next(sy,w);
                    s=Step.next(s,u);
                    s=Step.next(s,v);
                    s=Step.next(s,w);
                    double dx=(fx-a)+Zoom.getFiddle(s);
                    s=Step.next(s,seed);
                    double dy=(fy-b)+Zoom.getFiddle(s);
                    s=Step.next(s,seed);
                    double dz=(fz-c)+Zoom.getFiddle(s);
                    double score=dz*dz+dy*dy+dx*dx;
                    if(best>score){
                        nearest=(a<<2)|(b<<1)|c;
                        best=score;
                    }
                }
            }
        }
        return nearest;
    }

    static abstract class Axis { abstract long distance(long v); }
    // Preserve signed long wrapping and the evaluation order of all seven axis functions.
    static long axes(Axis[] p,long[] values){
        long a=p[0].distance(values[0]), b=p[1].distance(values[1]), c=p[2].distance(values[2]);
        long d=p[3].distance(values[3]), e=p[4].distance(values[4]), f=p[5].distance(values[5]);
        long g=p[6].distance(values[6]);
        return a*a+b*b+c*c+d*d+e*e+f*f+g*g;
    }

    interface Bits{
        int getBits();
        int getSize();
        long[] getRaw();
        void getAll(IntConsumer callback);
        int get(int index);
        void set(int index,int value);
    }
    // Compiled signatures, also a controlled fixture for testing the exact-class checks.
    static class Packed implements Bits {
        int width,size; long[] raw;
        public int getBits(){return width;}
        public int getSize(){return size;}
        public long[] getRaw(){return raw;}
        public void getAll(IntConsumer sink){for(int i=0;i<size;i++)sink.accept(get(i));}
        public int get(int i){return (int)(raw[i/(64/width)]>>>(i%(64/width)*width))&((1<<width)-1);}
        public void set(int i,int value){throw new UnsupportedOperationException();}
    }
    static class Sky {
        Bits heightmap;
        int minY;
        int extendSourcesBelowWorld(int v){return v==minY?Integer.MIN_VALUE:v;}
    }
    // Keep all padding bits, including the unused high bits of the final word.
    static void fillSky(Sky sky,int y){
        Bits height=sky.heightmap;
        int v=y-sky.minY;
        if(height.getClass()==Packed.class){
            int bits=height.getBits();
            if(bits>0 && bits<=31 && v>=0 && (v>>>bits)==0){
                long[] raw=height.getRaw();
                int size=height.getSize(),lanes=64/bits,full=size/lanes,tail=size%lanes;
                long pattern=0;
                for(int i=0;i<lanes;i++)pattern=(pattern<<bits)|v;
                int width=lanes*bits;
                if(width==64)Arrays.fill(raw,0,full,pattern);
                else{
                    long keep=-1L<<width;
                    for(int i=0;i<full;i++)raw[i]=(raw[i]&keep)|pattern;
                }
                if(tail!=0){
                    long keep=-1L<<(tail*bits);
                    raw[full]=(raw[full]&keep)|(pattern&~keep);
                }
                return;
            }
        }
        for(int i=0;i<height.getSize();i++)height.set(i,v);
    }

    static int maxSky(Sky sky){
        Bits height=sky.heightmap;
        int high=Integer.MIN_VALUE;
        if(height.getClass()==Packed.class && height.getBits()<=31){
            int bits=height.getBits(),count=height.getSize(),lanes=64/bits,mask=(1<<bits)-1;
            long[] raw=height.getRaw();
            for(int word=0;count>0;word++,count-=lanes){
                long pack=raw[word];
                if(pack==0){high=Math.max(high,0);continue;}
                for(int i=Math.min(count,lanes);i>0;i--){
                    high=Math.max(high,(int)pack & mask);
                    pack>>>=bits;
                }
                if(high==mask)break;
            }
        }else{
            for(int i=0;i<height.getSize();i++){
                int v=height.get(i);
                if(v>high)high=v;
            }
        }
        return sky.extendSourcesBelowWorld(high+sky.minY);
    }

    static abstract class Counter { abstract int addTo(int id,int count); }
    // Reproduce the map's first-insertion order, including for a zero key.
    static void histogram(Bits bits,IntConsumer fallback,Counter counts){
        if(bits.getClass()!=Packed.class || bits.getSize()!=4096 || bits.getBits()>8){
            bits.getAll(fallback);
            return;
        }
        int width=bits.getBits(),lanes=64/width,mask=(1<<width)-1;
        int[] freq=new int[mask+1];
        byte[] order=new byte[mask+1];
        int unique=0,remain=4096;
        long[] raw=bits.getRaw();
        for(int word=0;remain>0;remain-=lanes,word++){
            long pack=raw[word];
            for(int n=Math.min(remain,lanes);n>0;n--){
                int id=(int)pack&mask;
                if(freq[id]++==0)order[unique++]=(byte)id;
                pack>>>=width;
            }
        }
        for(int i=0;i<unique;i++){
            int id=order[i]&255;
            counts.addTo(id,freq[id]);
        }
    }

    static class Grid {}
    static class Position extends Grid {}
    static abstract class Spread {
        long pulseguard$holeBits;
        abstract short getCacheKey(Position pos);
        abstract boolean lambda$isHole$0(Position pos,short key);
        abstract boolean pulseguard$farHole(Position pos,short key);
    }
    // A key, not a world position, is the unit of identity in SpreadContext.
    static boolean hole(Spread ctx,Position position){
        short key=ctx.getCacheKey(position);
        int x=((key>>>8)&255)-126,z=(key&255)-126;
        if(x<0 || x>4 || z<0 || z>4)return ctx.pulseguard$farHole(position,key);
        int shift=(5*x+z)*2;
        long prior=(ctx.pulseguard$holeBits>>>shift)&3L;
        if(prior==0){
            boolean yes=ctx.lambda$isHole$0(position,key);
            ctx.pulseguard$holeBits|=(yes?2L:1L)<<shift;
            return yes;
        }
        return prior==2L;
    }

    static abstract class Property{
        abstract int getInternalIndex(Comparable<?> value);
    }
    static abstract class IntProp extends Property {}
    static abstract class EnumProp extends Property {}
    static Object advance(List<?> values,Object current,Property prop){
        if((prop instanceof IntProp || prop instanceof EnumProp) && current!=null){
            int i=prop.getInternalIndex((Comparable<?>)current);
            if(i>=0 && i<values.size() && current.equals(values.get(i)))
                return values.get(i+1==values.size()?0:i+1);
        }
        int index=values.indexOf(current)+1;
        return index==values.size()?values.getFirst():values.get(index);
    }

    static class Box {
        Box(int a,int b,int c,int d,int e,int f){}
        int minX(){return 0;} int minY(){return 0;} int minZ(){return 0;}
        int maxX(){return 0;} int maxY(){return 0;} int maxZ(){return 0;}
        Box encapsulate(Box box){throw new UnsupportedOperationException();}
        boolean isInside(Grid pos){throw new UnsupportedOperationException();}
        static Optional<Box> encapsulatingBoxes(Iterable<Box> boxes){throw new UnsupportedOperationException();}
    }
    static abstract class Piece{
        abstract Box getBoundingBox();
        static Box createBoundingBox(java.util.stream.Stream<Piece> pieces){throw new UnsupportedOperationException();}
    }
    static boolean inside(List<Piece> pieces,Position pos){
        for(int i=0,n=pieces.size();i<n;i++)if(pieces.get(i).getBoundingBox().isInside(pos))return true;
        return false;
    }
    static Box bounds(List<Piece> pieces){
        int n=pieces.size();
        if(n==0)return Piece.createBoundingBox(pieces.stream());
        Box first=pieces.get(0).getBoundingBox();
        Box out=first.getClass()==Box.class
                ?new Box(first.minX(),first.minY(),first.minZ(),first.maxX(),first.maxY(),first.maxZ())
                :Box.encapsulatingBoxes(Collections.singletonList(first)).orElseThrow();
        for(int i=1;i<n;i++)out.encapsulate(pieces.get(i).getBoundingBox());
        return out;
    }

    static class Block {}
    static class Blocks { static Block AIR; }
    static abstract class State { abstract boolean is(Block block); }
    static class Cursor extends Position {
        Cursor set(int x,int y,int z){return this;}
    }
    static class Kind {}
    static abstract class Column {
        Predicate<State> isOpaque;
        abstract void setHeight(int x,int z,int height);
    }
    static abstract class Chunk {
        abstract Column getOrCreateHeightmapUnprimed(Kind type);
        abstract int getHighestSectionPosition();
        abstract int getMinY();
        abstract State getBlockState(Position position);
    }
    // Modern primeHeightmaps has one fixed set of maps, copied into a work list per column.
    static void prime(Chunk chunk,Set<Kind> types){
        Column[] columns=new Column[types.size()];
        int n=0;
        for(Kind t:types)columns[n++]=chunk.getOrCreateHeightmapUnprimed(t);
        int top=chunk.getHighestSectionPosition()+16;
        Cursor cursor=new Cursor();
        int mask=(1<<n)-1;
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            int pending=mask;
            for(int y=top-1;y>=chunk.getMinY();y--){
                cursor.set(x,y,z);
                State s=chunk.getBlockState(cursor);
                if(s.is(Blocks.AIR))continue;
                for(int todo=pending;todo!=0;todo&=todo-1){
                    int i=Integer.numberOfTrailingZeros(todo);
                    Column column=columns[i];
                    if(column.isOpaque.test(s)){
                        column.setHeight(x,z,y+1);
                        pending&=~(1<<i);
                    }
                }
                if(pending==0)break;
            }
        }
    }
}
