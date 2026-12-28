package io.pulseguard.lab;

import java.util.*;
import static io.pulseguard.lab.EntityKernels.*;

/** Run with -ea. All simulations use caller-owned data, never a server. */
public final class EntityCheck {
    private static final Random R = new Random(172935L);
    private static void eq(int[] actual, int... expected) {
        if (!Arrays.equals(actual, expected)) throw new AssertionError(Arrays.toString(actual) + " != " + Arrays.toString(expected));
    }
    private static void bad(Runnable op) {
        try { op.run(); throw new AssertionError("Expected invalid input"); }
        catch (IllegalArgumentException | IndexOutOfBoundsException | ArithmeticException expected) {}
    }
    private static void navigation() {
        for (int pass = 0; pass < 200; pass++) {
            int n = 1 + R.nextInt(11);
            int[][] a = new int[n][], c = new int[n][], w = new int[n][];
            int[][] cost = new int[n][n], width = new int[n][n], hops = new int[n][n];
            for (int i = 0; i < n; i++) {
                Arrays.fill(cost[i], 999);
                Arrays.fill(width[i], -1);
                Arrays.fill(hops[i], 999);
                width[i][i] = Integer.MAX_VALUE;
                cost[i][i] = hops[i][i] = 0;
                a[i] = R.ints(R.nextInt(n + 1), 0, n).toArray();
                c[i] = R.ints(a[i].length, 0, 2).toArray();
                w[i] = R.ints(a[i].length, 0, 100).toArray();
                for (int j = 0; j < a[i].length; j++) {
                    int k = a[i][j];
                    cost[i][k] = Math.min(cost[i][k], c[i][j]);
                    width[i][k] = Math.max(width[i][k], w[i][j]);
                    hops[i][k] = Math.min(hops[i][k], 1);
                }
            }
            for (int k = 0; k < n; k++) for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                cost[i][j] = Math.min(cost[i][j], cost[i][k] + cost[k][j]);
                width[i][j] = Math.max(width[i][j], Math.min(width[i][k], width[k][j]));
                hops[i][j] = Math.min(hops[i][j], hops[i][k] + hops[k][j]);
            }
            int[] next = ContractCheck.forCase("E003").sharedNextHop(a, new int[]{0});
            for (int i = 0; i < n; i++) {
                int[] dist = ContractCheck.forCase("E002").actionCosts(a, c, i);
                eq(ContractCheck.forCase("E006").routeWidths(a, w, i), width[i]);
                for (int j = 0; j < n; j++) assert dist[j] == (cost[i][j] == 999 ? -1 : cost[i][j]);
                if (i == 0) assert next[i] == 0;
                else if (hops[0][i] == 999) assert next[i] == -1;
                else assert hops[0][next[i]] == hops[0][i]-1;
            }
            int[] old = R.ints(R.nextInt(50), 0, 4).toArray(), add = R.ints(R.nextInt(40),0,4).toArray();
            int len = Math.min(old.length, add.length);
            while (len > 0 && !Arrays.equals(old, old.length-len, old.length, add, 0, len)) len--;
            assert ContractCheck.forCase("E008").routeOverlap(old, add) == len;
            var list = new ArrayList<Integer>();
            for (int v : old) {
                int p = list.indexOf(v);
                if (p < 0) list.add(v);
                else list.subList(p + 1, list.size()).clear();
            }
            eq(ContractCheck.forCase("E010").eraseDetours(4, old), list.stream().mapToInt(x -> x).toArray());
        }
        int[] groups = ContractCheck.forCase("E001").routeIslands(new int[][]{{2}, {0}, {}, {3}});
        assert groups[0] == groups[1] && groups[1] == groups[2] && groups[2] != groups[3];
        eq(ContractCheck.forCase("E004").landmarkBounds(4, new int[][]{{2,7,3,-1},{1,2,4,6}}, 0), 0,5,3,5);
        eq(ContractCheck.forCase("E005").displacementRuns(new int[]{0,1,2,1},new int[4],new int[4]), 0,2,3);
        eq(ContractCheck.forCase("E005").displacementRuns(new int[]{Integer.MIN_VALUE,0,Integer.MIN_VALUE}, new int[3],new int[3]),0,1,2);
        eq(ContractCheck.forCase("E007").shortcutPlan(new int[][]{{1,2},{2},{3,4},{4},{}}),0,2,4);
        eq(ContractCheck.forCase("E007").shortcutPlan(new int[][]{{},{}}));
        eq(ContractCheck.forCase("E009").patrolStates(new int[]{1,2,0}, new int[]{2,1,0}, new long[]{0,10,Long.MAX_VALUE}), 2,2,1);
        bad(() -> ContractCheck.forCase("E002").actionCosts(new int[][]{{0}},new int[][]{{-1}},0));
    }


    private static void brains() {
        assert ContractCheck.forCase("E011").reserveGoals(new long[]{1, 3, 0, 4, 4, Long.MIN_VALUE}, 2).equals(BitSet.valueOf(new long[]{45}));
        assert ContractCheck.forCase("E012").matchingMemories(-1, new long[]{7, 6, 4}, new int[]{0,1}, new int[]{2}) == 2;
        eq(ContractCheck.forCase("E013").liveMemories(new long[]{1,2,2,3}, new long[]{2,2,4}, new long[]{0,1,2,3,4}), 0,1,1,2,1);
        eq(ContractCheck.forCase("E014").dailySchedule(6, new int[]{2,4}, new int[]{3,8}), 8,8,3,3,8,8);
        bad(() -> ContractCheck.forCase("E014").dailySchedule(6, new int[]{2,2}, new int[]{3,8}));
        int[] calls = new int[5];
        eq(ContractCheck.forCase("E016").firstVisible(5, new int[][]{{0,2,3,4},{2,3},{0}}, i -> {calls[i]++; return i==3;}),3,3,-1);
        eq(calls,1,0,1,1,0);
        assert ContractCheck.forCase("E019").inSightCone(1,0,new int[]{0,1,1,-1,2},new int[]{0,1,2,0,-2})
                .equals(BitSet.valueOf(new long[]{18}));
        for (int pass = 0; pass < 200; pass++) {
            int n = 1 + R.nextInt(32);
            int[] w = R.ints(n, 0, 12).toArray();
            int total = Arrays.stream(w).sum();
            int[] copy = w.clone();
            int[] picks = new int[(int)Arrays.stream(w).filter(j -> j>0).count()];
            long[] tickets = new long[picks.length];
            for (int i = 0; i < picks.length; i++) {
                long t = tickets[i] = R.nextInt(total);
                int j = 0;
                while (t >= copy[j]) t -= copy[j++];
                picks[i] = j;
                total -= copy[j];
                copy[j] = 0;
            }
            eq(ContractCheck.forCase("E015").behaviorDraws(w,tickets),picks);
            int k = R.nextInt(40);
            eq(ContractCheck.forCase("E018").topThreats(w,k),java.util.stream.IntStream.range(0,n).boxed()
                    .sorted(Comparator.comparingInt((Integer i) -> w[i]).reversed()).limit(k).mapToInt(i->i).toArray());
            long[] groups = R.longs(n).toArray(), d = R.longs(n,0,40).toArray();
            int[] best = ContractCheck.forCase("E017").nearestByNeed(groups,d,64);
            for (int i = 0; i < 64; i++) {
                int bi = -1;
                for (int j = 0; j < n; j++) if ((groups[j] & (1L<<i)) != 0 && (bi < 0 || d[j]<d[bi])) bi=j;
                assert best[i] == bi;
            }
            BitSet observations = new BitSet();
            for (int i = 0; i < n; i++) if (R.nextBoolean()) observations.set(i);
            int hold = R.nextInt(8);
            BitSet result = ContractCheck.forCase("E020").rememberSightings(observations, n, hold);
            for (int i = 0; i < n; i++) assert result.get(i) == !observations.get(Math.max(0,i-hold),i+1).isEmpty();
        }
    }


    private static void combat() {
        eq(ContractCheck.forCase("E021").immunityDeltas(new long[]{0,1,2,10,10},new int[]{3,1,5,3,4},10),3,0,2,3,1);
        eq(ContractCheck.forCase("E024").piercingOrder(new int[]{1,2,2,4,3,5}, BitSet.valueOf(new long[]{2}), BitSet.valueOf(new long[]{16}), 3),1,3);
        eq(ContractCheck.forCase("E026").breakEvents(new int[]{0,2,0,3}, new int[]{1,2,3,5,6}),1,1,3,3,-1);
        assert ContractCheck.forCase("E028").aimPreview(30,40,0,0,5) == 10;
        assert ContractCheck.forCase("E028").aimPreview(10,0,-2,0,2) == 2.5;
        assert ContractCheck.forCase("E028").aimPreview(10,0,1,0,2) == 10;
        assert Double.isInfinite(ContractCheck.forCase("E028").aimPreview(10,0,4,0,2));
        assert Arrays.equals(ContractCheck.forCase("E029").attackBudget(new int[]{2,3},new int[]{3,4},6), new long[]{0,3,3,4,6,7,8});
        eq(ContractCheck.forCase("E030").ultimateOwners(new int[]{1,2,-1,1,5,4,5}), 2,2,2,2,-1,-1,-1);
        for (int pass = 0; pass < 300; pass++) {
            int n = R.nextInt(26);
            long[] t = R.longs(n,0,20).sorted().toArray();
            int[] h = R.ints(n,0,9).toArray(), best = ContractCheck.forCase("E022").strongestRecentHit(t,h,5);
            for (int i = 0; i < n; i++) {
                int w = -1;
                for (int j = 0; j <= i; j++) if (t[i]-t[j]<=5 && (w<0 || h[w]<h[j])) w=j;
                assert best[i] == w;
            }
            long[] ttl = R.longs(n,0,16).toArray();
            var active = new ArrayList<Integer>();
            for (int tick = 0; tick < 16; tick++) {
                int winner = -1;
                for (int i = 0; i < n; i++) if (ttl[i] > tick && (winner < 0 || h[i] > h[winner])) winner=i;
                if (winner >= 0 && (active.isEmpty() || active.get(active.size()-1) != winner)) active.add(winner);
            }
            eq(ContractCheck.forCase("E025").effectFrontier(h,ttl), active.stream().mapToInt(i -> i).toArray());
            int[] delta = R.ints(n,-6,6).toArray();
            int expected = -1;
            for (int hp = 1; hp <= 20; hp++) {
                int value = hp;
                for (int d : delta) { value = Math.min(20,value+d); if (value<=0) break; }
                if (value>0) { expected=hp; break; }
            }
            assert ContractCheck.forCase("E027").requiredHealth(delta,20)==expected;
            double drag = R.nextDouble(), p = 9, v = 1.5;
            Motion forecast = ContractCheck.forCase("E023").flightPreview(p,v,drag,-0.03,n);
            for (int j = 0; j < n; j++) { p += v; v=v*drag-0.03; }
            assert Math.abs(p-forecast.position()) < 1e-10 && Math.abs(v-forecast.velocity()) < 1e-10;
        }
    }


    private static void lifecycle() {
        MountOrder ranges = ContractCheck.forCase("E031").passengerRanges(new int[]{-1,0,0,1,-1});
        eq(ranges.order(),0,1,3,2,4);
        eq(ranges.first(),0,1,3,2,4);
        eq(ranges.end(),4,3,4,3,5);
        bad(() -> ContractCheck.forCase("E031").passengerRanges(new int[]{1,0}));
        assert Arrays.equals(ContractCheck.forCase("E032").orbCounts(123,new int[]{50,20,1}),new long[]{2,1,3});
        eq(ContractCheck.forCase("E033").orbCandidateLinks(new int[]{3,4,3,3},new int[]{-1,39,39,79},40), 2,-1,3,-1);
        assert ContractCheck.forCase("E034").passesSpawnPotential(new double[]{4,2},new double[]{4,4},3);
        assert !ContractCheck.forCase("E034").passesSpawnPotential(new double[]{4,2},new double[]{4,4},2.99);
        assert ContractCheck.forCase("E035").localSpawnPlan(new int[]{2,1},new int[][]{{0,0},{1,0},{1},{0},{}})
                .equals(BitSet.valueOf(new long[]{3}));
        eq(ContractCheck.forCase("E038").pickupWindows(new long[]{0,1,1,4},new long[]{4,2,2,9},new long[]{1,1,2,4,10}),1,2,0,3,-1);
        for (int pass = 0; pass < 250; pass++) {
            int n = R.nextInt(25);
            int[] x=R.ints(n,-8,36).toArray(), y=R.ints(n,-8,9).toArray(), z=R.ints(n,-8,9).toArray();
            BitSet band = ContractCheck.forCase("E036").spawnBand(30,x,y,z,4,9);
            for (int a=0;a<30;a++) {
                int min = Integer.MAX_VALUE;
                for(int i=0;i<n;i++) min=Math.min(min,(a-x[i])*(a-x[i])+y[i]*y[i]+z[i]*z[i]);
                assert band.get(a) == (min>16 && min<=81);
            }
            int[] rate = R.ints(n,-4,4).toArray(), length = R.ints(n,0,6).toArray();
            int expected=-1, air=10, elapsed=0;
            outer: for (int i=0;i<n;i++) for(int j=0;j<length[i];j++) {
                elapsed++;
                air=Math.min(20,air+rate[i]);
                if (air<0) {expected=elapsed;break outer;}
            }
            assert ContractCheck.forCase("E037").airHorizon(10,20,rate,length)==expected;
            int[] pairs = ContractCheck.forCase("E039").crossFamilyPairs(rate);
            var seen = new BitSet();
            for (int i=0;i<pairs.length;i+=2) {
                assert rate[pairs[i]]!=rate[pairs[i+1]];
                seen.set(pairs[i]); seen.set(pairs[i+1]);
            }
            int max = 0;
            for (int f : rate) max=Math.max(max,(int)Arrays.stream(rate).filter(v->v==f).count());
            assert seen.cardinality()==pairs.length && pairs.length==2*Math.min(n/2,n-max);
            Point[] observers = new Point[n], mobs = new Point[19];
            Arrays.setAll(observers,i->new Point(x[i],y[i],z[i]));
            Arrays.sort(observers,Comparator.comparingInt(Point::x));
            Arrays.setAll(mobs,i->new Point(i,R.nextInt(9),R.nextInt(9)));
            int[] choices = ContractCheck.forCase("E040").closestObserver(observers,mobs);
            for (int j=0;j<mobs.length;j++) {
                int winner=-1, best=Integer.MAX_VALUE;
                for(int k=0;k<n;k++) {
                    int a=observers[k].x()-mobs[j].x(), b=observers[k].y()-mobs[j].y(), c=observers[k].z()-mobs[j].z();
                    int d=a*a+b*b+c*c;
                    if(d<best){best=d; winner=k;}
                }
                assert choices[j]==winner;
            }
        }
    }


    private static int matchReference(int[][] allowed, int row, int occupied) {
        if (row == allowed.length) return 0;
        int best = matchReference(allowed,row+1,occupied);
        for (int bed : allowed[row]) if ((occupied & (1<<bed)) == 0)
            best = Math.max(best,1 + matchReference(allowed,row+1,occupied | (1<<bed)));
        return best;
    }
    private static void village() {
        eq(ContractCheck.forCase("E042").stockPlan(new int[]{7,2,2},new int[]{3,1,4},9),0,1,3);
        eq(ContractCheck.forCase("E043").gossipAfterDays(new int[]{2,4,6},new int[]{1,0,1},2,4),0,4,2);
        eq(ContractCheck.forCase("E043").gossipAfterDays(new int[]{9},new int[]{2},1,Long.MAX_VALUE),0);
        assert Arrays.equals(ContractCheck.forCase("E044").mergeRumors(new Rumor[]{new Rumor(2,5),new Rumor(5,2)},
                        new Rumor[]{new Rumor(1,3),new Rumor(2,8),new Rumor(4,5)},2,2),
                new Rumor[]{new Rumor(2,6),new Rumor(4,3),new Rumor(5,2)});
        assert Arrays.equals(ContractCheck.forCase("E047").raidHealth(new int[]{10,15},new int[]{1,0,0},new int[]{9,12,0}),new long[]{19,21,9});
        assert ContractCheck.forCase("E048").wavePeak(new int[]{7,2,5,10,8},2)==18;
        assert ContractCheck.forCase("E048").wavePeak(new int[]{6,1,2},4)==6;
        int[] hits = new int[3];
        for (int i=0; i<2; i++) for (int j=0;j<3;j++) {
            int[] draws = {0,0,i,j};
            hits[ContractCheck.forCase("E049").sampleSite(new int[]{0,1,2},v->true,b->draws[b])]++;
        }
        eq(hits,2,2,2);
        for (int pass=0;pass<150;pass++) {
            int n = R.nextInt(16);
            int[] a=R.ints(n,1,13).toArray(), b=R.ints(n,1,13).toArray();
            int[] x=R.ints(10,0,15).toArray(), y=R.ints(10,0,15).toArray();
            int[] offers = ContractCheck.forCase("E041").firstAffordable(a,b,x,y);
            for (int i=0;i<x.length;i++) {
                int first=-1;
                for (int j=0;j<n;j++) if (a[j]<=x[i] && b[j]<=y[i]) { first=j;break; }
                assert first==offers[i];
            }
            long bits=1;
            for(int i=0;i<n;i++) for(int j=0;j<b[i];j++) bits |= bits << a[i];
            assert ContractCheck.forCase("E050").foodTotals(a,b)==bits;
            Point[] people=new Point[n], sites=new Point[10];
            Arrays.setAll(people,i->new Point(a[i],i,b[i]));
            Arrays.setAll(sites,i->new Point(x[i],i,y[i]));
            int best=-1, dist=Integer.MAX_VALUE;
            for (int i=0;i<sites.length;i++) {
                int worst = 0;
                for (Point p:people) worst=Math.max(worst,Math.abs(p.x()-x[i])+Math.abs(p.y()-i)+Math.abs(p.z()-y[i]));
                if (worst<dist) { dist=worst; best=i; }
            }
            assert ContractCheck.forCase("E046").meetingSite(people,sites)==best;
            int[][] graph = new int[6][];
            for (int i=0;i<6;i++) graph[i]=R.ints(R.nextInt(5),0,5).distinct().toArray();
            int[] assignment=ContractCheck.forCase("E045").assignBeds(5,graph);
            BitSet used = new BitSet();
            for (int i=0;i<6;i++) if (assignment[i]>=0) {
                int target=assignment[i];
                assert Arrays.stream(graph[i]).anyMatch(k->k==target) && !used.get(target);
                used.set(target);
            }
            assert used.cardinality()==matchReference(graph,0,0);
        }
    }

    public static void main(String[] args) {
        try { ContractCheck.forCase("E029").attackBudget(new int[]{1},new int[]{1},Integer.MAX_VALUE); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { }
        navigation(); brains(); combat(); lifecycle(); village();
        System.out.println("Entity kernel checks passed: 50");
    }
}
