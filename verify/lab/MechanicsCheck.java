package io.pulseguard.lab;

import java.util.*;
import java.util.stream.*;
import static io.pulseguard.lab.MechanicsKernels.*;

public final class MechanicsCheck {
    private static int checks;
    private static void ok(boolean v) { checks++; if (!v) throw new AssertionError("case " + checks); }
    private static void eq(int[] a, int... b) {
        if (!Arrays.equals(a,b)) throw new AssertionError(Arrays.toString(a) + " vs " + Arrays.toString(b));
        checks++;
    }
    private static void rejects(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException | ArithmeticException expected) { checks++; return; }
        throw new AssertionError("was not rejected");
    }
    private static boolean bit(long m,int i) {return i>=0 && i<64 && (m & (1L<<i))!=0;}
    private static boolean assign(int i, int total, int[] counts, long[] masks) {
        if (i == total) return true;
        for (int id=0; id<counts.length; id++) {
            if (counts[id] == 0 || !bit(masks[i % masks.length], id)) continue;
            counts[id]--;
            boolean found = assign(i+1,total,counts,masks);
            counts[id]++;
            if (found) return true;
        }
        return false;
    }
    private static void stores(Random r) {
        long a=r.nextLong(), b=r.nextLong();
        long[] allow = r.longs(4).toArray();
        int[] ids=r.ints(20,-1,4).toArray();
        int first=-1;
        outer: for(int i=0;i<ids.length;i++) if (bit(a,i) && ids[i]!=-1)
            for(int j=0;j<64;j++) if (bit(b,j) && bit(allow[ids[i]],j)) { first=64*i+j; break outer; }
        ok(ContractCheck.forCase("M001").firstTransfer(ids,a,b,allow)==first);
        int[] space=r.ints(20,0,16).toArray();
        int offer=r.nextInt(100);
        Insertion move=ContractCheck.forCase("M002").planInsertion(ids,space,1,offer);
        int[] expected=new int[ids.length];
        for(int k=0;k<offer;k++) {
            int target=-1;
            for(int i=0;i<ids.length;i++) if(expected[i]<space[i]) {
                if(ids[i]==1){target=i;break;}
                if(ids[i]==-1 && target<0)target=i;
            }
            if(target<0)break;
            expected[target]++;
        }
        eq(move.increments(),expected);
        ok(IntStream.of(expected).sum()+move.leftover()==offer);
        int[] need=r.ints(4,0,20).toArray(), take=new int[20];
        boolean available=true;
        for(int k=0;k<4;k++){
            int n=need[k];
            for(int j=0;j<20;j++) if(ids[j]==k){take[j]=Math.min(n,space[j]);n-=take[j];}
            available &= n==0;
        }
        ok(Arrays.equals(ContractCheck.forCase("M003").bulkWithdrawal(ids,space,need),available?take:null));
        int[] capacities=r.ints(20,16,65).toArray();
        float[] ref=new float[21];
        for(int i=0;i<20;i++)ref[i+1]=ref[i]+(float)space[i]/capacities[i];
        int dirty=r.nextInt(21);
        float[] stale=ref.clone(); Arrays.fill(stale,dirty+1,21,0);
        ok(Arrays.equals(ref,ContractCheck.forCase("M004").repairFullness(stale,dirty,space,capacities)));
        long[] rev=r.longs(32,0,3).toArray();
        boolean[] feasible=ContractCheck.forCase("M005").feasibilityRuns(rev,i->rev[i]==1);
        for(int i=0;i<rev.length;i++)ok(feasible[i]==(rev[i]==1));
        long selection=b & ((1L<<20)-1);
        int[] changes=ContractCheck.forCase("M006").dragShares(selection,space,offer);int paid=0;
        for(int i=0;i<20;i++)if(bit(selection,i)&&space[i]>0 && Long.bitCount(selection)<=offer) {
            ok(changes[paid++]==i);
            ok(changes[paid++]==Math.min(space[i],offer/Long.bitCount(selection)));
        }
        ok(paid==changes.length);
        long[] tiers={a,b,~(a|b)};
        int[] slots=ContractCheck.forCase("M007").crafterSlots(tiers,allow);
        for(int k=0;k<allow.length;k++){
            int best=-1,rank=4;
            for(int j=0;j<64;j++) if(bit(allow[k],j)) {
                int priority=bit(a,j)?0:bit(b,j)?1:2;
                if(priority<rank){rank=priority;best=j;}
            }
            ok(slots[k]==best);
        }
        BitSet present=BitSet.valueOf(new long[]{a});
        long[] result=ContractCheck.forCase("M008").recipeCandidates(new long[]{b},new long[][]{{allow[0]},{allow[1]},{allow[2]},{allow[3]}},present);
        for(int i=0;i<64;i++){
            boolean matches=bit(b,i);
            for(int j=0;j<4;j++)if(bit(allow[j],i) && !present.get(j))matches=false;
            ok(bit(result[0],i)==matches);
        }
        ok(ContractCheck.forCase("M009").shapedMatch(new int[]{-1,-1,-1,-1,1,3,-1,2,-1},3,new long[]{8,2,0,4},2,true));
        ok(!ContractCheck.forCase("M009").shapedMatch(new int[]{1,2},2,new long[]{4,2},2,false));
        long[] choices=r.longs(3,1,8).toArray();
        int[] stock=r.ints(3,0,4).toArray();
        int batches=0;
        while(batches<3 && assign(0,3*(batches+1),stock,choices))batches++;
        ok(ContractCheck.forCase("M010").craftLimit(choices,stock,3)==batches);
        int progress=r.nextInt(12), ticks=r.nextInt(200), fuel=r.nextInt(200), room=r.nextInt(12);
        Smelt window=ContractCheck.forCase("M011").smeltWindow(12,progress,fuel,10,room,ticks);
        int steps=0,finished=0;
        while(steps<ticks && fuel>0 && finished<Math.min(10,room)){
            steps++;fuel--;if(++progress==12){progress=0;finished++;}
        }
        ok(window.equals(new Smelt(finished,progress,fuel,steps)));
        int demand=r.nextInt(60), price=Integer.MAX_VALUE;
        int[] values=r.ints(3,1,20).toArray();
        for(int i=0;i<=stock[0];i++)for(int j=0;j<=stock[1];j++)for(int k=0;k<=stock[2];k++){
            int sum=values[0]*i+values[1]*j+values[2]*k;
            if(sum>=demand)price=Math.min(price,sum);
        }
        ok(ContractCheck.forCase("M012").fuelCost(values,stock,demand)==(price==Integer.MAX_VALUE?-1:price));
        eq(ContractCheck.forCase("M013").brewBatch(new int[]{0,1,2,2,-1},new int[][]{{1,2,-1},{0,0,1}}),0,1,1,1,-1);
        eq(ContractCheck.forCase("M014").stonecutOrder(space,16),IntStream.range(0,20).boxed().sorted(Comparator.comparingInt(i->space[i])).mapToInt(i->i).toArray());
        ok(Arrays.equals(ContractCheck.forCase("M015").materialCost(new int[]{1,2,2,3},new int[][]{{},{},{0,1},{1,2}},
                new int[][]{{},{},{4,2},{1,3}}),new long[]{45,27,0,0}));
    }

    private static void signals(Random r) {
        int n=20;
        int[][] edges=new int[n][];
        int[] weights=r.ints(n,0,16).toArray();
        for(int i=0;i<n;i++)edges[i]=r.ints(3,0,n).toArray();
        int[] ref=weights.clone();
        for(int k=0;k<16;k++)for(int i=0;i<n;i++)for(int j:edges[i])ref[j]=Math.max(ref[j],ref[i]-1);
        eq(ContractCheck.forCase("M016").dustLevels(edges,weights),ref);
        boolean[][] reach=new boolean[n][n];
        for(int i=0;i<n;i++){ reach[i][i]=true; for(int j:edges[i])reach[i][j]=true; }
        for(int k=0;k<n;k++)for(int i=0;i<n;i++)for(int j=0;j<n;j++)reach[i][j]|=reach[i][k]&&reach[k][j];
        int[] comp=ContractCheck.forCase("M017").feedbackGroups(edges);
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)ok((comp[i]==comp[j])==(reach[i][j]&&reach[j][i]));
        long[] times=r.longs(n,0,100).sorted().toArray();
        long[] ends=Arrays.stream(times).map(x->x+1+r.nextInt(10)).toArray();
        long[] intervals=ContractCheck.forCase("M018").unionPulses(times,ends);
        for(int t=0;t<112;t++){
            boolean on=false;int count=0;
            for(int i=0;i<n;i++)if(t>=times[i] && t<ends[i])on=true;
            for(int i=0;i<intervals.length;i+=2)if(t>=intervals[i] && t<intervals[i+1])count++;
            ok((on?1:0)==count);
        }
        int first=-1;
        for(int i=0;i<n;i++) {
            int count=0;
            for(int j=0;j<=i;j++)if(weights[i]==weights[j] && times[i]-times[j]<=30)count++;
            if(count>=3){first=i;break;}
        }
        ok(ContractCheck.forCase("M019").burnoutIndex(times,weights,30,3)==first);
        int pivot=r.nextInt(n), tail=r.nextInt(n-pivot+1);
        int[] rotated=ContractCheck.forCase("M020").reorderPush(weights,pivot,tail);
        for(int i=0;i<n;i++)ok(rotated[i]==weights[i<pivot?i:i<pivot+tail?i-pivot+n-tail:i-tail]);
        long[] attached=new long[n];long reached=1;
        for(int i=0;i<n;i++) for(int v:edges[i])attached[i]|=1L<<v;
        for(int round=0;round<n;round++)for(int i=0;i<n;i++)if(bit(reached,i))reached|=attached[i];
        ok(ContractCheck.forCase("M021").stickyClosure(1,attached,0,20)==reached);
        ok(ContractCheck.forCase("M021").stickyClosure(1,attached,1,20)==-1);
        eq(ContractCheck.forCase("M022").mergeTicks(new long[][]{{1,3,3,8},{1,2,4},{},{3}}),0,1,1,0,0,3,1,0);
        boolean[] subtract=new boolean[n];int[] locked=new int[n];
        for(int i=0;i<n;i++){subtract[i]=r.nextBoolean();locked[i]=r.nextInt(30)==0?r.nextInt(16):-1;}
        int[] table=ContractCheck.forCase("M023").comparatorTable(weights,subtract,locked);
        for(int k=0;k<16;k++) {
            int value=k;
            for(int j=0;j<n;j++) value=locked[j]>=0?locked[j]:value<weights[j]?0:subtract[j]?value-weights[j]:value;
            ok(table[k]==value);
        }
        int[] others=ContractCheck.forCase("M024").otherPower(weights);
        for(int i=0;i<n;i++){
            int high=0;
            for(int j=0;j<n;j++)if(j!=i)high=Math.max(high,weights[j]);
            ok(others[i]==high);
        }
        int[] dp=new int[n];
        for(int i=0;i<n;i++) {
            dp[i]=weights[i];
            for(int j=0;j<i;j++)if(times[i]-times[j]>=15)dp[i]=Math.max(dp[i],dp[j]+weights[i]);
        }
        ok(ContractCheck.forCase("M025").sensorCapacity(times,weights,15)==IntStream.of(dp).max().orElseThrow());
        long[][] levels={r.longs(8).map(x->x|r.nextLong()).toArray(),r.longs(8).map(x->x|r.nextLong()).toArray()};
        long[] centers=ContractCheck.forCase("M026").beaconCenters(levels,10);
        for(int z=0;z<8;z++)for(int x=0;x<10;x++){
            boolean full=x>=2 && x<8 && z>=2 && z<6;
            for(int d=1;d<=2 && full;d++)for(int j=z-d;j<=z+d;j++)
                for(int i=x-d;i<=x+d;i++)full&=bit(levels[d-1][j],i);
            ok(bit(centers[z],x)==full);
        }
        long hooks=r.nextLong(), wire=r.nextLong() & ~hooks;
        long linked=ContractCheck.forCase("M027").linkedHooks(hooks,wire,12);
        for(int i=0;i<64;i++){
            int j=i+1; while(bit(wire,j))j++;
            ok(bit(linked,i)==(bit(hooks,i)&&j-i>=2&&j-i<=12&&bit(hooks,j)));
        }
        eq(ContractCheck.forCase("M028").earliestUpdates(new long[]{1,3,1,3,1},new long[]{8,2,4,2,4},new int[]{0,1,4,2,2}),4,1);
        Map<Integer,Integer> seen=new HashMap<>(); int p=0;
        while(!seen.containsKey(p)){seen.put(p,seen.size());p=weights[p];}
        eq(ContractCheck.forCase("M029").railCircuit(weights,0),p,seen.size()-seen.get(p));
        int cap=r.nextInt(1,1000);
        int[] bounds=ContractCheck.forCase("M030").plateThresholds(cap);
        for(int i=0;i<=cap;i++) {
            int level=0;
            while(level<15 && bounds[level+1]<=i)level++;
            ok(level==(i*15+cap-1)/cap);
        }
    }

    private static boolean inside(Box a,int x,int y,int z) {
        return a.x0()<=x&&x<a.x1()&&a.y0()<=y&&y<a.y1()&&a.z0()<=z&&z<a.z1();
    }
    private static void shapes(Random r) {
        Box[] boxes=new Box[12];
        for(int i=0;i<boxes.length;i++) {
            int x=r.nextInt(8)-4,y=r.nextInt(4),z=r.nextInt(8)-4;
            boxes[i]=new Box(x,y,z,x+1+r.nextInt(3),y+1+r.nextInt(3),z+1+r.nextInt(3));
        }
        Set<Long> pairs=new HashSet<>();
        ContractCheck.forCase("M031").boxPairs(boxes,k->ok(pairs.add(k)));
        for(int i=0;i<boxes.length;i++)for(int j=i+1;j<boxes.length;j++){
            Box a=boxes[i], b=boxes[j];
            boolean hit=Math.min(a.x1(),b.x1())>Math.max(a.x0(),b.x0())
                && Math.min(a.y1(),b.y1())>Math.max(a.y0(),b.y0())
                && Math.min(a.z1(),b.z1())>Math.max(a.z0(),b.z0());
            ok(hit==pairs.contains(((long)i<<32)|j));
        }
        long[] rows=r.longs(8).toArray();
        rows[0]=-1; rows[1]=Long.MIN_VALUE;
        long[] out=new long[8];
        for(Box a:ContractCheck.forCase("M032").meshLayer(rows)) for(int z=a.z0();z<a.z1();z++)for(int x=a.x0();x<a.x1();x++){
            ok(!bit(out[z],x));out[z]|=1L<<x;
        }
        ok(Arrays.equals(rows,out));
        ok(ContractCheck.forCase("M033").uncoveredSpan(new int[]{1,4,5,7},new int[]{3,6,9,10},11)==4);
        boolean[] obstacle=new boolean[64];
        for(int i=0;i<64;i++)obstacle[i]=r.nextInt(6)==0;
        int a=r.nextInt(64), b=r.nextInt(64), expected=-1;
        for(int i=0;i<=1000;i++) {
            double t=i/1000.0;
            double x=a%8+0.5+(b%8-a%8)*t,z=a/8+0.5+(b/8-a/8)*t;
            if(x==Math.floor(x)||z==Math.floor(z))continue;
            int c=(int)x+8*(int)z;
            if(obstacle[c]){expected=c;break;}
        }
        ok(ContractCheck.forCase("M034").voxelRay(obstacle,8,a,b)==expected);
        int[] planes=r.ints(20,-50,50).sorted().toArray();
        int[] pos=r.ints(30,-60,60).toArray();
        int[] clipped=ContractCheck.forCase("M035").clipLanes(planes,pos,16);
        for(int i=0;i<pos.length;i++){
            int nearest=16;
            for(int v:planes)if(v>=pos[i])nearest=Math.min(nearest,v-pos[i]);
            ok(clipped[i]==nearest);
        }
        Box base=new Box(0,0,0,2,2,2);
        ok(ContractCheck.forCase("M036").contactTime(base,new Box(3,0,0,4,2,2),4,0,0)==0.25);
        ok(ContractCheck.forCase("M036").contactTime(base,new Box(-3,4,0,-2,6,1),-4,0,0)==Double.POSITIVE_INFINITY);
        int[] low=r.ints(8,-5,20).sorted().toArray(), high=Arrays.stream(low).map(i->i+1+r.nextInt(5)).toArray();
        int step=-1;
        outer:for(int i=0;i<=12;i++){
            for(int j=0;j<low.length;j++) if(i<high[j]&&i+2>low[j])continue outer;
            step=i;break;
        }
        ok(ContractCheck.forCase("M037").stepHeight(high,low,2,12)==step);
        List<Box> parts=ContractCheck.forCase("M038").subtractBox(boxes[0],boxes[1]);
        int area=0;
        for(int x=-4;x<7;x++)for(int z=-4;z<7;z++){
            for(Box box:boxes)if(inside(box,x,box.y0(),z)){area++;break;}
            for(int y=0;y<7;y++){
                int touches=0;
                for(Box c:parts)if(inside(c,x,y,z))touches++;
                ok(touches==(inside(boxes[0],x,y,z)&&!inside(boxes[1],x,y,z)?1:0));
            }
        }
        ok(ContractCheck.forCase("M039").shadowArea(boxes)==area);
        int[] limits=r.ints(8,0,65).toArray(), top=ContractCheck.forCase("M040").landings(rows,limits);
        for(int i=0;i<8;i++){
            int h=limits[i];while(h>0&&!bit(rows[i],h-1))h--;
            ok(top[i]==h);
        }
    }
    private static void blocks(Random r) {
        eq(ContractCheck.forCase("M041").slopeDistance(new int[][]{{1,2},{3},{4},{},{5},{}},new int[]{0},2),0,1,1,2,2,-1);
        long[] sources=r.longs(8).toArray(), support=r.longs(8).toArray();
        long[] pairs=ContractCheck.forCase("M042").sourcePairs(sources,support), crowded=ContractCheck.forCase("M049").crowdedCrops(sources);
        for(int z=0;z<8;z++)for(int x=0;x<64;x++){
            int horizontal=0, vertical=0, diag=0;
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                if(z+dz<0 || z+dz>=8 || !bit(sources[z+dz],x+dx))continue;
                if(dx!=0&&dz!=0)diag++;
                else if(dx!=0)horizontal++;
                else if(dz!=0)vertical++;
            }
            ok(bit(pairs[z],x)==(horizontal+vertical>=2 && bit(support[z],x)));
            ok(bit(crowded[z],x)==(bit(sources[z],x)&&(diag!=0||horizontal*vertical!=0)));
        }
        int[] heights=r.ints(64,0,16).toArray(), spill=heights.clone();
        for(int i=0;i<64;i++)if(i%8>0&&i%8<7&&i/8>0&&i/8<7)spill[i]=15;
        for(int k=0;k<64;k++)for(int i=9;i<55;i++)if(i%8>0&&i%8<7)
            spill[i]=Math.max(heights[i],Math.min(Math.min(spill[i-1],spill[i+1]),Math.min(spill[i-8],spill[i+8])));
        eq(ContractCheck.forCase("M043").spillLevels(heights,8),spill);
        int start=r.nextInt(64), depth=r.nextInt(12);
        long wet=r.nextLong(), front=1L<<start;
        boolean[] water=new boolean[64];
        for(int i=0;i<64;i++)water[i]=bit(wet,i);
        for(int d=0;d<depth;d++) {
            long next=front;
            for(int i=0;i<64;i++)if(water[i]&&
                    (bit(front,i-8)||bit(front,i+8)||i%8>0&&bit(front,i-1)||i%8<7&&bit(front,i+1)))next|=1L<<i;
            front=next;
        }
        ok(ContractCheck.forCase("M044").spongeReach(wet,8,8,start,depth)==(front&~(1L<<start)));
        long[] grad=ContractCheck.forCase("M045").flowGradients(heights,8);
        int radius=r.nextInt(5);
        boolean[] ready=ContractCheck.forCase("M046").irrigated(water,8,radius);
        for(int i=0;i<64;i++){
            int x=i%8,z=i/8;
            ok(grad[i*2]==heights[x>0?i-1:i]-heights[x<7?i+1:i]);
            ok(grad[i*2+1]==heights[z>0?i-8:i]-heights[z<7?i+8:i]);
            boolean found=false;
            for(int j=0;j<64;j++)if(water[j]&&Math.abs(x-j%8)<=radius&&Math.abs(z-j/8)<=radius)found=true;
            ok(ready[i]==found);
        }
        int[] lengths=ContractCheck.forCase("M047").dripLengths(support,sources);
        for(int i=0;i<8;i++){
            int best=0;
            for(int j=0;j<64;j++)if(bit(support[i],j)){
                int n=0;while(bit(sources[i],j+n))n++;
                best=Math.max(best,n);
            }
            ok(lengths[i]==best);
        }
        int[] parent=IntStream.range(0,40).map(i->r.nextInt(i+1)-1).toArray();
        int[] order=ContractCheck.forCase("M048").detachOrder(parent);boolean[] gone=new boolean[40];
        for(int child:order) {
            ok(!gone[child]&&(parent[child]<0||!gone[parent[child]]));gone[child]=true;
        }
        long[] arrivals={1,1,4,16,17}, first={0,4};
        ok(Arrays.equals(ContractCheck.forCase("M050").pipelineReady(arrivals,new int[]{2,4},first),new long[]{5,9,13,18,22}));
    }
    public static void main(String[] args) {
        Random r=new Random(87654321);
        for(int k=0;k<240;k++){stores(r);signals(r);shapes(r);blocks(r);}
        rejects(()->ContractCheck.forCase("M048").detachOrder(new int[]{1,0}));
        rejects(()->ContractCheck.forCase("M050").pipelineReady(new long[]{Long.MAX_VALUE},new int[]{1},new long[]{0}));
        rejects(()->ContractCheck.forCase("M012").fuelCost(new int[]{0},new int[]{1},1));
        rejects(()->ContractCheck.forCase("M044").spongeReach(0,9,8,1,1));
        ok(ContractCheck.forCase("M029").railCircuit(new int[]{1,-1},0)[0]==-1);
        ok(ContractCheck.forCase("M044").spongeReach(-1,64,1,0,64)==-2L);
        ok(ContractCheck.forCase("M036").contactTime(new Box(0,0,0,1,1,1), new Box(100000001,100000000,0,100000002,100000001,1),
                199999999,200000001,0)==Double.POSITIVE_INFINITY);
        ok(ContractCheck.forCase("M036").contactTime(new Box(Integer.MAX_VALUE-1,0,0,Integer.MAX_VALUE,1,1),
                new Box(-2,0,0,-1,1,1),Integer.MIN_VALUE,0,0) < 1.0);
        ok(ContractCheck.forCase("M011").smeltWindow(12,11,0,1,1,1).results()==0);
        ok(ContractCheck.forCase("M039").shadowArea(new Box[0])==0);
        ok(ContractCheck.forCase("M032").meshLayer(new long[]{-1,-1}).equals(List.of(new Box(0,0,0,64,1,2))));
        ok(ContractCheck.forCase("M001").firstTransfer(new int[]{0},1,Long.MIN_VALUE,new long[]{-1})==63);
        System.out.println("MechanicsCheck PASS 50 methods, 240 seeded rounds, "+checks+" checks");
    }
}
