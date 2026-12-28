package io.pulseguard.lab;

import java.util.*;
import java.util.function.*;

/**
 * Pure operations on caller-owned world snapshots. X is the fastest axis, then Z, then Y.
 * Coordinates are local unless marked otherwise and all ranges are half-open. Arrays must
 * remain stable for the duration of a call. Callbacks must be pure and independent of order.
 * No method schedules a task, opens a file, acquires a ticket or mutates a server world.
 */
public final class WorldKernels {
    private WorldKernels() {}
    private static void need(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid world snapshot or range");
    }
    private static int size(int w, int h) {
        need(w > 0 && h > 0);
        return Math.multiplyExact(w, h);
    }
    private static int inc(int n) { return Math.incrementExact(n); }
    private static void grid(int w, int h, int len) { need(size(w,h)==len); }
    private static void index(int k, int cap) { need(k>=0 && k<cap); }
    public record Rect(int x0, int z0, int x1, int z1) {
        public Rect { need(x0<=x1 && z0<=z1); }
    }

    /** W001. Count overlapping rectangular requests in O(cells + requests). */
    static int[] requestCoverage(int w, int h, Rect[] requests) {
        int[] counts = new int[size(w,h)];
        for (Rect r : requests) {
            need(r.x0>=0 && r.z0>=0 && r.x1<=w && r.z1<=h);
            if (r.x0==r.x1 || r.z0==r.z1) continue;
            counts[r.x0+w*r.z0]++;
            if (r.x1<w) counts[r.x1+w*r.z0]--;
            if (r.z1<h) {
                counts[r.x0+w*r.z1]--;
                if (r.x1<w) counts[r.x1+w*r.z1]++;
            }
        }
        for (int z=0,i=0;z<h;z++) {
            int row=0;
            for (int x=0;x<w;x++,i++) {
                row+=counts[i];
                counts[i]=row+(z==0?0:counts[i-w]);
            }
        }
        return counts;
    }

    /** W002. Unobstructed eight-neighbor level field. Integer.MAX_VALUE means no source. */
    static int[] ticketLevels(int w, int h, int[] initial) {
        grid(w,h,initial.length);
        int[] a=initial.clone();
        for (int v : a) need(v>=0);
        for (int dir : new int[]{1,-1}) {
            for (int i=dir==1?0:a.length-1; i>=0 && i<a.length; i+=dir) {
                int x=i%w, prev=i-w*dir, best=Integer.MAX_VALUE;
                if ((dir>0 && x>0) || (dir<0 && x<w-1)) best=a[i-dir];
                if (prev>=0 && prev<a.length) {
                    best=Math.min(best,a[prev]);
                    if (x>0) best=Math.min(best,a[prev-1]);
                    if (x<w-1) best=Math.min(best,a[prev+1]);
                }
                if (best<a[i]) a[i]=best+1;
            }
        }
        return a;
    }

    /** W003. Return centers whose entire square of dependencies is present. */
    static BitSet completeCenters(int w, int h, boolean[] present, int radius) {
        grid(w,h,present.length);
        need(radius>=0);
        BitSet result=new BitSet();
        if (radius>(Math.min(w,h)-1)/2) return result;
        int[] missing=new int[w];
        int side=radius*2+1;
        for (int z=0;z<h;z++) {
            int count=0;
            for (int x=0;x<w;x++) {
                if (!present[z*w+x]) missing[x]++;
                if (z>=side && !present[(z-side)*w+x]) missing[x]--;
                count+=missing[x];
                if (x>=side) count-=missing[x-side];
                if (x>=side-1 && z>=side-1 && count==0) result.set((z-radius)*w+x-radius);
            }
        }
        return result;
    }

    /** W004. Minimum number of nonoverlapping lanes for independent jobs on one chunk row. */
    static int[] stripeLanes(int[] from, int[] to) {
        int n=from.length;
        need(to.length==n);
        Integer[] order=new Integer[n];
        for (int i=0;i<n;i++) { need(from[i]<to[i]); order[i]=i; }
        Arrays.sort(order,Comparator.comparingInt(i->from[i]));
        int[] lanes=new int[n];
        PriorityQueue<Integer> active=new PriorityQueue<>(Comparator.<Integer>comparingInt(i->to[i]).thenComparingInt(i->i));
        int next=0;
        for (int i : order) {
            lanes[i]=!active.isEmpty() && to[active.peek()]<=from[i]?lanes[active.remove()]:next++;
            active.add(i);
        }
        return lanes;
    }

    /** W005. Translate an immutable square or rectangular sample window. Read only new local cells. */
    static int[] moveWindow(int w, int h, int[] old, int dx, int dz, IntBinaryOperator readNew) {
        grid(w,h,old.length);
        int[] out=new int[old.length];
        int start=Math.clamp(-(long)dx,0,w), stop=Math.clamp((long)w-dx,0,w);
        for(int z=0;z<h;z++) {
            long source=(long)z+dz;
            int left=0,right=0;
            if (source>=0 && source<h && start<stop) {
                left=start; right=stop;
                System.arraycopy(old,(int)source*w+(start+dx),out,z*w+start,stop-start);
            }
            for (int x=0;x<left;x++) out[z*w+x]=readNew.applyAsInt(x,z);
            for (int x=right;x<w;x++) out[z*w+x]=readNew.applyAsInt(x,z);
        }
        return out;
    }

    /** W006. Minimum fixed-duration leases to cover sorted, discrete access instants.
     * A lease starting at tick t covers [t,t+duration). Only for planning, never modifies tickets. */
    static long[] leaseStarts(long[] accesses,long duration) {
        need(duration>0);
        long[] starts=new long[accesses.length];
        int n=0;
        for(int i=0;i<accesses.length;i++) {
            long tick=accesses[i];
            need(i==0 || tick>=accesses[i-1]);
            // Move the first uncovered access to the left endpoint of a new lease.
            if(n==0||Long.compareUnsigned(tick-starts[n-1],duration)>=0)starts[n++]=tick;
        }
        return Arrays.copyOf(starts,n);
    }

    /** W007. Compute dirty closure once across shared and cyclic dependencies. */
    static BitSet dirtyDependents(int[][] dependents, BitSet changed) {
        int n=dependents.length;
        need(changed.length()<=n);
        BitSet dirty=(BitSet)changed.clone();
        int[] queue=new int[n];
        int end=0;
        for (int i=changed.nextSetBit(0);i>=0;i=changed.nextSetBit(i+1)) queue[end++]=i;
        for (int i=0;i<end;i++) for (int target : dependents[queue[i]]) {
            index(target,n);
            if (!dirty.get(target)) { dirty.set(target); queue[end++]=target; }
        }
        return dirty;
    }

    /** W008. Earliest start time of each DAG task on unlimited workers. Reject cyclic plans. */
    static long[] stageStarts(int[][] dependents, long[] durations) {
        int n=dependents.length;
        need(n==durations.length);
        int[] pending=new int[n], queue=new int[n];
        long[] start=new long[n];
        for (int[] row : dependents) for (int j : row) { index(j,n); pending[j]=inc(pending[j]); }
        int end=0;
        for (int i=0;i<n;i++) {
            need(durations[i]>=0);
            if (pending[i]==0) queue[end++]=i;
        }
        for (int i=0;i<end;i++) {
            int task=queue[i];
            long finish=Math.addExact(start[task],durations[task]);
            for (int j : dependents[task]) {
                start[j]=Math.max(start[j],finish);
                if (--pending[j]==0) queue[end++]=j;
            }
        }
        need(end==n);
        return start;
    }

    public record Span(int start, int end) {
        public Span { need(start>=0 && start<end); }
    }

    /** W009. Coalesce already sorted, disjoint disk reads within hard gap and span limits. */
    static Span[] readExtents(Span[] ordered, int maxGap, int maxLength) {
        need(maxGap>=0 && maxLength>0);
        List<Span> out=new ArrayList<>();
        int start=-1,end=0;
        for (Span s : ordered) {
            need(s.start>=end && s.end-s.start<=maxLength);
            if (start<0) start=s.start;
            else if (s.start-end>maxGap || s.end-start>maxLength) {
                out.add(new Span(start,end));
                start=s.start;
            }
            end=s.end;
        }
        if (start>=0) out.add(new Span(start,end));
        return out.toArray(Span[]::new);
    }

    /** W010. Plan a contiguous sector allocation in a fixed file without touching either header sector. */
    static int freeSectorRun(BitSet used, int capacity, int length) {
        need(capacity>=2 && length>0 && capacity<Integer.MAX_VALUE);
        int candidate=2;
        while (candidate<=capacity-length) {
            candidate=used.nextClearBit(candidate);
            if (candidate<0 || candidate>capacity-length) break;
            int blocker=used.nextSetBit(candidate);
            if (blocker<0 || blocker-candidate>=length) return candidate;
            if (blocker>=capacity) break;
            candidate=blocker+1;
        }
        return -1;
    }

    public record Palette(int[] registryIds, int[] slots) {}

    /** W011. Remove unreachable slots without changing relative palette order or deduplicating IDs. */
    static Palette compactPalette(int[] ids, int[] slots) {
        int[] map=new int[ids.length];
        for(int s:slots) { index(s,ids.length); map[s]=1; }
        int used=0;
        for(int s:map) used+=s;
        int[] keys=new int[used], out=new int[slots.length];
        int j=0;
        for(int i=0;i<ids.length;i++) if(map[i]!=0) { keys[j]=ids[i]; map[i]=j++; }
        for(int i=0;i<slots.length;i++) out[i]=map[slots[i]];
        return new Palette(keys,out);
    }

    /** W012. Last-write-wins indices in original order. Only for silent snapshot edits. */
    static int[] survivingEdits(int[] positions, int cells) {
        need(cells>=0);
        BitSet touched=new BitSet();
        int[] reverse=new int[Math.min(positions.length,cells)];
        int start=reverse.length;
        for (int i=positions.length-1;i>=0;i--) {
            int pos=positions[i];
            index(pos,cells);
            if (!touched.get(pos)) { touched.set(pos); reverse[--start]=i; }
        }
        return Arrays.copyOfRange(reverse,start,reverse.length);
    }

    private record Key(int[] row) {
        @Override public int hashCode(){ return Arrays.hashCode(row); }
        @Override public boolean equals(Object other){ return other instanceof Key k && Arrays.equals(row,k.row); }
    }

    /** W013. Exact section deduplication by content. Returns first representative indices, never aliased arrays. */
    static int[] sectionRepresentatives(int[][] sections) {
        Map<Key,Integer> known=new HashMap<>();
        int[] out=new int[sections.length];
        for(int i=0;i<out.length;i++) {
            var previous=known.putIfAbsent(new Key(Objects.requireNonNull(sections[i])),i);
            out[i]=previous==null?i:previous;
        }
        return out;
    }

    /** W014. Flat sequence of exclusive end and value pairs for layered snapshot data. */
    static int[] layerRuns(int[] values) {
        if(values.length==0) return new int[0];
        int[] pairs=new int[16];
        int n=0;
        for(int i=1;i<=values.length;i++) if (i==values.length || values[i]!=values[i-1]) {
            if(n==pairs.length) pairs=Arrays.copyOf(pairs,Math.multiplyExact(n,2));
            pairs[n++]=i;
            pairs[n++]=values[i-1];
        }
        return Arrays.copyOf(pairs,n);
    }

    /** W015. Stable, near-to-far order by Chebyshev distance for local chunk offsets. */
    static int[] ringOrder(int[] dx,int[] dz,int radius) {
        need(dx.length==dz.length && radius>=0);
        int[] offsets=new int[inc(radius)], keys=new int[dx.length], result=new int[dx.length];
        for(int i=0;i<keys.length;i++) {
            need(dx[i]>=-radius && dx[i]<=radius && dz[i]>=-radius && dz[i]<=radius);
            int k=Math.max(Math.abs(dx[i]),Math.abs(dz[i]));
            keys[i]=k;
            offsets[k]++;
        }
        for(int i=1;i<offsets.length;i++) offsets[i]+=offsets[i-1];
        for(int i=keys.length-1;i>=0;i--) result[--offsets[keys[i]]]=i;
        return result;
    }

    public record RegionGroups(long[] regionKeys, int[] starts, int[] members) {}

    /** W016. Stable region file batches. Region X occupies the high word, Z the low word. */
    static RegionGroups groupRegions(int[] cx,int[] cz) {
        need(cx.length==cz.length);
        Map<Long,Integer> byRegion=new LinkedHashMap<>();
        int[] group=new int[cx.length], members=new int[cx.length];
        for(int i=0;i<cx.length;i++) {
            long key=((long)(cx[i]>>5)<<32) | Integer.toUnsignedLong(cz[i]>>5);
            group[i]=byRegion.computeIfAbsent(key,ignored->byRegion.size());
        }
        int[] offsets=new int[inc(byRegion.size())];
        long[] regions=new long[byRegion.size()];
        byRegion.forEach((key,id)->regions[id]=key);
        for(int g:group) offsets[g]++;
        for(int i=1;i<offsets.length;i++) offsets[i]+=offsets[i-1];
        for(int i=group.length-1;i>=0;i--) members[--offsets[group[i]]]=i;
        return new RegionGroups(regions,offsets,members);
    }

    /** W017. Optimal offline region file open count for a complete request trace under fixed capacity.
     * Starts cold. An opened file must occupy a slot and the farthest future use is evicted first.
     * Equal-cost files only. No handles are opened or retained. Trace limit 262,144 requests. */
    static int minimumRegionOpens(long[] requests,int capacity) {
        int n=requests.length;
        need(n<=262_144 && capacity>=0);
        if(capacity==0 || n==0)return n;
        Map<Long,Integer> nextByRegion=new HashMap<>();
        int[] future=new int[n];
        for(int i=n-1;i>=0;i--) {
            Integer next=nextByRegion.put(requests[i],i);
            // Terminal markers must be distinct and sort after all real accesses.
            future[i]=next==null?n+i:next;
        }
        if(capacity>=nextByRegion.size())return nextByRegion.size();
        TreeSet<Integer> nextVisits=new TreeSet<>();
        int opens=0;
        for(int i=0;i<n;i++) {
            if(!nextVisits.remove(i)) {
                opens++;
                if(nextVisits.size()==capacity)nextVisits.pollLast();
            }
            nextVisits.add(future[i]);
        }
        return opens;
    }

    /** W018. Largest fully loaded rectangle by monotone skyline. First encountered maximum wins. */
    static Rect largestReadyArea(int w,int h,boolean[] present) {
        grid(w,h,present.length);
        int[] heights=new int[inc(w)], stack=new int[w];
        Rect best=new Rect(0,0,0,0);
        int area=0;
        for (int z=0;z<h;z++) {
            int top=-1;
            for(int x=0;x<=w;x++) {
                if (x<w) heights[x]=present[z*w+x]?heights[x]+1:0;
                while(top>=0&&heights[stack[top]]>heights[x]) {
                    int high=heights[stack[top--]];
                    int left=top<0?0:stack[top]+1;
                    if ((x-left)*high>area) {
                        area=(x-left)*high;
                        best=new Rect(left,z+1-high,x,z+1);
                    }
                }
                if(x<w)stack[++top]=x;
            }
        }
        return best;
    }

    /** W019. Collapse sibling quadrants into a disjoint dyadic cover of the selected chunks. */
    static Rect[] alignedCover(int side,boolean[] selected) {
        grid(side,side,selected.length);
        need(Integer.bitCount(side)==1);
        List<Rect> result=new ArrayList<>();
        if(cover(selected,side,0,0,side,result)) result.add(new Rect(0,0,side,side));
        return result.toArray(Rect[]::new);
    }
    private static boolean cover(boolean[] a,int stride,int x,int z,int n,List<Rect> out) {
        if(n==1)return a[z*stride+x];
        int half=n/2,mask=0;
        for(int k=0;k<4;k++) if(cover(a,stride,x+(k&1)*half,z+(k>>1)*half,half,out))mask|=1<<k;
        if(mask==15) return true;
        for(int k=0;k<4;k++) if((mask&(1<<k))!=0) {
            int a0=x+(k&1)*half,b0=z+(k>>1)*half;
            out.add(new Rect(a0,b0,a0+half,b0+half));
        }
        return false;
    }

    /** W020. Intersect signed, sorted chunk-key lists with duplicate suppression. */
    static long[] commonChunks(long[] first, long[] second) {
        long[] out=new long[Math.min(first.length,second.length)];
        int count=0,i=0,j=0;
        while(i<first.length&&j<second.length) {
            long a=first[i],b=second[j];
            if (a==b && (count==0 || out[count-1]!=a)) out[count++]=a;
            if (a<=b) i++;
            if (b<=a) j++;
        }
        return Arrays.copyOf(out,count);
    }

    private static double mix(double a,double b,double t) { return a+t*(b-a); }

    /** W021. Sample one cell on its half-open regular grid. Corners are in X,Z,Y order. */
    static double[] interpolateCell(int w,int h,int depth,double[] corners) {
        need(corners.length==8);
        double[] out=new double[size(size(w,h),depth)];
        int i=0;
        for(int y=0;y<depth;y++) {
            double t=(double)y/depth;
            double a=mix(corners[0],corners[4],t),b=mix(corners[1],corners[5],t);
            double c=mix(corners[2],corners[6],t),d=mix(corners[3],corners[7],t);
            for(int z=0;z<h;z++) {
                double u=(double)z/h,lo=mix(a,c,u),hi=mix(b,d,u);
                for(int x=0;x<w;x++) out[i++]=mix(lo,hi,(double)x/w);
            }
        }
        return out;
    }

    /** W022. Ordered density thresholds. Return the count of thresholds not exceeding each value. */
    static int[] densityBands(double[] values,double[] thresholds) {
        for(int i=0;i<thresholds.length;i++)
            need(!Double.isNaN(thresholds[i]) && (i==0||thresholds[i-1]<=thresholds[i]));
        int[] out=new int[values.length];
        for(int i=0;i<out.length;i++) {
            double v=values[i];
            need(!Double.isNaN(v));
            int lo=0,hi=thresholds.length;
            while(lo<hi) {
                int mid=(lo+hi)>>>1;
                if(thresholds[mid]<=v) lo=mid+1;
                else hi=mid;
            }
            out[i]=lo;
        }
        return out;
    }

    /** W023. Hermite interpolation for sorted query coordinates within a strictly increasing knot domain. */
    static double[] splineLine(double[] knots,double[] values,double[] slopes,double[] xs) {
        int n=knots.length;
        need(n>=2&&n==values.length&&n==slopes.length);
        for(int i=0;i<n;i++) need(Double.isFinite(knots[i])&&Double.isFinite(values[i])&&Double.isFinite(slopes[i])
                && (i==0 || knots[i]>knots[i-1] && Double.isFinite(knots[i]-knots[i-1])));
        double[] out=new double[xs.length];
        int k=0;
        for(int i=0;i<xs.length;i++) {
            double x=xs[i];
            need(x>=knots[0]&&x<=knots[n-1]&&(i==0||x>=xs[i-1]));
            while(k<n-2&&x>knots[k+1]) k++;
            if(x==knots[k] || x==knots[k+1]) {out[i]=values[x==knots[k]?k:k+1];continue;}
            double width=knots[k+1]-knots[k],t=(x-knots[k])/width,t2=t*t,t3=t2*t;
            out[i]=(2*t3-3*t2+1)*values[k]+(t3-2*t2+t)*width*slopes[k]
                    +(-2*t3+3*t2)*values[k+1]+(t3-t2)*width*slopes[k+1];
        }
        return out;
    }

    @FunctionalInterface public interface Octave { double sample(int layer, int position); }

    /** W024. Skip disabled octave samplers. Zero weights mean absent layers, never consume randomness. */
    static double[] sampleOctaves(int cells,double[] weights,Octave sampler) {
        need(cells>=0);
        double[] out=new double[cells];
        for(int i=0;i<weights.length;i++) {
            double weight=weights[i];
            need(Double.isFinite(weight));
            if(weight!=0) for(int j=0;j<cells;j++) out[j]+=weight*sampler.sample(i,j);
        }
        return out;
    }

    /** W025. Lower median of signed foundation heights via four radix selection passes. */
    static int foundationMedian(int[] heights) {
        need(heights.length>0);
        int[] bins=new int[256];
        int target=(heights.length-1)/2,known=0,mask=0;
        for(int shift=24;shift>=0;shift-=8) {
            Arrays.fill(bins,0);
            for(int y:heights) {
                int key=y^Integer.MIN_VALUE;
                if ((key&mask)==known) bins[(key>>>shift)&255]++;
            }
            int digit=0;
            while(target>=bins[digit]) target-=bins[digit++];
            known|=digit<<shift;
            mask|=255<<shift;
        }
        return known^Integer.MIN_VALUE;
    }

    /** W026. Maximum height for each consecutive placement span, in linear time. */
    static int[] ridgeMaxima(int[] heights,int width) {
        int n=heights.length;
        need(width>0&&width<=n);
        int[] suffix=new int[n],result=new int[n-width+1];
        for(int j=n-1;j>=0;j--)
            suffix[j]=j==n-1 || (j+1)%width==0 ? heights[j] : Math.max(suffix[j+1],heights[j]);
        int prefix=Integer.MIN_VALUE;
        for(int j=0;j<n;j++) {
            prefix=j%width==0 ? heights[j] : Math.max(prefix,heights[j]);
            if(j>=width-1)result[j-width+1]=Math.max(suffix[j-width+1],prefix);
        }
        return result;
    }

    /** W027. Find every solid-to-air transition in columns packed in low-to-high Y order. */
    static long[] exposedTops(long[] solid,boolean solidAbove) {
        long[] out=new long[solid.length];
        long carry=solidAbove?Long.MIN_VALUE:0;
        for(int i=solid.length-1;i>=0;i--) {
            out[i]=solid[i]&~((solid[i]>>>1)|carry);
            carry=solid[i]<<63;
        }
        return out;
    }

    /** W028. Separable 1,2,1 smoothing with clamped borders and one final floor division. */
    static int[] smoothHeights(int w,int h,int[] heights) {
        grid(w,h,heights.length);
        long[] tmp=new long[heights.length];
        int[] out=new int[tmp.length];
        for(int i=0;i<tmp.length;i++)
            tmp[i]=2L*heights[i]+heights[i%w==0?i:i-1]+heights[i%w==w-1?i:i+1];
        for(int i=0;i<tmp.length;i++)
            out[i]=(int)Math.floorDiv(2*tmp[i]+tmp[i<w?i:i-w]+tmp[i>=tmp.length-w?i:i+w],16L);
        return out;
    }

    /** W029. Exact squared distances to a matching biome. Empty fields return Long.MAX_VALUE. */
    static long[] biomeDistances(int w,int h,boolean[] matches) {
        grid(w,h,matches.length);
        long[] d=new long[matches.length],f=new long[h],start=new long[h];
        int[] site=new int[h];
        for(int z=0;z<h;z++) {
            long dx=Long.MAX_VALUE;
            for(int i=z*w;i<(z+1)*w;i++) {
                if(matches[i])dx=0;
                d[i]=dx==Long.MAX_VALUE?dx:dx*dx;
                if(dx!=Long.MAX_VALUE)dx++;
            }
            dx=Long.MAX_VALUE;
            for(int i=(z+1)*w-1;i>=z*w;i--) {
                if(matches[i])dx=0;
                if(dx!=Long.MAX_VALUE) { d[i]=Math.min(d[i],dx*dx); dx++; }
            }
        }
        for(int x=0;x<w;x++) {
            int last=-1;
            for(int q=0;q<h;q++) {
                long value=d[q*w+x];
                if(value==Long.MAX_VALUE) continue;
                f[q]=value+(long)q*q;
                long boundary=Long.MIN_VALUE;
                while(last>=0) {
                    int p=site[last];
                    boundary=1+Math.floorDiv(f[q]-f[p],2L*(q-p));
                    if(boundary>start[last]) break;
                    last--;
                }
                site[++last]=q;
                start[last]=last==0?Long.MIN_VALUE:boundary;
            }
            if(last<0) continue;
            int k=0;
            for(int z=0;z<h;z++) {
                while(k<last&&start[k+1]<=z)k++;
                int p=site[k];
                d[z*w+x]=f[p]+(long)z*z-2L*z*p;
            }
        }
        return d;
    }

    /** W030. Majority biome in each non-overlapping tile. Lowest ID breaks ties. */
    static int[] tileBiomes(int w,int h,int[] ids,int types,int tile) {
        grid(w,h,ids.length);
        need(types>0&&tile>0&&w%tile==0&&h%tile==0);
        int[] bins=new int[types], seen=new int[types], out=new int[(w/tile)*(h/tile)];
        int seq=0;
        for(int z=0;z<h;z+=tile) for(int x=0;x<w;x+=tile) {
            int best=-1,max=0;
            seq++;
            for(int b=z;b<z+tile;b++) for(int a=x;a<x+tile;a++) {
                int id=ids[a+b*w];
                index(id,types);
                if(seen[id]!=seq) {seen[id]=seq; bins[id]=0;}
                int freq=++bins[id];
                if(freq>max||freq==max&&id<best){max=freq;best=id;}
            }
            out[seq-1]=best;
        }
        return out;
    }

    public record Cell(int x,int z) {}
    @FunctionalInterface public interface CellOffset { Cell offset(int regionX, int regionZ); }

    /** W031. One query per overlapping placement region, in region-major order. At most 262,144 queries. */
    static Cell[] structureCandidates(Rect area,int spacing,CellOffset source) {
        need(spacing>0);
        if (area.x0==area.x1 || area.z0==area.z1) return new Cell[0];
        long columns=(long)Math.floorDiv(area.x1-1,spacing)-Math.floorDiv(area.x0,spacing)+1;
        long rows=(long)Math.floorDiv(area.z1-1,spacing)-Math.floorDiv(area.z0,spacing)+1;
        need(columns<=262_144 && rows<=262_144/columns);
        ArrayList<Cell> result=new ArrayList<>();
        for(int z=Math.floorDiv(area.z0,spacing);z<=Math.floorDiv(area.z1-1,spacing);z++)
            for(int x=Math.floorDiv(area.x0,spacing);x<=Math.floorDiv(area.x1-1,spacing);x++) {
                Cell delta=source.offset(x,z);
                index(delta.x,spacing);
                index(delta.z,spacing);
                long cx=(long)x*spacing+delta.x, cz=(long)z*spacing+delta.z;
                if(cx>=area.x0&&cx<area.x1&&cz>=area.z0&&cz<area.z1) result.add(new Cell((int)cx,(int)cz));
            }
        return result.toArray(Cell[]::new);
    }

    /** W032. Candidate IDs by name and opposite facing. Final joint and rotation rules still belong to the caller.
     * Up to 65,536 entries on either side and 1,048,576 matches in total. Reject larger joins before expansion. */
    static int[][] connectorCandidates(int[] targets,int[] facing,int[] names,int[] incoming) {
        need(targets.length==facing.length && names.length==incoming.length);
        need(targets.length<=65_536 && names.length<=65_536);
        Map<Long,List<Integer>> grouped=new HashMap<>();
        for(int i=0;i<names.length;i++) {
            index(incoming[i],6);
            grouped.computeIfAbsent(((long)names[i]<<3)+incoming[i],k->new ArrayList<>()).add(i);
        }
        long pairs=0;
        for(int i=0;i<targets.length;i++) {
            index(facing[i],6);
            var list=grouped.get(((long)targets[i]<<3)+(facing[i]^1));
            if(list!=null) {
                pairs+=list.size();
                need(pairs<=1_048_576);
            }
        }
        int[][] result=new int[targets.length][];
        for(int i=0;i<targets.length;i++) {
            var list=grouped.get(((long)targets[i]<<3)+(facing[i]^1));
            int[] ids=result[i]=new int[list==null?0:list.size()];
            for(int k=0;k<ids.length;k++)ids[k]=list.get(k);
        }
        return result;
    }

    /** W033. Rotate local XZ coordinate pairs about a pivot after optional X reflection. */
    static int[] orientTemplate(int[] xz, int px,int pz,int turns,boolean mirrorX) {
        need((xz.length&1)==0);
        int c=switch(turns&3) { case 0->1; case 2->-1; default->0; };
        int s=switch(turns&3) { case 1->1; case 3->-1; default->0; };
        int a=mirrorX?-c:c,b=mirrorX?-s:s;
        long ox=px-(long)a*px+(long)s*pz,oz=pz-(long)b*px-(long)c*pz;
        int[] out=new int[xz.length];
        for(int i=0;i<xz.length;i+=2) {
            out[i]=Math.toIntExact(ox+(long)a*xz[i]-(long)s*xz[i+1]);
            out[i+1]=Math.toIntExact(oz+(long)b*xz[i]+(long)c*xz[i+1]);
        }
        return out;
    }

    /** W034. Inclusive ellipsoid on integer lattice points, radii 1..512, using exact horizontal runs. */
    static BitSet carveMask(int w,int h,int depth,int cx,int cz,int cy,int rx,int rz,int ry) {
        int plane=size(w,h);
        size(plane,depth);
        need(rx>=1&&rx<=512&&rz>=1&&rz<=512&&ry>=1&&ry<=512);
        long xx=(long)rx*rx,zz=(long)rz*rz,yy=(long)ry*ry;
        BitSet out=new BitSet();
        for(int y=Math.clamp((long)cy-ry,0,depth); y<depth && y<=(long)cy+ry; y++) {
            long dy=(long)y-cy;
            for(int z=Math.clamp((long)cz-rz,0,h);z<h && z<=(long)cz+rz;z++) {
                long dz=(long)z-cz;
                long left=(yy-dy*dy)*zz-dz*dz*yy;
                if(left<0)continue;
                int extent=(int)Math.sqrt((left*xx)/(yy*zz));
                int first=Math.clamp((long)cx-extent,0,w),end=Math.clamp((long)cx+extent+1,0,w);
                if(first<end) out.set(y*plane+z*w+first,y*plane+z*w+end);
            }
        }
        return out;
    }

    public record Sphere(int x, int z, int y, int radius) {
        public Sphere { need(radius>=0 && radius<=1_000_000); }
    }
    /** W035. Eliminate strictly contained integer spheres before voxelization. Tangents are retained. */
    static BitSet visibleVeinSpheres(Sphere[] balls) {
        Integer[] order=new Integer[balls.length];
        for (int i=0;i<order.length;i++)order[i]=i;
        Arrays.sort(order,Comparator.<Integer>comparingInt(k->balls[k].radius).reversed());
        BitSet keep=new BitSet();
        for(int i:order) {
            Sphere a=balls[i];
            boolean hidden=false;
            for(int j=keep.nextSetBit(0);j>=0;j=keep.nextSetBit(j+1)) {
                Sphere b=balls[j];
                long r=b.radius-a.radius;
                long x=(long)a.x-b.x,z=(long)a.z-b.z,y=(long)a.y-b.y;
                if(Math.abs(x)>=r||Math.abs(z)>=r||Math.abs(y)>=r) continue;
                if(x*x+z*z+y*y<r*r) { hidden=true; break; }
            }
            if(!hidden)keep.set(i);
        }
        return keep;
    }

    /** W036. Build a detached solid-boundary box, using whole runs instead of classifying each voxel. */
    static int[] roomShell(int w,int h,int depth,int border,int inside) {
        int[] block=new int[size(size(w,h),depth)];
        for(int y=0;y<depth;y++) for(int z=0;z<h;z++) {
            int start=(y*h+z)*w;
            if(y==0||z==0||y==depth-1||z==h-1||w<=2) Arrays.fill(block,start,start+w,border);
            else {
                block[start]=block[start+w-1]=border;
                if(inside!=0) Arrays.fill(block,start+1,start+w-1,inside);
            }
        }
        return block;
    }

    /** W037. Add a compact odd square influence kernel only where it intersects the output grid. */
    static double[] structureInfluence(int w,int h,Cell[] centers,int side,double[] kernel) {
        grid(side,side,kernel.length);
        need((side&1)==1);
        double[] out=new double[size(w,h)];
        int r=side/2;
        for(Cell c:centers) {
            long x0=(long)c.x-r,z0=(long)c.z-r;
            int first=Math.clamp(x0,0,w),end=Math.clamp(x0+side,0,w);
            if (first==end) continue;
            for(int z=Math.clamp(z0,0,h);z<h&&z<z0+side;z++) {
                int at=(int)((z-z0)*side+(first-x0));
                for(int x=first;x<end;x++)out[z*w+x]+=kernel[at++];
            }
        }
        return out;
    }

    /** W038. Retain distinct symmetry representatives for square binary template footprints up to 8×8.
     * Bits 0..3 are quarter-turns, bits 4..7 reflect X first. Geometry only, not block state identity. */
    static int footprintSymmetries(int side,long occupied) {
        need(side>0&&side<=8);
        if(side<8)need((occupied>>>(side*side))==0);
        long[] masks=new long[8];
        for(long bits=occupied;bits!=0;bits&=bits-1) {
            int at=Long.numberOfTrailingZeros(bits);
            int x=at%side,z=at/side;
            for(int k=0;k<4;k++) {
                masks[k]|=1L<<(z*side+x);
                masks[4+((4-k)&3)]|=1L<<(z*side+side-1-x);
                int nextX=side-1-z;
                z=x;
                x=nextX;
            }
        }
        int retained=0;
        outer: for(int i=0;i<8;i++) {
            for(int j=0;j<i;j++)if(masks[i]==masks[j])continue outer;
            retained|=1<<i;
        }
        return retained;
    }

    public record HeightRange(long low, long high) {}

    /** W039. Feasible inclusive template offsets for per-anchor terrain bounds. Empty if infeasible. */
    static Optional<HeightRange> fittingOffsets(int[] localY,int[] lower,int[] upper) {
        need(localY.length>0 && localY.length==lower.length && lower.length==upper.length);
        long lo=Long.MIN_VALUE,hi=Long.MAX_VALUE;
        for(int i=0;i<lower.length;i++) {
            lo=Math.max(lo,(long)lower[i]-localY[i]);
            hi=Math.min(hi,(long)upper[i]-localY[i]);
            if (lo>hi)return Optional.empty();
        }
        return Optional.of(new HeightRange(lo,hi));
    }

    /** W040. Blend a sparse immutable seam into a line. Positions must be strictly increasing.
     * Exact samples win. Other values use inverse squared distance within radius, or fallback. */
    static double[] seamLine(int length,int[] positions,double[] heights,int radius,double fallback) {
        need(length>=0&&positions.length==heights.length&&radius>=0);
        for(int i=1;i<positions.length;i++)need(positions[i]>positions[i-1]);
        double[] out=new double[length];
        int first=0,last=0;
        for(int x=0;x<length;x++) {
            while(first<positions.length && positions[first]<(long)x-radius)first++;
            while(last<positions.length && positions[last]<=(long)x+radius)last++;
            double sum=0,weight=0;
            out[x]=fallback;
            for(int i=first;i<last;i++) {
                long d=(long)positions[i]-x;
                if(d==0) { out[x]=heights[i]; weight=0;break; }
                double factor=1.0/(d*d);
                sum+=heights[i]*factor;
                weight+=factor;
            }
            if(weight!=0)out[x]=sum/weight;
        }
        return out;
    }

    private static void nibble(int v) { need(v>=0 && v<=15); }

    /** W041. Exact terrain horizon mask for a map with axis-aligned sunlight of rational slope.
     * The source is at negative X. Equal projected heights block the ray. Map rendering only. */
    static BitSet sunlightMask(int w,int h,int[] heights,int rise,int run) {
        grid(w,h,heights.length);
        need(rise>=0&&run>0);
        BitSet lit=new BitSet();
        for(int z=0;z<h;z++) {
            long horizon=Long.MIN_VALUE;
            for(int x=0;x<w;x++) {
                int i=z*w+x;
                long projected=(long)heights[i]*run+(long)x*rise;
                if(projected>horizon) {
                    lit.set(i);
                    horizon=projected;
                }
            }
        }
        return lit;
    }

    /** W042. Direct downward light only, before lateral spreading. Opaque tails need no visits. */
    static byte[] skyColumns(int columns,int depth,byte[] absorption) {
        grid(columns,depth,absorption.length);
        byte[] out=new byte[absorption.length];
        for(int x=0;x<columns;x++) {
            int light=15;
            for(int i=(depth-1)*columns+x;i>=0&&light>0;i-=columns) {
                nibble(absorption[i]);
                light=Math.max(0,light-Math.max(light==15?0:1,absorption[i]));
                out[i]=(byte)light;
            }
        }
        return out;
    }

    /** W043. Combine two packed light planes by parallel unsigned nibble max after sky darkening. */
    static byte[] brightness(byte[] blocks,byte[] sky,int dark) {
        nibble(dark);
        need(blocks.length==sky.length);
        byte[] out=new byte[sky.length];
        for(int i=0;i<out.length;i++) {
            int a=blocks[i]&255,b=sky[i]&255;
            int low=Math.max(a&15,(b&15)-dark),high=Math.max(a>>>4,(b>>>4)-dark);
            out[i]=(byte)(low|(high<<4));
        }
        return out;
    }

    /** W044. Scan touching faces only, marking cells that could increase across the join.
     * Scalar entry costs only. Does not decide decreases or actual shape occlusion. */
    static BitSet lightSeams(byte[] first,byte[] second,byte[] enterFirst,byte[] enterSecond) {
        int n=first.length;
        need(n==second.length && n==enterFirst.length&&n==enterSecond.length);
        BitSet out=new BitSet();
        for(int i=0;i<n;i++) {
            nibble(first[i]);nibble(second[i]);nibble(enterFirst[i]);nibble(enterSecond[i]);
            int difference=first[i]-second[i];
            if(difference>enterSecond[i]||-difference>enterFirst[i])out.set(i);
        }
        return out;
    }

    /** W045. Capture changed nibble indices only. Binary mismatches skip unchanged prefixes and tails. */
    static BitSet changedLights(byte[] before,byte[] after) {
        need(before.length==after.length&&before.length<=Integer.MAX_VALUE/2);
        int n=before.length,start=0;
        BitSet changes=new BitSet();
        while(start<n) {
            int delta=Arrays.mismatch(before,start,n,after,start,n);
            if(delta<0)break;
            int i=start+delta;
            int xor=(before[i]^after[i])&255;
            if((xor&15)!=0)changes.set(2*i);
            if(xor>=16)changes.set(2*i+1);
            start=i+1;
        }
        return changes;
    }

    /** W046. Merge active rain and thunder intervals and answer overlap durations by prefix area. */
    static long[] stormExposure(Span[] events,Span[] queries) {
        Span[] sorted=events.clone();
        Arrays.sort(sorted,Comparator.comparingInt(Span::start));
        int n=0;
        for(Span s:sorted) {
            if(n==0 || sorted[n-1].end<s.start) sorted[n++]=s;
            else if(s.end>sorted[n-1].end)sorted[n-1]=new Span(sorted[n-1].start,s.end);
        }
        long[] prefix=new long[n+1],out=new long[queries.length];
        for(int i=0;i<n;i++)prefix[i+1]=prefix[i]+(sorted[i].end-sorted[i].start);
        for(int i=0;i<queries.length;i++) {
            Span q=queries[i];
            out[i]=exposure(q.end,sorted,prefix)-exposure(q.start,sorted,prefix);
        }
        return out;
    }
    private static long exposure(int tick,Span[] events,long[] prefix) {
        int low=0,high=prefix.length-1;
        while(low<high) {
            int mid=(low+high)>>>1;
            if(events[mid].end<=tick)low=mid+1;
            else high=mid;
        }
        return prefix[low]+(low==prefix.length-1?0:Math.max(0,tick-events[low].start));
    }

    /** W047. Batch exposure tests against a stable precipitation height map.
     * Opaque Y masks are indexed by column. A zero mask means no roof. */
    static BitSet uncoveredSamples(long[] opaque,int[] columns,int[] y) {
        need(columns.length==y.length);
        BitSet out=new BitSet();
        int[] cutoffs=new int[opaque.length];
        for(int i=0;i<columns.length;i++) {
            int c=columns[i];
            index(c,opaque.length);
            index(y[i],64);
            if(cutoffs[c]==0)cutoffs[c]=65-Long.numberOfLeadingZeros(opaque[c]);
            if(y[i]>=cutoffs[c]-1)out.set(i);
        }
        return out;
    }

    /** W048. Evaluate deterministic weather states over a complete season with a repeating period.
     * Returns the total number of active ticks in the query, not a new weather schedule. */
    static long[] periodicTicks(boolean[] pattern,long[] begins,long[] lengths) {
        int n=pattern.length;
        need(n>0 && begins.length==lengths.length);
        int[] partial=new int[inc(n)];
        for(int i=0;i<n;i++)partial[i+1]=partial[i]+(pattern[i]?1:0);
        long[] out=new long[begins.length];
        for(int i=0;i<out.length;i++) {
            need(lengths[i]>=0);
            int start=Math.floorMod(begins[i],n),rest=(int)(lengths[i]%n),first=Math.min(rest,n-start);
            out[i]=(lengths[i]/n)*partial[n]+(partial[start+first]-partial[start])+partial[rest-first];
        }
        return out;
    }

    /** W049. Compose a common snow/melt history into one clamped shift over many sample columns.
     * Detached uniform-delta previews only. No simulation of eventful snow placement. */
    static int[] snowHistory(int[] initial,int[] changes,int maximum) {
        need(maximum>=0);
        long shift=0;
        int minimum=0,limit=maximum;
        for(int delta:changes) {
            minimum=Math.clamp((long)minimum+delta,0,maximum);
            limit=Math.clamp((long)limit+delta,0,maximum);
            shift+=delta;
        }
        int[] result=new int[initial.length];
        for(int i=0;i<result.length;i++) {
            need(initial[i]>=0&&initial[i]<=maximum);
            result[i]=Math.clamp(initial[i]+shift,minimum,limit);
        }
        return result;
    }

    public record Segment(double ax,double az,double bx,double bz) {}

    /** W050. Clip map paths to a closed border in parameter space. Returns visible segments in order. */
    static Segment[] borderPaths(Segment[] paths,double minX,double minZ,double maxX,double maxZ) {
        need(Double.isFinite(minX)&&Double.isFinite(maxX)&&Double.isFinite(minZ)&&Double.isFinite(maxZ)
                &&minX<=maxX&&minZ<=maxZ);
        List<Segment> result=new ArrayList<>();
        for(Segment s:paths) {
            double dx=s.bx-s.ax,dz=s.bz-s.az;
            need(Double.isFinite(dx)&&Double.isFinite(dz));
            if(Math.min(s.ax,s.bx)>maxX || Math.max(s.ax,s.bx)<minX ||
                Math.min(s.az,s.bz)>maxZ || Math.max(s.az,s.bz)<minZ)continue;
            double lo=0,hi=1;
            if(dx!=0) {
                double a=(minX-s.ax)/dx,b=(maxX-s.ax)/dx;
                lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));
            }
            if(dz!=0) {
                double a=(minZ-s.az)/dz,b=(maxZ-s.az)/dz;
                lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));
            }
            if(lo<=hi) result.add(new Segment(
                    Math.clamp(lo==0?s.ax:s.ax+lo*dx,minX,maxX),Math.clamp(lo==0?s.az:s.az+lo*dz,minZ,maxZ),
                    Math.clamp(hi==1?s.bx:s.ax+hi*dx,minX,maxX),Math.clamp(hi==1?s.bz:s.az+hi*dz,minZ,maxZ)));
        }
        return result.toArray(Segment[]::new);
    }
}
