package io.pulseguard.lab;

import java.util.*;
import static io.pulseguard.lab.WorldKernels.*;

/** Deterministic, dependency-free checks against straightforward reference operations. */
public final class WorldCheck {
    private static final Random random=new Random(673401L);
    private static int pick(int n) { return random.nextInt(n); }
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("invalid snapshot accepted");
    }
    private static int[] values(int n,int max) { return random.ints(n,0,max).toArray(); }
    private static void loading(int w,int h) {
        int n=w*h;
        Rect[] requests=new Rect[10];
        int[] counts=new int[n];
        for (int i=0;i<requests.length;i++) {
            int a=pick(w+1),b=pick(h+1),c=a+pick(w+1-a),d=b+pick(h+1-b);
            requests[i]=new Rect(a,b,c,d);
            for(int z=b;z<d;z++) for(int x=a;x<c;x++) counts[x+z*w]++;
        }
        check(Arrays.equals(counts,ContractCheck.forCase("W001").requestCoverage(w,h,requests)));
        int[] levels=values(n,40);
        boolean[] loaded=new boolean[n];
        for (int i=0;i<n;i++) {
            if (pick(4)>0) levels[i]=Integer.MAX_VALUE;
            loaded[i]=pick(8)>0;
        }
        int[] distance=ContractCheck.forCase("W002").ticketLevels(w,h,levels);
        int radius=pick(4);
        BitSet ready=ContractCheck.forCase("W003").completeCenters(w,h,loaded,radius);
        for(int i=0;i<n;i++) {
            long best=Integer.MAX_VALUE;
            boolean complete=true;
            for(int j=0;j<n;j++) best=Math.min(best,(long)levels[j]+Math.max(Math.abs(i%w-j%w),Math.abs(i/w-j/w)));
            for(int z=i/w-radius;z<=i/w+radius;z++) for(int x=i%w-radius;x<=i%w+radius;x++)
                complete&=x>=0&&x<w&&z>=0&&z<h&&loaded[x+z*w];
            check(best==distance[i] && ready.get(i)==complete);
        }
        int[] from=values(n,10), to=values(n,5);
        for (int i=0;i<n;i++) to[i]+=from[i]+1;
        int[] lanes=ContractCheck.forCase("W004").stripeLanes(from,to);
        int peak=0;
        for (int x=0;x<15;x++) {
            Set<Integer> busy=new HashSet<>();
            for (int i=0;i<n;i++) if (from[i]<=x && x<to[i]) check(busy.add(lanes[i]));
            peak=Math.max(peak,busy.size());
        }
        check(Arrays.stream(lanes).max().orElse(-1)+1==peak);
        int dx=pick(11)-5,dz=pick(11)-5;
        int[] calls={0};
        int[] moved=ContractCheck.forCase("W005").moveWindow(w,h,counts,dx,dz,(x,z)->{calls[0]++;return -1-x-z*w;});
        for(int i=0;i<n;i++) {
            int x=i%w+dx,z=i/w+dz;
            boolean reused=x>=0 && x<w && z>=0 && z<h;
            check(moved[i]==(reused?counts[x+w*z]:-1-i));
            if (!reused) calls[0]--;
        }
        check(calls[0]==0);
        long[] visits=random.longs(w,-10,20).sorted().toArray();
        long duration=1+pick(8);
        long[] leases=ContractCheck.forCase("W006").leaseStarts(visits,duration);
        int[] bestPlan=new int[w+1];
        Arrays.fill(bestPlan,Integer.MAX_VALUE);
        bestPlan[0]=0;
        for(int j=1;j<=w;j++) for(int i=0;i<j;i++)
            if(visits[j-1]-visits[i]<duration)bestPlan[j]=Math.min(bestPlan[j],1+bestPlan[i]);
        check(bestPlan[w]==leases.length);
        for(long visit:visits)check(Arrays.stream(leases).anyMatch(start->start<=visit&&visit-start<duration));

        int[][] edges=new int[n][],dag=new int[n][];
        int next=pick(n);
        BitSet dirty=new BitSet();
        dirty.set(next);
        long[] durations=random.longs(n,0,20).toArray(),starts=new long[n];
        for (int i=0;i<n;i++) {
            edges[i]=values(pick(4),n);
            int pivot=i;
            dag[i]=Arrays.stream(edges[i]).filter(k->k>pivot).toArray();
            for(int j:dag[i]) starts[j]=Math.max(starts[j],starts[i]+durations[i]);
        }
        BitSet closure=ContractCheck.forCase("W007").dirtyDependents(edges,dirty);
        for(int k=0;k<n;k++) for(int i=0;i<n;i++) if(dirty.get(i)) for(int j:edges[i]) dirty.set(j);
        check(closure.equals(dirty));
        check(Arrays.equals(starts,ContractCheck.forCase("W008").stageStarts(dag,durations)));
        List<Span> spans=new ArrayList<>();
        for(int at=2;at<n;) {
            at+=pick(6);
            int len=1+pick(4);
            spans.add(new Span(at,at+len));
            at+=len;
        }
        int[] optimal=new int[spans.size()+1];
        Arrays.fill(optimal,999);
        optimal[0]=0;
        for(int i=0;i<spans.size();i++) for(int j=i;j<spans.size();j++) {
            if (spans.get(j).end()-spans.get(i).start()>9 || (j>i && spans.get(j).start()-spans.get(j-1).end()>2)) break;
            optimal[j+1]=Math.min(optimal[j+1],optimal[i]+1);
        }
        Span[] plan=ContractCheck.forCase("W009").readExtents(spans.toArray(Span[]::new),2,9);
        check(plan.length==optimal[spans.size()]);
        for(Span s:spans) check(Arrays.stream(plan).anyMatch(q->q.start()<=s.start()&&s.end()<=q.end()&&q.end()-q.start()<=9));
        BitSet used=new BitSet();
        for(int i=0;i<n;i++) if(pick(4)==0)used.set(i);
        int len=1+pick(7),run=-1;
        for(int i=2;i+len<=n;i++) if(used.get(i,i+len).isEmpty()) {run=i;break;}
        check(ContractCheck.forCase("W010").freeSectorRun(used,Math.max(n,2),len)==run);
    }

    private static int exhaustiveOpens(long[] requests,int slots,int pos,int cached) {
        if(pos==requests.length)return 0;
        if(slots==0)return requests.length-pos;
        int bit=1<<(int)requests[pos];
        if((cached&bit)!=0)return exhaustiveOpens(requests,slots,pos+1,cached);
        if(Integer.bitCount(cached)<slots)return 1+exhaustiveOpens(requests,slots,pos+1,cached|bit);
        int best=Integer.MAX_VALUE;
        for(int i=0;i<6;i++)if((cached&(1<<i))!=0)
            best=Math.min(best,1+exhaustiveOpens(requests,slots,pos+1,(cached^(1<<i))|bit));
        return best;
    }
    private static void snapshots(int w,int h) {
        int n=w*h;
        int[] ids=values(32,28),slots=values(n,32);
        Palette p=ContractCheck.forCase("W011").compactPalette(ids,slots);
        check(p.registryIds().length==Arrays.stream(slots).distinct().count());
        for(int i=0;i<n;i++) check(ids[slots[i]]==p.registryIds()[p.slots()[i]]);
        int[] last=ContractCheck.forCase("W012").survivingEdits(slots,32);
        ArrayList<Integer> keep=new ArrayList<>();
        for(int i=0;i<n;i++) {
            int j=i+1;
            while(j<n&&slots[j]!=slots[i])j++;
            if(j==n)keep.add(i);
        }
        check(keep.equals(Arrays.stream(last).boxed().toList()));
        int[][] rows={{0,31},{1,0},{0,31},ids,slots,slots.clone()};
        int[] reps=ContractCheck.forCase("W013").sectionRepresentatives(rows);
        for(int i=0;i<rows.length;i++) {
            int j=0;
            while(!Arrays.equals(rows[i],rows[j]))j++;
            check(reps[i]==j);
        }
        int[] runs=ContractCheck.forCase("W014").layerRuns(slots);
        int count=0;
        for(int i=0;i<runs.length;i+=2) {
            check(runs[i]>count && (i==0||runs[i+1]!=runs[i-1]));
            while(count<runs[i]) check(slots[count++]==runs[i+1]);
        }
        check(count==n);
        int[] x=random.ints(n,-80,81).toArray(),z=random.ints(n,-80,81).toArray();
        Integer[] ref=new Integer[n];
        for(int i=0;i<n;i++)ref[i]=i;
        Arrays.sort(ref,Comparator.comparingInt(i->Math.max(Math.abs(x[i]),Math.abs(z[i]))));
        check(Arrays.stream(ContractCheck.forCase("W015").ringOrder(x,z,80)).boxed().toList().equals(Arrays.asList(ref)));
        RegionGroups g=ContractCheck.forCase("W016").groupRegions(x,z);
        boolean[] seen=new boolean[n];
        int prior=-1;
        for(int k=0;k<g.regionKeys().length;k++) {
            int start=g.starts()[k],end=g.starts()[k+1];
            check(start<end && g.members()[start]>prior);
            prior=g.members()[start];
            for(int j=start;j<end;j++) {
                int i=g.members()[j];
                check(!seen[i] && (j==start || g.members()[j-1]<i));
                seen[i]=true;
                check(Math.floorDiv(x[i],32)==(int)(g.regionKeys()[k]>>32));
                check(Math.floorDiv(z[i],32)==(int)g.regionKeys()[k]);
            }
        }
        for(boolean v:seen)check(v);
        boolean[] present=new boolean[n];
        for(int i=0;i<n;i++)present[i]=pick(4)!=0;
        long[] requests=random.longs(w,0,6).toArray();
        int cacheSlots=pick(5);
        check(ContractCheck.forCase("W017").minimumRegionOpens(requests,cacheSlots)==exhaustiveOpens(requests,cacheSlots,0,0));

        Rect box=ContractCheck.forCase("W018").largestReadyArea(w,h,present);
        int max=(box.x1()-box.x0())*(box.z1()-box.z0());
        for(int zz=box.z0();zz<box.z1();zz++) for(int xx=box.x0();xx<box.x1();xx++)check(present[zz*w+xx]);
        for(int i=0;i<n;i++) {
            int far=w;
            for(int zz=i/w;zz<h;zz++) {
                int xx=i%w;
                while(xx<far && present[zz*w+xx])xx++;
                far=xx;
                check((zz+1-i/w)*(far-i%w)<=max);
            }
        }
        int side=1<<pick(5);
        boolean[] mask=new boolean[side*side];
        for(int i=0;i<mask.length;i++) mask[i]=pick(3)!=1;
        int[] cover=ContractCheck.forCase("W001").requestCoverage(side,side,ContractCheck.forCase("W019").alignedCover(side,mask));
        for(int i=0;i<mask.length;i++)check(cover[i]==(mask[i]?1:0));
        long[] a=random.longs(n,-12,12).sorted().toArray(),b=random.longs(n,-12,12).sorted().toArray();
        check(Arrays.equals(ContractCheck.forCase("W020").commonChunks(a,b),Arrays.stream(a).distinct().filter(v->Arrays.binarySearch(b,v)>=0).toArray()));
    }

    private static void terrain(int w,int h) {
        int n=w*h;
        int[] heights=random.ints(n).toArray();
        double[] corners=random.doubles(8,-8,8).toArray();
        double[] grid=ContractCheck.forCase("W021").interpolateCell(w,h,4,corners);
        for(int i=0;i<grid.length;i++) {
            double sum=0,xx=(i%w)/(double)w,zz=(i/w%h)/(double)h,yy=(i/n)/4.0;
            for(int j=0;j<8;j++) sum+=corners[j]*((j&1)==0?1-xx:xx)*((j&2)==0?1-zz:zz)*((j&4)==0?1-yy:yy);
            check(Math.abs(sum-grid[i])<1e-12);
        }
        double[] levels={-5,-1,0,0,1,1,3};
        int[] bands=ContractCheck.forCase("W022").densityBands(grid,levels);
        for(int i=0;i<grid.length;i++) {
            int freq=0;
            for(double threshold:levels) if(grid[i]>=threshold) freq++;
            check(bands[i]==freq);
        }
        double[] axis={-3,-1,0,2,3,8};
        double[] f=Arrays.stream(axis).map(x->x*x*x-7*x).toArray();
        double[] df=Arrays.stream(axis).map(x->3*x*x-7).toArray();
        double[] points=random.doubles(n,-3,8).sorted().toArray();
        double[] spline=ContractCheck.forCase("W023").splineLine(axis,f,df,points);
        for(int i=0;i<n;i++) check(Math.abs(spline[i]-(points[i]*points[i]*points[i]-7*points[i]))<1e-10);
        int[] calls={0};
        double[] sum=ContractCheck.forCase("W024").sampleOctaves(n,levels,(k,i)->{check(levels[k]!=0);calls[0]++;return k*2+i;});
        check(calls[0]==n*5);
        for(int i=0;i<n;i++) {
            double ref=0;
            for(int k=0;k<levels.length;k++) ref+=levels[k]*(k*2+i);
            check(sum[i]==ref);
        }
        int[] sorted=heights.clone();
        Arrays.sort(sorted);
        check(ContractCheck.forCase("W025").foundationMedian(heights)==sorted[(n-1)/2]);
        int[] maxima=ContractCheck.forCase("W026").ridgeMaxima(heights,w);
        for(int i=0;i<=n-w;i++) check(maxima[i]==Arrays.stream(heights,i,i+w).max().orElseThrow());
        long[] bits=random.longs(w).toArray();
        boolean cap=random.nextBoolean();
        BitSet solid=BitSet.valueOf(bits),tops=BitSet.valueOf(ContractCheck.forCase("W027").exposedTops(bits,cap));
        solid.set(w*64,cap);
        for(int i=0;i<w*64;i++) check(tops.get(i)==(solid.get(i)&&!solid.get(i+1)));
        int[] smooth=ContractCheck.forCase("W028").smoothHeights(w,h,heights);
        for(int i=0;i<n;i++) {
            long weight=0;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)
                weight+=(dz==0?2L:1L)*(dx==0?2:1)*heights[Math.clamp(i%w+dx,0,w-1)+Math.clamp(i/w+dz,0,h-1)*w];
            check(smooth[i]==Math.floorDiv(weight,16L));
        }
        boolean[] match=new boolean[n];
        for(int i=0;i<n;i++)match[i]=pick(10)==0;
        long[] distance=ContractCheck.forCase("W029").biomeDistances(w,h,match);
        for(int i=0;i<n;i++) {
            long best=Long.MAX_VALUE;
            for(int j=0;j<n;j++) if(match[j]) {
                int x=i%w-j%w,z=i/w-j/w;
                best=Math.min(best,x*x+z*z);
            }
            check(distance[i]==best);
        }
        int[] biomes=values(n*4,12),modes=ContractCheck.forCase("W030").tileBiomes(w*2,h*2,biomes,12,2);
        for(int i=0;i<n;i++) {
            int[] bins=new int[12];
            int at=i%w*2+i/w*4*w;
            for(int offset:new int[]{0,1,w*2,w*2+1}) bins[biomes[at+offset]]++;
            int best=0;
            for(int k=1;k<bins.length;k++) if(bins[k]>bins[best])best=k;
            check(best==modes[i]);
        }
    }

    private static void structures(int w,int h) {
        int n=w*h;
        Rect area=new Rect(-w,-h,w,h);
        int spacing=1+pick(7);
        CellOffset offset=(x,z)->new Cell(Math.floorMod(x+z,spacing),Math.floorMod(x-z,spacing));
        Set<Cell> wanted=new HashSet<>();
        for(int x=-w;x<w;x++)for(int z=-h;z<h;z++) {
            Cell c=offset.offset(Math.floorDiv(x,spacing),Math.floorDiv(z,spacing));
            if(Math.floorMod(x,spacing)==c.x()&&Math.floorMod(z,spacing)==c.z())wanted.add(new Cell(x,z));
        }
        Cell[] cells=ContractCheck.forCase("W031").structureCandidates(area,spacing,offset);
        check(wanted.size()==cells.length&&wanted.equals(new HashSet<>(Arrays.asList(cells))));
        int[] t=values(n,4),f=values(n,6),names=values(n,4),in=values(n,6);
        int[][] matches=ContractCheck.forCase("W032").connectorCandidates(t,f,names,in);
        for(int i=0;i<n;i++) {
            int count=0;
            for(int j=0;j<n;j++) if(t[i]==names[j]&&(f[i]^in[j])==1)check(matches[i][count++]==j);
            check(matches[i].length==count);
        }
        int[] pairs=values(n*2,30);
        int turns=pick(15)-7;
        boolean reflect=random.nextBoolean();
        int[] oriented=ContractCheck.forCase("W033").orientTemplate(pairs,3,-4,turns,reflect);
        for(int k=0;k<pairs.length;k+=2) {
            int x=pairs[k]-3,z=pairs[k+1]+4;
            if(reflect)x=-x;
            for(int j=0;j<Math.floorMod(turns,4);j++){int temp=x;x=-z;z=temp;}
            check(x+3==oriented[k]&&z-4==oriented[k+1]);
        }
        int cx=pick(w+6)-3,cz=pick(h+6)-3,cy=pick(9)-2,rx=pick(9)+1,rz=pick(9)+1,ry=pick(9)+1;
        BitSet carve=ContractCheck.forCase("W034").carveMask(w,h,5,cx,cz,cy,rx,rz,ry);
        int[] room=ContractCheck.forCase("W036").roomShell(w,h,5,15,77);
        for(int i=0;i<room.length;i++) {
            int x=i%w,z=i/w%h,y=i/n;
            int a=(x-cx)*rz*ry,b=(z-cz)*rx*ry,c=(y-cy)*rx*rz,d=rx*rz*ry;
            check(carve.get(i)==(a*a+b*b+c*c<=d*d));
            boolean border=x==0||x==w-1||z==0||z==h-1||y==0||y==4;
            check(room[i]==(border?15:77));
        }
        Sphere[] balls=new Sphere[16];
        for(int i=0;i<balls.length;i++)balls[i]=new Sphere(pick(10),pick(10),pick(10),pick(12));
        BitSet kept=ContractCheck.forCase("W035").visibleVeinSpheres(balls);
        for(int i=0;i<balls.length;i++) {
            Sphere a=balls[i];
            boolean visible=true;
            for(Sphere b:balls) {
                int dx=a.x()-b.x(),dz=a.z()-b.z(),dy=a.y()-b.y();
                if(Math.sqrt(dx*dx+dy*dy+dz*dz)+a.radius()<b.radius())visible=false;
            }
            check(kept.get(i)==visible);
        }
        double[] kernel=random.doubles(9,-1,1).toArray();
        double[] field=ContractCheck.forCase("W037").structureInfluence(w,h,cells,3,kernel);
        for(int i=0;i<n;i++) {
            double sum=0;
            for(Cell c:cells) {
                int x=i%w-c.x(),z=i/w-c.z();
                if(Math.abs(x)<=1&&Math.abs(z)<=1)sum+=kernel[(z+1)*3+x+1];
            }
            check(sum==field[i]);
        }
        int side=1+pick(8);
        long bits=random.nextLong()>>>(64-side*side);
        Set<String> unique=new HashSet<>();
        int chosen=0;
        for(int k=0;k<8;k++) {
            boolean[] footprint=new boolean[side*side];
            for(int a=0;a<side;a++)for(int b=0;b<side;b++) {
                int x=k>=4?side-a-1:a,z=b;
                for(int r=0;r<k%4;r++){int tmp=x;x=side-1-z;z=tmp;}
                footprint[x+z*side]=(bits&(1L<<(a+side*b)))!=0;
            }
            if(unique.add(Arrays.toString(footprint)))chosen|=1<<k;
        }
        check(ContractCheck.forCase("W038").footprintSymmetries(side,bits)==chosen);

        Optional<HeightRange> offsets=ContractCheck.forCase("W039").fittingOffsets(t,f,in);
        for(int y=-10;y<=10;y++) {
            boolean fits=true;
            for(int i=0;i<n;i++)fits&=t[i]+y>=f[i]&&t[i]+y<=in[i];
            check(fits==(offsets.isPresent()&&offsets.get().low()<=y&&y<=offsets.get().high()));
        }
        int[] samples=random.ints(10,-20,20).distinct().sorted().toArray();
        double[] heights=random.doubles(samples.length).toArray(),line=ContractCheck.forCase("W040").seamLine(w,samples,heights,h,-1);
        for(int i=0;i<w;i++) {
            int exact=Arrays.binarySearch(samples,i);
            if(exact>=0){ check(line[i]==heights[exact]);continue; }
            double a=0,b=0;
            for(int k=0;k<samples.length;k++) if(Math.abs(i-samples[k])<=h) {
                int square=(i-samples[k])*(i-samples[k]);
                a+=heights[k]/square;
                b+=1.0/square;
            }
            check(b==0?line[i]==-1:Math.abs(line[i]-a/b)<1e-12);
        }
    }

    private static void environment(int w,int h) {
        int plane=w*h,n=plane*3;
        byte[] sources=new byte[n],cost=new byte[n],sky=new byte[n];
        for(int i=0;i<n;i++) {
            if(pick(9)==0)sources[i]=(byte)pick(16);
            cost[i]=(byte)(1+pick(6));
            sky[i]=(byte)(pick(4)==0?pick(16):0);
        }
        int[] hills=values(plane,80);
        int rise=pick(15),run=1+pick(8);
        BitSet light=ContractCheck.forCase("W041").sunlightMask(w,h,hills,rise,run);
        for(int i=0;i<plane;i++) {
            boolean clear=true;
            for(int j=i-i%w;j<i;j++)if((hills[j]-hills[i])*run>=(i-j)*rise)clear=false;
            check(light.get(i)==clear);
        }

        byte[] down=ContractCheck.forCase("W042").skyColumns(plane,3,sky);
        for(int i=0;i<n;i++) {
            int expected=15;
            for(int y=2;y>=i/plane;y--) {
                int block=sky[i%plane+y*plane];
                if(expected!=15 && block==0)block=1;
                expected=Math.max(0,expected-block);
            }
            check(down[i]==expected);
        }
        byte[] a=new byte[n],b=new byte[n];
        random.nextBytes(a);random.nextBytes(b);
        for(int i=0;i<n;i++) if(pick(3)>0)b[i]=a[i];
        int dark=pick(16);
        byte[] raw=ContractCheck.forCase("W043").brightness(a,b,dark);
        BitSet diff=ContractCheck.forCase("W045").changedLights(a,b);
        for(int i=0;i<2*n;i++) {
            int shift=4*(i%2),first=(a[i/2]>>>shift)&15,second=(b[i/2]>>>shift)&15;
            check(((raw[i/2]>>>shift)&15)==Math.max(first,second-dark));
            check(diff.get(i)==(first!=second));
        }
        BitSet seams=ContractCheck.forCase("W044").lightSeams(sources,down,cost,sky);
        for(int i=0;i<n;i++)check(seams.get(i)==(sources[i]+cost[i]<down[i]||down[i]+sky[i]<sources[i]));
        Span[] events=new Span[w],queries=new Span[h];
        boolean[] wet=new boolean[50];
        for(int i=0;i<w;i++) {
            int from=pick(40),end=from+pick(10)+1;
            events[i]=new Span(from,end);
            Arrays.fill(wet,from,end,true);
        }
        for(int i=0;i<h;i++)queries[i]=new Span(pick(25),25+pick(26));
        long[] exposure=ContractCheck.forCase("W046").stormExposure(events,queries);
        for(int i=0;i<h;i++) {
            int total=0;
            for(int j=queries[i].start();j<queries[i].end();j++)if(wet[j])total++;
            check(exposure[i]==total);
        }
        long[] roofs=random.longs(w).toArray();
        for(int i=0;i<w;i++)roofs[i]>>>=pick(64);
        roofs[0]=0;
        int[] columns=values(n,w),ys=values(n,64);
        BitSet dry=ContractCheck.forCase("W047").uncoveredSamples(roofs,columns,ys);
        for(int i=0;i<n;i++) {
            boolean open=true;
            for(int y=ys[i];y<64;y++)if((roofs[columns[i]]&(1L<<y))!=0)open=false;
            check(open==dry.get(i));
        }
        long[] starts=random.longs(w,-100,100).toArray(),lengths=random.longs(w,0,300).toArray();
        long[] totals=ContractCheck.forCase("W048").periodicTicks(wet,starts,lengths);
        for(int i=0;i<w;i++) {
            long total=0;
            for(long j=0;j<lengths[i];j++)if(wet[Math.floorMod(starts[i]+j,wet.length)])total++;
            check(totals[i]==total);
        }
        int[] initial=values(n,9),delta=random.ints(h,-3,4).toArray();
        int[] snow=ContractCheck.forCase("W049").snowHistory(initial,delta,8);
        for(int i=0;i<n;i++) {
            int v=initial[i];
            for(int change:delta)v=Math.min(8,Math.max(0,v+change));
            check(snow[i]==v);
        }
        Segment[] lines={new Segment(-10,0,10,0),new Segment(0,-10,0,10),
                new Segment(10,10,-10,-10),new Segment(4,4,40,40),new Segment(0,0,0,0),
                new Segment(-5,1,1,7),new Segment(-4,0,0,4)};
        int r=pick(3)+1;
        Segment[] clipped=ContractCheck.forCase("W050").borderPaths(lines,-r,-r,r,r);
        check(clipped.length==3+r);
        check(near(clipped[0],new Segment(-r,0,r,0)));
        check(near(clipped[1],new Segment(0,-r,0,r)));
        check(near(clipped[2],new Segment(r,r,-r,-r)));
        check(near(clipped[3],new Segment(0,0,0,0)));
        if(r==3)check(near(clipped[4],new Segment(-3,3,-3,3)));
        if(r>=2)check(near(clipped[clipped.length-1],new Segment(-r,4-r,r-4,r)));
    }
    private static boolean near(Segment a,Segment b) {
        return Math.abs(a.ax()-b.ax())+Math.abs(a.az()-b.az())+Math.abs(a.bx()-b.bx())+Math.abs(a.bz()-b.bz())<1e-10;
    }
    public static void main(String[] args) {
        for(int k=0;k<240;k++) {
            int w=1+pick(12),h=1+pick(12);
            loading(w,h);
            snapshots(w,h);
            terrain(w,h);
            structures(w,h);
            environment(w,h);
        }
        reject(()->ContractCheck.forCase("W008").stageStarts(new int[][]{{1},{0}},new long[]{0,0}));
        reject(()->ContractCheck.forCase("W038").footprintSymmetries(3,1L<<9));
        reject(()->ContractCheck.forCase("W006").leaseStarts(new long[]{3,2},4));
        check(ContractCheck.forCase("W006").leaseStarts(new long[]{Long.MIN_VALUE,0,Long.MAX_VALUE},Long.MAX_VALUE).length==3);
        check(ContractCheck.forCase("W017").minimumRegionOpens(new long[]{Long.MAX_VALUE,Long.MIN_VALUE,1,Long.MIN_VALUE,Long.MAX_VALUE},2)==4);
        reject(()->ContractCheck.forCase("W017").minimumRegionOpens(new long[262_145],2));
        reject(()->ContractCheck.forCase("W031").structureCandidates(new Rect(Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE),
                1,(x,z)->{throw new AssertionError("oversized query reached callback");}));
        reject(()->ContractCheck.forCase("W031").structureCandidates(new Rect(0,0,513,512),1,(x,z)->new Cell(0,0)));
        reject(()->ContractCheck.forCase("W032").connectorCandidates(new int[65_537],new int[65_537],new int[0],new int[0]));
        int[] opposites=new int[1024];
        Arrays.fill(opposites,1);
        reject(()->ContractCheck.forCase("W032").connectorCandidates(new int[1025],new int[1025],new int[1024],opposites));
        check(ContractCheck.forCase("W038").footprintSymmetries(8,-1L)==1);
        reject(()->ContractCheck.forCase("W011").compactPalette(new int[]{2},new int[]{1}));
        reject(()->ContractCheck.forCase("W009").readExtents(new Span[]{new Span(1,4),new Span(2,5)},0,4));
        reject(()->ContractCheck.forCase("W033").orientTemplate(new int[]{Integer.MAX_VALUE,0},Integer.MIN_VALUE,0,0,true));
        check(ContractCheck.forCase("W025").foundationMedian(new int[]{Integer.MAX_VALUE,Integer.MIN_VALUE})==Integer.MIN_VALUE);
        check(Arrays.equals(ContractCheck.forCase("W049").snowHistory(new int[]{0,8},new int[]{Integer.MIN_VALUE,2},8),new int[]{2,2}));
        check(ContractCheck.forCase("W048").periodicTicks(new boolean[]{true},new long[]{Long.MIN_VALUE},new long[]{Long.MAX_VALUE})[0]==Long.MAX_VALUE);
        check(Arrays.equals(ContractCheck.forCase("W005").moveWindow(1,1,new int[]{1},Integer.MIN_VALUE,0,(x,z)->2),new int[]{2}));
        check(ContractCheck.forCase("W035").visibleVeinSpheres(new Sphere[]{new Sphere(Integer.MAX_VALUE,0,0,10),
                new Sphere(Integer.MIN_VALUE,0,0,1)}).cardinality()==2);
        System.out.println("WorldCheck: W001-W050, 240 deterministic trials and boundary checks passed");
    }
}
