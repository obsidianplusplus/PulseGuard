package io.pulseguard.lab;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntSupplier;
import static io.pulseguard.lab.WorldKernels.*;

/**
 * Standalone snapshot experiment, not a Paper workload. Compile with WorldKernels.java.
 * Each operation includes output allocation and a full array hash. Inputs are built once.
 * Compare multiple independent JVMs. No result is a speed requirement.
 */
public final class WorldBench {
    private static final int WARM=6, SAMPLES=11;
    private static final long SEED=750001L;
    private static volatile int sink;

    private static long time(IntSupplier operation,int repetitions) {
        int hash=1;
        long start=System.nanoTime();
        for(int i=0;i<repetitions;i++)hash=31*hash+operation.getAsInt();
        long elapsed=System.nanoTime()-start;
        sink=hash;
        return elapsed;
    }

    private static void measure(String label,int repetitions,IntSupplier baseline,IntSupplier kernel) {
        long[] original=new long[SAMPLES],improved=new long[SAMPLES];
        for(int round=-WARM;round<SAMPLES;round++) {
            boolean swap=(round&1)!=0;
            long a=time(swap?kernel:baseline,repetitions);
            int expected=sink;
            long b=time(swap?baseline:kernel,repetitions);
            if(expected!=sink)throw new AssertionError("Batch mismatch in "+label);
            if(round>=0) {
                original[round]=swap?b:a;
                improved[round]=swap?a:b;
            }
        }
        System.out.println(label+" repetitions="+repetitions+" checksum="+sink);
        System.out.println("baseline batch ns "+Arrays.toString(original));
        System.out.println("kernel   batch ns "+Arrays.toString(improved));
        Arrays.sort(original);
        Arrays.sort(improved);
        System.out.printf(Locale.ROOT,"median ns/op baseline=%.1f kernel=%.1f%n",
                original[SAMPLES/2]/(double)repetitions, improved[SAMPLES/2]/(double)repetitions);
    }

    private static int[] coverage(int w,int h,Rect[] requests) {
        int[] counts=new int[w*h];
        for(Rect r:requests) {
            for(int z=r.z0();z<r.z1();z++)
                for(int j=z*w+r.x0(),end=z*w+r.x1();j<end;j++)counts[j]++;
        }
        return counts;
    }

    private static void coverageCase(Random random,int n) {
        int side=192;
        Rect[] requests=new Rect[n];
        long area=0;
        for(int i=0;i<n;i++) {
            int x=random.nextInt(side),z=random.nextInt(side),radius=16+random.nextInt(17);
            requests[i]=new Rect(Math.max(0,x-radius),Math.max(0,z-radius),
                    Math.min(side,x+radius+1),Math.min(side,z+radius+1));
            Rect r=requests[i];
            area+=(long)(r.x1()-r.x0())*(r.z1()-r.z0());
        }
        int[] base=coverage(side,side,requests),result=requestCoverage(side,side,requests);
        if(!Arrays.equals(base,result))throw new AssertionError("W001 coverage");
        measure("W001 192x192 chunks requests="+n+" covered cells including overlaps="+area,32,
                ()->Arrays.hashCode(coverage(side,side,requests)),
                ()->Arrays.hashCode(requestCoverage(side,side,requests)));
    }

    private static int[] keepWrites(int[] positions) {
        var last=new LinkedHashMap<Integer,Integer>();
        for(int i=0;i<positions.length;i++)last.putLast(positions[i],i);
        int[] result=new int[last.size()];
        int next=0;
        for(int i:last.values())result[next++]=i;
        return result;
    }

    private static void editsCase(Random random) {
        int[] edits=random.ints(16384,0,4096).toArray();
        int[] base=keepWrites(edits),result=survivingEdits(edits,4096);
        if(!Arrays.equals(base,result))throw new AssertionError("W012 edit order");
        measure("W012 silent snapshot edits=16384 cells=4096 surviving="+result.length,12,
                ()->Arrays.hashCode(keepWrites(edits)),
                ()->Arrays.hashCode(survivingEdits(edits,4096)));
    }

    private static long[] distances(int w,int h,int[] xs,int[] zs) {
        long[] out=new long[w*h];
        for(int z=0;z<h;z++)for(int x=0;x<w;x++) {
            long best=Long.MAX_VALUE;
            for(int k=0;k<xs.length;k++) {
                long dx=x-xs[k],dz=z-zs[k];
                best=Math.min(best,dx*dx+dz*dz);
            }
            out[z*w+x]=best;
        }
        return out;
    }

    private static void distanceCase(Random random) {
        int side=96,target=128;
        boolean[] sites=new boolean[side*side];
        int[] xs=new int[target],zs=new int[target];
        for(int i=0;i<target;) {
            int pos=random.nextInt(sites.length);
            if(sites[pos])continue;
            sites[pos]=true;
            xs[i]=pos%side;
            zs[i++]=pos/side;
        }
        long[] base=distances(side,side,xs,zs),result=biomeDistances(side,side,sites);
        if(!Arrays.equals(base,result))throw new AssertionError("W029 nearest squared distance");
        measure("W029 96x96 samples known matches=128 (baseline uses pre-indexed coordinates)",8,
                ()->Arrays.hashCode(distances(side,side,xs,zs)),
                ()->Arrays.hashCode(biomeDistances(side,side,sites)));
    }

    public static void main(String[] args) {
        System.out.println("Detached snapshots only. No server, world I/O, TPS or MSPT measurements.");
        System.out.println("Java="+System.getProperty("java.version")+" maxHeap="+Runtime.getRuntime().maxMemory()
                +" seed="+SEED+" warmup pairs="+WARM+" measured pairs="+SAMPLES);
        System.out.println("Alternating order, median batch time divided by repetitions. Includes allocation and array hashes.");
        System.out.println("One-time input setup excluded. Full arrays checked before timing. No pass/fail timing threshold.");
        Random random=new Random(SEED);
        coverageCase(random,4);
        coverageCase(random,512);
        editsCase(random);
        distanceCase(random);
    }
}
