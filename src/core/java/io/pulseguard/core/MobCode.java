package io.pulseguard.core;

import java.util.*;
import java.util.function.ToDoubleFunction;

/**
 * Java sources of the injected helpers. Stub types are remapped to their host
 * equivalents. No server method can link back to this file at runtime.
 */
final class MobCode {
    // Preserve the whole permutation, including equal keys, for subsequent sensors.
    static <T> void rank(List<T> list,ToDoubleFunction<? super T> distance){
        if(list.getClass()!=ArrayList.class || list.size()<32 || list.size()>65536){
            list.sort(Comparator.comparingDouble(distance));
            return;
        }
        int n=list.size();
        double[] keys=new double[n];
        boolean sorted=true;
        for(int i=0;i<n;i++){
            keys[i]=distance.applyAsDouble(list.get(i));
            if(i!=0 && Double.compare(keys[i-1],keys[i])>0)sorted=false;
        }
        if(sorted)return;
        int[] order=new int[n],scratch=new int[n];
        for(int i=0;i<n;i++)order[i]=i;
        for(int width=1;width<n;width*=2){
            for(int start=0;start<n;start+=width*2){
                int mid=Math.min(start+width,n),end=Math.min(mid+width,n);
                if(mid==end || Double.compare(keys[order[mid-1]],keys[order[mid]])<=0){
                    System.arraycopy(order,start,scratch,start,end-start);
                    continue;
                }
                int a=start,b=mid;
                for(int i=start;i<end;i++)
                    scratch[i]=(b==end || a<mid && Double.compare(keys[order[a]],keys[order[b]])<=0)
                            ?order[a++]:order[b++];
            }
            int[] swap=scratch;scratch=order;order=swap;
        }
        // Apply the permutation in cycles to avoid a second array of entity references.
        for(int i=0;i<n;i++){
            if(order[i]==i)continue;
            T head=list.get(i);
            int pos=i;
            while(order[pos]!=i){
                int next=order[pos];
                list.set(pos,list.get(next));
                order[pos]=pos;
                pos=next;
            }
            order[pos]=pos;
            list.set(pos,head);
        }
    }

    static void release(Object[] heap,int count){
        // Keep the empty-heap peek() result. The public getHeap() exposes only [0,size).
        if(count>1)Arrays.fill(heap,1,count,null);
    }

    static boolean fill(BitSet data,int sx,int sy,int sz,int x0,int y0,int z0,int x1,int y1,int z1){
        if(x1<=x0 || y1<=y0 || z1<=z0)return true;
        if(x0<0 || y0<0 || z0<0 || x1>sx || y1>sy || z1>sz ||
                (long)sx*sy>Integer.MAX_VALUE/sz)return false;
        if(z0==0 && z1==sz){
            if(y0==0 && y1==sy)data.set(x0*sy*sz,x1*sy*sz);
            else for(int x=x0;x<x1;x++)data.set((x*sy+y0)*sz,(x*sy+y1)*sz);
        }else for(int x=x0;x<x1;x++)for(int y=y0;y<y1;y++){
            int start=(x*sy+y)*sz;
            data.set(start+z0,start+z1);
        }
        return true;
    }

    static class Grid{int xSize,ySize,zSize;}
    static final class Packed extends Grid{BitSet storage;}
    static final class Axis{static final Axis Z=new Axis();}
    static int column(Grid g,Axis axis,int x,int y,boolean top){
        if(axis!=Axis.Z || !(g instanceof Packed p) || g.zSize<8 ||
                (long)g.xSize*g.ySize>Integer.MAX_VALUE/g.zSize)return -1;
        int depth=g.zSize;
        if(x<0||y<0||x>=g.xSize||y>=g.ySize)return top?0:depth;
        int start=(x*g.ySize+y)*depth;
        // BitSet's search functions are unbounded. Avoid walking through many unrelated
        // empty words beyond this column when a sparse, unusually large shape is queried.
        if(top?start>1024:(long)p.storage.length()-start-depth>1024)return -1;
        if(top){
            int z=p.storage.previousSetBit(start+depth-1);
            return z<start?0:z-start+1;
        }
        int z=p.storage.nextSetBit(start);
        return z<0||z>=start+depth?depth:z-start;
    }

    static class Vector{
        double x,y,z;
        Vector(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        double lengthSqr(){return x*x+y*y+z*z;}
        double dot(Vector v){return x*v.x+y*v.y+z*v.z;}
        Vector scale(double s){return new Vector(x*s,y*s,z*s);}
    }
    static Vector project(Vector v,Vector axis){
        double len=axis.lengthSqr();
        if(len==0)return axis;
        if(axis.getClass()!=Vector.class || v.getClass()!=Vector.class)
            return axis.scale(v.dot(axis)).scale(1.0/axis.lengthSqr());
        double dot=v.dot(axis),inv=1.0/len;
        // Do not reassociate the two multiplications, even under extreme coordinates.
        return new Vector(axis.x*dot*inv,axis.y*dot*inv,axis.z*dot*inv);
    }

    static class Direction{}
    interface Container{
        int getContainerSize();
        Stack getItem(int slot);
    }
    interface Sided extends Container{int[] getSlotsForFace(Direction dir);}
    abstract static class Stack{
        abstract int getCount();
        abstract int getMaxStackSize();
    }
    static boolean full(Container inv,Direction dir){
        if(inv instanceof Sided sided){
            for(int slot:sided.getSlotsForFace(dir)){
                Stack item=inv.getItem(slot);
                if(item.getCount()<item.getMaxStackSize())return false;
            }
        }else{
            int size=inv.getContainerSize();
            if(size<0)throw new ArrayIndexOutOfBoundsException(size);
            for(int i=0;i<size;i++){
                Stack item=inv.getItem(i);
                if(item.getCount()<item.getMaxStackSize())return false;
            }
        }
        return true;
    }

    static class Box{
        double minX,maxX,minY,maxY,minZ,maxZ;
        Box move(double x,double y,double z){throw new UnsupportedOperationException();}
        boolean intersects(Box other){throw new UnsupportedOperationException();}
    }
    abstract static class Hopper{abstract Box getSuckAabb();}
    static boolean intake(Box src,double dx,double dy,double dz,Hopper hopper){
        if(src.getClass()!=Box.class)return src.move(dx,dy,dz).intersects(hopper.getSuckAabb());
        Box dst=hopper.getSuckAabb();
        return src.minX+dx<dst.maxX && src.maxX+dx>dst.minX &&
                src.minY+dy<dst.maxY && src.maxY+dy>dst.minY &&
                src.minZ+dz<dst.maxZ && src.maxZ+dz>dst.minZ;
    }
}
