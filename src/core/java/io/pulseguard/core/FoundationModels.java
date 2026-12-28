package io.pulseguard.core;

import java.util.*;

/**
 * Compile-time shapes for the exact hosts listed in FoundationPass. No host loads these types.
 * Each original$ method is replaced by that host's own original implementation.
 */
final class FoundationModels {
    static class Cursor {
        int width,height,index,end,x,y,z;
        boolean original$advance(){throw new AssertionError();}
        boolean advance(){
            if(index==end)return false;
            // Invalid extents and negative counter overflows stay with the host.
            if(width<=0 || height<=0 || index<0)return original$advance();
            if(index==0){x=0;y=0;z=0;}
            else if(++x==width){
                x=0;
                if(++y==height){y=0;z++;}
            }
            index++;
            return true;
        }
    }

    static class Section {
        static long blockToSection(long packed){
            // X already occupies the high 22 bits. Move Z left by four, sign-extend Y.
            return (packed & (-1L<<42)) | ((packed<<4)&(0x3fffffL<<20))
                    | ((packed<<52>>56)&0xfffffL);
        }
    }

    static class MathOps {
        static float wrapDegrees(float x){
            if(x>=-180F && x<180F)return x;
            float y=x%360F;
            if(y>=180F)y-=360F;
            if(y< -180F)y+=360F;
            return y;
        }
        static double wrapDegrees(double x){
            if(x>=-180D && x<180D)return x;
            double y=x%360D;
            if(y>=180D)y-=360D;
            if(y< -180D)y+=360D;
            return y;
        }
        static int smallestEncompassingPowerOfTwo(int n){
            int v=n-1;
            if(v<0)return 0;
            if(v==0)return 1;
            return 1<<(32-Integer.numberOfLeadingZeros(v));
        }
        static int original$ceillog2(int n){throw new AssertionError();}
        static int original$log2(int n){throw new AssertionError();}
        static int ceillog2(int n){
            return n<=0?original$ceillog2(n):32-Integer.numberOfLeadingZeros(n-1);
        }
        static int log2(int n){
            return n<=0?original$log2(n):31-Integer.numberOfLeadingZeros(n);
        }
    }

    static class Colors {
        static int average(int a,int b){
            return (a&b)+(((a^b)&0xfefefefe)>>>1);
        }
    }

    static class Text {
        static String original$stripColor(String s){throw new AssertionError();}
        static String stripColor(String s){
            return s.indexOf(167)<0?s:original$stripColor(s);
        }
        static int lineCount(String s){
            if(s.isEmpty())return 0;
            int count=1;
            for(int i=0;i<s.length();i++){
                char c=s.charAt(i);
                if(c=='\r' && i+1<s.length() && s.charAt(i+1)=='\n')i++;
                else if(c!='\n' && c!='\r' && c!=11 && c!=12 && c!=133 && c!=8232 && c!=8233)continue;
                count++;
            }
            return count;
        }
        static boolean endsWithNewLine(String s){
            if(s.isEmpty())return false;
            char c=s.charAt(s.length()-1);
            return c=='\n' || c=='\r' || c==11 || c==12 || c==133 || c==8232 || c==8233;
        }
        static boolean isAllowedChatCharacter(int c){return c!=167&&c>=32&&c!=127;}
        static String filterText(String s,boolean allowLf){
            StringBuilder out=null;
            int start=0;
            for(int i=0;i<s.length();i++){
                char c=s.charAt(i);
                if(isAllowedChatCharacter(c) || (allowLf && c=='\n'))continue;
                if(out==null)out=new StringBuilder(s.length());
                out.append(s,start,i);
                start=i+1;
            }
            if(out==null)return s.isEmpty()?"":new String(s);
            return out.append(s,start,s.length()).toString();
        }
    }

    static class Inventory {
        Object defaultValue;
        List<Object> list;
        void original$clear(){throw new AssertionError();}
        void clear(){
            if(getClass()==Inventory.class && defaultValue==null && list.getClass()==ArrayList.class){
                if(!list.isEmpty())list.clear();
            }else original$clear();
        }
    }

    static class Ring {
        int head,size;
        Object[] contents;
        void original$copyCount(Object[] array,int n){throw new AssertionError();}
        void copyCount(Object[] array,int n){
            if(n==0)return;
            if(getClass()!=Ring.class || n<0 || n>size || array==contents || array.length<n ||
                    head<0 || head>Integer.MAX_VALUE-n || contents.length==0){
                original$copyCount(array,n);
                return;
            }
            // Head can exceed the physical capacity after consecutive removeFirst calls.
            int first=head%contents.length;
            int beforeWrap=Math.min(n,contents.length-first);
            System.arraycopy(contents,first,array,0,beforeWrap);
            if(n!=beforeWrap)System.arraycopy(contents,0,array,beforeWrap,n-beforeWrap);
        }
        int getIndex(int i){
            int raw=i+head, n=contents.length;
            if(raw>=0 && raw<n)return raw;
            if(n>0 && raw>=n && raw-n<n)return raw-n;
            return raw%n;
        }
    }

    static class Block {}
    static class Saved {}
    static class Scheduled {Saved toSavedTick(long now){throw new AssertionError();}}
    static class ChunkTicks {
        Queue<Scheduled> tickQueue;
        List<Saved> pendingTicks;
        long lastSaved;
        Set<?> ticksPerPosition;
        boolean original$hasScheduledTick(Block pos,Object type){throw new AssertionError();}
        boolean hasScheduledTick(Block pos,Object type){
            if(ticksPerPosition.isEmpty() && pos!=null && pos.getClass()==Block.class)return false;
            return original$hasScheduledTick(pos,type);
        }
        List<Saved> original$pack(long now){throw new AssertionError();}
        List<Saved> pack(long now){
            if(tickQueue.size()>1)return original$pack(now);
            lastSaved=now;
            List<Saved> result=new ArrayList<>(tickQueue.size());
            if(pendingTicks!=null)result.addAll(pendingTicks);
            Scheduled one=tickQueue.peek();
            if(one!=null)result.add(one.toSavedTick(now));
            return result;
        }
    }

    static class PixelPatch {
        final int x,y,width,height;
        final byte[] pixels;
        PixelPatch(int x,int y,int width,int height,byte[] pixels){
            this.x=x;this.y=y;this.width=width;this.height=height;this.pixels=pixels;
        }
    }
    static class MapView {
        int minDirtyX,minDirtyY,maxDirtyX,maxDirtyY;
        PixelPatch original$createPatch(byte[] colors){throw new AssertionError();}
        PixelPatch createPatch(byte[] colors){
            int x=minDirtyX,y=minDirtyY,w=maxDirtyX+1-x,h=maxDirtyY+1-y;
            if(x<0 || y<0 || maxDirtyX>=128 || maxDirtyY>=128 || w<=0 || h<=0 ||
                    colors==null || colors.length<16384)return original$createPatch(colors);
            byte[] copy=new byte[w*h];
            if(w==128)System.arraycopy(colors,y*128,copy,0,copy.length);
            else if(w==1)for(int dy=0;dy<h;dy++)copy[dy]=colors[x+128*(y+dy)];
            else for(int dy=0;dy<h;dy++)System.arraycopy(colors,(y+dy)*128+x,copy,dy*w,w);
            return new PixelPatch(x,y,w,h,copy);
        }
    }

    record Weighted(Object value,int weight){}
    static class Selector {
        Weighted[] entries;
        int[] pulseguard$ends;
        int[] pulseguard$prefix(){
            // Smaller linear scans can beat branch-heavy binary search on hot arrays.
            if(entries.length<128)return null;
            int[] ends=new int[entries.length];
            int sum=0;
            for(int i=0;i<entries.length;i++){
                if(entries[i]==null)return null;
                int w=entries[i].weight();
                if(w<0 || sum>Integer.MAX_VALUE-w)return null;
                ends[i]=sum+=w;
            }
            return ends;
        }
        Object original$get(int index){throw new AssertionError();}
        Object get(int index){
            int[] ends=pulseguard$ends;
            if(ends==null || index<0 || index>=ends[ends.length-1])return original$get(index);
            if(index<ends[0])return entries[0].value();
            int lo=1,hi=ends.length-1;
            while(lo<hi){
                int mid=(lo+hi)>>>1;
                if(ends[mid]>index)hi=mid;
                else lo=mid+1;
            }
            return entries[lo].value();
        }
    }

    static class Types {
        Map<Class<?>,List<Object>> byClass;
        List<Object> allInstances;
        Class<?> baseClass;
        boolean original$add(Object o){throw new AssertionError();}
        boolean original$remove(Object o){throw new AssertionError();}
        boolean add(Object o){
            if(byClass.size()==1)return baseClass.isInstance(o) && allInstances.add(o);
            return original$add(o);
        }
        boolean remove(Object o){
            if(byClass.size()==1)return baseClass.isInstance(o) && allInstances.remove(o);
            return original$remove(o);
        }
    }
}
