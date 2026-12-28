package io.pulseguard.lab;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.*;
import java.util.zip.*;
import static io.pulseguard.lab.NetworkKernels.*;

public final class NetworkCheck {
    private static final Random random = new Random(708172124);
    private static int checks;
    private static void ok(boolean b) {if (!b) throw new AssertionError("case " + checks); checks++;}
    private interface Attempt { void run() throws Exception; }
    private static void reject(Attempt a) {
        try {a.run();} catch (IllegalArgumentException|IndexOutOfBoundsException|IOException ex) {checks++;return;}
        catch (Exception ex) {throw new AssertionError(ex);}
        throw new AssertionError("expected invalid input");
    }
    private static byte[] var(int x) {
        var out = new ByteArrayOutputStream();
        while ((x & ~127) != 0) {out.write((x & 127) | 128); x >>>= 7;}
        out.write(x);
        return out.toByteArray();
    }
    public static void main(String[] args) throws Exception {

        for (int i = 0; i < 100000; i++) {
            int x = i < 10000 ? i : random.nextInt();
            byte[] bytes = var(x);
            long decoded = ContractCheck.forCase("N001").readVarInt(bytes, 0, bytes.length);
            ok((int) decoded == x && decoded >>> 32 == bytes.length);
        }
        reject(() -> ContractCheck.forCase("N001").readVarInt(new byte[]{-1}, 0, 1));
        reject(() -> ContractCheck.forCase("N001").readVarInt(new byte[]{-1,-1,-1,-1,-1}, 0, 5));
        {
            byte[] frames = {0,2,5,9,1,8,-128,1};
            for (int end = 0; end <= frames.length; end++) {
                var offsets = new ArrayList<Integer>();
                int at = ContractCheck.forCase("N002").scanFrames(frames, 0, end, 512, (p,n) -> offsets.add(p+n));
                ok(at == (end >= 6 ? 6 : end >= 4 ? 4 : end >= 1 ? 1 : 0));
                ok(offsets.equals(end >= 6 ? List.of(4,6) : end >= 4 ? List.of(4) : List.of()));
            }
            reject(() -> ContractCheck.forCase("N002").scanFrames(new byte[]{-1,-1,-1},0,3,100,(a,b)->{}));
            reject(() -> ContractCheck.forCase("N002").scanFrames(frames,0,frames.length,1,(a,b)->{}));
        }
        for (int i=0;i<1000;i++) {
            var s = new StringBuilder("API\n\u0000\ud83d\udca1");
            for(int j=0;j<80;j++)s.append((char) random.nextInt(65536));
            ok(ContractCheck.forCase("N003").utf8Length(s.toString()) == s.toString().getBytes(StandardCharsets.UTF_8).length);
        }
        for(int n : new int[]{0,1,127,128,16383,16384,2097151}) {
            byte[] data=new byte[n+4];data[4-1]=117;
            int start=ContractCheck.forCase("N004").prependFrame(data,4,n);
            ok(Arrays.equals(Arrays.copyOfRange(data,start,4),var(n)));
            ok(data[0]==0);
        }
        reject(() -> ContractCheck.forCase("N004").prependFrame(new byte[4],2,1));
        {
            Deflater df=new Deflater();
            try {
                for(int n:new int[]{0,1,100,65535}){
                    byte[] raw=new byte[n];random.nextBytes(raw);
                    ByteBuffer head=ByteBuffer.allocateDirect(n/2).put(raw,0,n/2).flip();
                    ByteBuffer tail=ByteBuffer.wrap(raw,n/2,n-n/2);
                    var out=new ByteArrayOutputStream();
                    ContractCheck.forCase("N005").deflateSlices(new ByteBuffer[]{head,tail},df,new byte[57],out);
                    try(var in=new InflaterInputStream(new ByteArrayInputStream(out.toByteArray()))){
                        ok(Arrays.equals(raw,in.readAllBytes()));
                    }
                }
            } finally {df.end();}
        }
        for(int trial=0;trial<200;trial++){
            var a=new TreeSet<Integer>();var b=new TreeSet<Integer>();
            for(int i=0;i<100;i++){a.add(random.nextInt(180));b.add(random.nextInt(180));}
            var removed=new ArrayList<Integer>();var added=new ArrayList<Integer>();
            ContractCheck.forCase("N006").watcherDelta(a.stream().mapToInt(i->i).toArray(),b.stream().mapToInt(i->i).toArray(),removed::add,added::add);
            ok(removed.equals(a.stream().filter(x->!b.contains(x)).toList()));
            ok(added.equals(b.stream().filter(x->!a.contains(x)).toList()));
            long[] words=random.longs(4).toArray();words[3]&=Long.MAX_VALUE;
            var fields=new ArrayList<Integer>();
            ok(ContractCheck.forCase("N007").dirtyMetadata(words,fields::add)==BitSet.valueOf(words).cardinality());
            ok(fields.equals(BitSet.valueOf(words).stream().boxed().toList()));
            short[] updates=new short[4098];
            for(int i=0;i<updates.length;i++)updates[i]=(short)(i&4095);
            int x0=trial==0?0:random.nextInt(16),z0=trial==0?0:random.nextInt(16),y0=trial==0?0:random.nextInt(16);
            int x1=trial==0?15:random.nextInt(x0,16),z1=trial==0?15:random.nextInt(z0,16),y1=trial==0?15:random.nextInt(y0,16);
            int[] dst=new int[updates.length];
            int used=ContractCheck.forCase("N009").sectionWindow(updates,x0,y0,z0,x1,y1,z1,dst),matched=0;
            for(int i=0;i<updates.length;i++){
                int x=updates[i]>>>8,y=updates[i]&15,z=(updates[i]>>>4)&15;
                if(x>=x0 && x<=x1 && y>=y0 && y<=y1 && z>=z0 && z<=z1)ok(dst[matched++]==i);
            }
            ok(matched==used);
        }
        reject(()->ContractCheck.forCase("N009").sectionWindow(new short[]{4096},0,0,0,15,15,15,new int[1]));
        reject(()->ContractCheck.forCase("N009").sectionWindow(new short[0],5,0,0,4,0,0,new int[0]));
        {
            byte[][] sky=new byte[64][];sky[63]=new byte[2048];sky[63][2047]=15;sky[8]=new byte[2048];
            ok(ContractCheck.forCase("N008").lightMasks(sky,-1L).equals(new LightMasks(Long.MIN_VALUE,256)));
            ok(ContractCheck.forCase("N008").lightMasks(sky,0).equals(new LightMasks(0,0)));
            reject(()->ContractCheck.forCase("N008").lightMasks(new byte[][]{new byte[1]},1));
            UUID[] ids=new UUID[333];byte[] out=new byte[16*333+3];var ref=ByteBuffer.allocate(out.length);
            ref.position(3);
            for(int i=0;i<ids.length;i++){
                ids[i]=new UUID(random.nextLong(),random.nextLong());
                ref.putLong(ids[i].getMostSignificantBits()).putLong(ids[i].getLeastSignificantBits());
            }
            ok(ContractCheck.forCase("N010").writeUuids(ids,out,3)==out.length && Arrays.equals(out,ref.array()));
        }

        {
            byte[] expanded=new byte[4096], packet=new byte[2049];
            for(int i=0;i<expanded.length;i++)expanded[i]=(byte)random.nextInt(16);
            ContractCheck.forCase("N011").packLight(expanded,packet,1);
            for(int i=0;i<expanded.length;i++)ok((packet[1+(i/2)]>>>((i&1)*4)&15)==expanded[i]);
            expanded[233]=17;
            reject(()->ContractCheck.forCase("N011").packLight(expanded,packet,1));
        }
        for(int run=0;run<120;run++){
            byte[] a=new byte[16384],b=new byte[16384];
            int l=128,r=-1,t=128,bot=-1;
            for(int j=0;j<run;j++){
                int x=random.nextInt(128), y=random.nextInt(128);
                l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);bot=Math.max(bot,y);
                b[x+y*128]=1;
            }
            ok(Objects.equals(ContractCheck.forCase("N012").mapDamage(a,b),run==0?null:new Rectangle(l,t,r-l+1,bot-t+1)));
        }
        {
            MovementBase base=ContractCheck.forCase("N013").movementBase(-0.25,0.5,1.0);
            for(int i=-33000;i<=33000;i++){
                long got=base.delta(-0.25+i/4096.0,0.5-1/4096.0,1.0);
                if(i < -32768||i>32767)ok(got==-1);
                else ok((short)(got>>32)==i && (short)(got>>16)==-1 && (short)got==0 && got>=0);
            }
            reject(()->ContractCheck.forCase("N013").movementBase(Double.NaN,0,0));
        }
        for(int run=0;run<250;run++){
            double[] xs=random.doubles(128,-10,10).sorted().toArray();
            double[] ys=random.doubles(128,-10,10).toArray(),zs=random.doubles(128,-10,10).toArray();
            double radius=run/10.0;
            var ref=new ArrayList<Integer>();var actual=new ArrayList<Integer>();
            for(int j=0;j<128;j++)if(xs[j]*xs[j]+ys[j]*ys[j]+zs[j]*zs[j]<radius*radius)ref.add(j);
            ContractCheck.forCase("N014").nearbyReceivers(xs,ys,zs,0,0,0,radius,actual::add);
            ok(ref.equals(actual));
            int[] sizes=random.ints(80,0,24).toArray();
            var barriers=new BitSet();for(int i=0;i<80;i+=7)barriers.set(i);
            int[] offset={0};
            ContractCheck.forCase("N015").gatherRanges(sizes,barriers,32,5,(p,n)->{
                ok(p==offset[0] && n<=5 && n>0 && Arrays.stream(sizes,p,p+n).sum()<=32);
                ok(barriers.get(p,p+n-1).isEmpty());
                offset[0]+=n;
            });
            ok(offset[0]==80);
        }
        {
            long[] old={0,1,2,3,4}, now={0,2,2,3,5};
            var out=new ArrayList<Integer>();int[] reads={0};
            ok(ContractCheck.forCase("N016").slotChanges(old,now, i->{reads[0]++;return i;},i->i==1?8:i,Objects::equals,out::add)==1);
            ok(reads[0]==2 && out.equals(List.of(1)));
            int[] variants={1,0,-1,1,0,2,1};int[] made={0};
            var sends=new ArrayList<String>();
            ContractCheck.forCase("N017").broadcastVariants(variants,3,i->{made[0]++;return "v"+i;},(viewer,p)->sends.add(viewer+p));
            ok(made[0]==3 && sends.equals(List.of("0v1","1v0","3v1","4v0","5v2","6v1")));
        }
        for(int trial=0;trial<200;trial++){
            BitSet bits=BitSet.valueOf(random.longs(3).toArray());
            String input="0123456789".repeat(15);
            char[] ref=input.toCharArray();for(int i=0;i<ref.length;i++)if(bits.get(i))ref[i]='#';
            ok(ContractCheck.forCase("N018").maskRuns(input,bits).equals(new String(ref)));
            byte[][] parts=new byte[40][];var combined=new ByteArrayOutputStream();
            for(int i=0;i<parts.length;i++){
                parts[i]=new byte[random.nextInt(20)];random.nextBytes(parts[i]);combined.write(parts[i]);
            }
            byte[] written=ContractCheck.forCase("N019").encodeSections(40,i->parts[i].length,800,(i,d,p,end)->{
                System.arraycopy(parts[i],0,d,p,end-p);return end;
            });
            ok(Arrays.equals(written,combined.toByteArray()));
            int[][] groups=new int[5][];var first=new LinkedHashSet<Integer>();
            for(int i=0;i<groups.length;i++){
                groups[i]=random.ints(32,0,56).toArray();for(int id:groups[i])first.add(id);
            }
            BitSet scratch=new BitSet();int[] ids=new int[56];
            int n=ContractCheck.forCase("N020").uniqueAudience(groups,ids,scratch);
            ok(scratch.isEmpty() && Arrays.equals(Arrays.copyOf(ids,n),first.stream().mapToInt(i->i).toArray()));
        }
        reject(()->ContractCheck.forCase("N019").encodeSections(3,i->2,4,(i,d,p,end)->end));
        reject(()->ContractCheck.forCase("N019").encodeSections(3,i->2,8,(i,d,p,end)->p));

        for(int n=0;n<100;n++){
            StringBuilder value=new StringBuilder("\0Hello\ud83d\udca1");
            for(int i=0;i<n;i++)value.append((char)random.nextInt(65536));
            var raw=new ByteArrayOutputStream();var writer=new DataOutputStream(raw);
            writer.writeUTF(value.toString());
            byte[] dst=new byte[raw.size()+4];
            int end=ContractCheck.forCase("N021").writeModifiedUtf(value.toString(),dst,4);
            ok(end==dst.length && Arrays.equals(Arrays.copyOfRange(dst,4,end),raw.toByteArray()));
            raw.reset();
            writer.writeByte(9);writer.writeUTF("tag");writer.writeByte(3);writer.writeInt(n);
            int[] ints=random.ints(n).toArray();
            for(int x:ints)writer.writeInt(x);
            writer.writeByte(8);writer.writeUTF("txt");writer.writeUTF(value.toString());writer.writeByte(0);
            var data=raw.toByteArray();
            ok(ContractCheck.forCase("N022").skipTagPayload(data,0,data.length,10,2)==data.length);
            reject(()->ContractCheck.forCase("N022").skipTagPayload(data,0,data.length-1,10,2));
            reject(()->ContractCheck.forCase("N022").skipTagPayload(data,0,data.length,10,1));
            int[] slice=new int[n-n/3];
            ContractCheck.forCase("N023").intArraySlice(data,7,n/3,slice.length,slice,0);
            ok(Arrays.equals(Arrays.copyOfRange(ints,n/3,n),slice));
            var a=random.ints(n,0,15).boxed().toList();var b=random.ints(20,0,15).boxed().toList();
            ok(ContractCheck.forCase("N024").matchScalars(a,b)==(a.isEmpty()?b.isEmpty():a.stream().allMatch(b::contains)));
        }
        reject(()->ContractCheck.forCase("N021").writeModifiedUtf("\u5000".repeat(30000),new byte[2],0));
        reject(()->ContractCheck.forCase("N022").skipTagPayload(new byte[]{0,0,0,0,1},0,5,9,1));
        reject(()->ContractCheck.forCase("N022").skipTagPayload(new byte[]{127,-1,-1,-1},0,4,12,0));
        {
            Function<Object,Object> lookup=ContractCheck.forCase("N025").directTagPath("array",-1,"k");
            var child=Map.of("k",7,"unchanged",2);
            Map<String,Object> root=Map.of("array",List.of(Map.of(),child),"obj",child);
            ok(lookup.apply(root).equals(7) && lookup.apply(Map.of("array",List.of()))==null);
            reject(()->ContractCheck.forCase("N025").directTagPath("a",1.25));
            var combined=ContractCheck.forCase("N026").mergeTags(root,Map.of("obj",Map.of("k",9)));
            ok(combined.get("array")==root.get("array"));
            ok(combined.get("obj").equals(Map.of("k",9,"unchanged",2)) && child.get("k")==7);
            ok(ContractCheck.forCase("N026").mergeTags(root,Map.of("obj",Map.of("k",7)))==root);
            ok(Arrays.equals((byte[])ContractCheck.forCase("N027").collectTagList(new Byte[]{1,2}),new byte[]{1,2}));
            ok(Arrays.equals((int[])ContractCheck.forCase("N027").collectTagList(new Integer[]{4,-1}),new int[]{4,-1}));
            ok(Arrays.equals((long[])ContractCheck.forCase("N027").collectTagList(new Long[]{4L,-1L}),new long[]{4,-1}));
            ok(ContractCheck.forCase("N027").collectTagList(new Object[]{1,2L}).equals(List.of(1,2L)));
            for(char c:" \"'[].{}".toCharArray())ok(ContractCheck.forCase("N028").unquotedKeyEnd("_key"+c+"suffix",1)==4);
            ok(ContractCheck.forCase("N028").unquotedKeyEnd("lower-大_3",0)=="lower-大_3".length());
        }
        for(int trial=0;trial<100;trial++){
            int[][] tags=new int[40][];
            for(int i=0;i<tags.length;i++)tags[i]=random.ints(14,0,63).distinct().toArray();
            TagRows rows=ContractCheck.forCase("N029").invertTags(64,tags);
            for(int h=0;h<64;h++){
                int cursor=rows.starts()[h];
                for(int group=0;group<tags.length;group++)for(int id:tags[group]){
                    if(id==h)ok(rows.tags()[cursor++]==group);
                }
                ok(cursor==rows.starts()[h+1]);
            }
            int[] ids=random.ints(40,0,Integer.MAX_VALUE).distinct().toArray();
            Integer[] values=Arrays.stream(ids).map(x->~x).boxed().toArray(Integer[]::new);
            IntFunction<Integer> pages=ContractCheck.forCase("N030").registryPages(ids,values);
            for(int id:ids)ok(pages.apply(id)==~id);
            ok(pages.apply(-1)==null && pages.apply(Integer.MAX_VALUE)==null);
        }
        reject(()->ContractCheck.forCase("N030").registryPages(new int[]{1,1},new String[]{"a","b"}));

        {
            String[] proto={"x","c","d"},over={"y",null};
            var view=ContractCheck.forCase("N031").componentView(proto,new int[]{0,2},over);
            proto[1]="z";over[0]=null;
            ok(view.apply(0).equals("y") && view.apply(1).equals("c") && view.apply(2)==null);
            reject(()->ContractCheck.forCase("N031").componentView(proto,new int[]{1,1},over));
            int[] calls={0};
            var rows=ContractCheck.forCase("N033").registryPayloads(Arrays.asList(null,"core:1","core:2","other"),Set.of("core:1"),
                    i->{calls[0]++;return i;});
            ok(calls[0]==3 && rows.equals(List.of(Optional.of(0),Optional.empty(),Optional.of(2),Optional.of(3))));
            for(String s:List.of("",":",":a","a:b","_x.y:z/a-1","z/a:b","a:b:c","A","x#","a","世界","a:\0")){
                int split=s.indexOf(':');
                boolean valid=(split<0 || s.substring(0,split).matches("[a-z0-9_.-]*"))
                        && s.substring(split+1).matches("[a-z0-9_./-]*");
                ok(ContractCheck.forCase("N034").identifierBoundary(s)==(valid?split:-2));
            }
            var extreme=ContractCheck.forCase("N035").holderRuns(new int[]{0,1,2,Integer.MAX_VALUE});
            ok(!extreme.test(-1) && extreme.test(Integer.MAX_VALUE) && !extreme.test(3));
        }
        for(int trial=0;trial<150;trial++){
            BitSet present=BitSet.valueOf(random.longs(2).toArray());
            int[] order=new int[128];
            int n=ContractCheck.forCase("N032").patchOrder(present,128,order);
            ok(n==present.cardinality());
            for(int i=0;i<128;i++){
                ok(present.get(order[i])==(i<n));
                if(i!=0 && i!=n)ok(order[i]>order[i-1]);
            }
            IntPredicate has=ContractCheck.forCase("N035").holderRuns(present.stream().toArray());
            for(int i=0;i<=128;i++)ok(has.test(i)==present.get(i));
            int[][] graph=new int[25][];
            for(int i=0;i<25;i++)graph[i]=random.ints(random.nextInt(4),0,25).toArray();
            var reachable=new ArrayList<Integer>();reachable.add(0);
            for(int i=0;i<reachable.size();i++)for(int node:graph[reachable.get(i)])
                if(!reachable.contains(node))reachable.add(node);
            int[] direct=new int[25],reverse=new int[25];
            int size=ContractCheck.forCase("N036").commandOrder(graph,0,direct,reverse);
            ok(size==reachable.size());
            for(int i=0;i<25;i++)ok(direct[i]==reachable.indexOf(i));
            for(int i=0;i<size;i++)ok(reverse[i]==reachable.get(i));
            boolean[][] connected=new boolean[25][25];
            for(int i=0;i<25;i++)for(int j:graph[i])connected[i][j]=true;
            for(int k=0;k<25;k++)for(int i=0;i<25;i++)for(int j=0;j<25;j++)connected[i][j]|=connected[i][k]&&connected[k][j];
            boolean dag=true;
            for(int i=0;i<25;i++)dag&=!connected[i][i];
            ok(ContractCheck.forCase("N037").acyclicLinks(graph,direct,reverse)==dag);
            String[] literals={"","a","a","ac","acx","b","c","e","\uffff","\uffffy"};
            for(String p:List.of("","a","ac","d","x","\uffff","aa")){
                long range=ContractCheck.forCase("N038").literalRange(literals,p);
                int from=(int)(range>>>32),to=(int)range;
                ok(Arrays.asList(literals).subList(from,to).equals(Arrays.stream(literals).filter(s->s.startsWith(p)).toList()));
            }
            int[] scores=random.ints(120,-20,21).toArray();
            scores[2]=Integer.MIN_VALUE;scores[3]=Integer.MAX_VALUE;
            int[] domain=new int[43];
            for(int i=0;i<=40;i++)domain[i]=i-20;
            domain[41]=Integer.MIN_VALUE;domain[42]=Integer.MAX_VALUE;
            ScoreRanks ranking=ContractCheck.forCase("N039").scoreRanks(domain,scores);
            for(int r=0;r<48;r++){
                int id=random.nextInt(scores.length);
                int p=domain[random.nextInt(domain.length)];
                scores[id]=p;
                ranking.update(id,p);
                ok(ranking.rank(id)==1+Arrays.stream(scores).filter(s->s>p).count());
            }
            reject(()->ranking.update(0,21));
            int[] teams=random.ints(40,-1,6).toArray();
            var seen=new ArrayList<Integer>();
            ContractCheck.forCase("N040").teamRosters(teams,(team,list)->{
                seen.add(team);
                ok(list.equals(java.util.stream.IntStream.range(0,teams.length).filter(i->teams[i]==team).boxed().toList()));
            });
            ok(seen.equals(Arrays.stream(teams).filter(t->t>=0).distinct().boxed().toList()));
        }

        {
            Random rng=new Random(41);
            for(int trial=0;trial<500;trial++){
                int[] before=rng.ints(rng.nextInt(40),0,32).distinct().toArray();
                int[] after=rng.ints(rng.nextInt(40),0,32).distinct().toArray();
                int[][] lcs=new int[before.length+1][after.length+1];
                for(int i=0;i<before.length;i++)for(int j=0;j<after.length;j++)
                    lcs[i+1][j+1]=before[i]==after[j]?1+lcs[i][j]:Math.max(lcs[i][j+1],lcs[i+1][j]);
                int[] rows=ContractCheck.forCase("N041").stableRecipeRows(before,after);
                ok(rows.length==lcs[before.length][after.length]);
                int cursor=0, last=-1;
                for(int row:rows){
                    ok(row>last && row<after.length);
                    while(cursor<before.length && before[cursor]!=after[row])cursor++;
                    ok(cursor<before.length);
                    cursor++;
                    last=row;
                }
            }
            reject(()->ContractCheck.forCase("N041").stableRecipeRows(new int[]{3,3},new int[]{1}));
            reject(()->ContractCheck.forCase("N041").stableRecipeRows(new int[]{1},new int[]{3,3}));
            reject(()->ContractCheck.forCase("N041").stableRecipeRows(new int[]{1},new int[]{-1}));
        }
        for(int mask=0;mask<512;mask++){
            int[][] slots=new int[3][];
            for(int i=0;i<3;i++){
                int bits=mask>>>(i*3);
                slots[i]=java.util.stream.IntStream.range(0,3).filter(x->(bits & (1<<x))!=0).toArray();
            }
            var test=ContractCheck.forCase("N043").advancementTest(slots);
            for(long done=0;done<8;done++){
                boolean expected=true;
                for(int[] row:slots){
                    boolean any=false;
                    for(int bit:row)any|=(done&(1L<<bit))!=0;
                    expected&=any;
                }
                ok(expected==test.test(done));
            }
        }
        ok(!ContractCheck.forCase("N043").advancementTest(new int[0][]).test(-1L));
        ok(ContractCheck.forCase("N043").advancementTest(new int[][]{{63}}).test(Long.MIN_VALUE));
        {
            var ids=new ArrayList<Integer>();
            ContractCheck.forCase("N042").recipeDisplays(new int[][]{{1,2},{3},{4},{5,6}},BitSet.valueOf(new long[]{13}),
                    BitSet.valueOf(new long[]{9}),(id,highlight)->ids.add(highlight?-id:id));
            ok(ids.equals(List.of(-1,-2,4,-5,-6)));
            reject(()->ContractCheck.forCase("N044").dirtyAncestors(new int[]{0},new int[]{0}));
        }
        for(int i=0;i<150;i++){
            int[] parents=new int[150];
            for(int k=0;k<parents.length;k++)parents[k]=random.nextInt(k+1)-1;
            int[] dirty=random.ints(30,0,150).toArray();var expected=new BitSet();
            for(int id:dirty)for(int k=id;k>=0;k=parents[k])expected.set(k);
            ok(ContractCheck.forCase("N044").dirtyAncestors(parents,dirty).equals(expected));
            int[] styles=random.ints(i,0,4).toArray();
            int[] emitted={0};
            ContractCheck.forCase("N045").styleRuns(styles,(p,n)->{
                ok(p==emitted[0] && n>0);
                if(p>0)ok(styles[p-1]!=styles[p]);
                for(int k=p;k<p+n;k++)ok(styles[k]==styles[p]);
                emitted[0]+=n;
            });
            ok(emitted[0]==styles.length);
        }
        for(String s:List.of("","ABC","\ud83d\udca1x\udfff","中a","\ud800a\ud801\udc00")){
            for(int n=0;n<=s.length()+1;n++){
                int count=s.codePointCount(0,s.length());
                ok(ContractCheck.forCase("N046").suffixStart(s,n)==s.offsetByCodePoints(s.length(),-Math.min(count,n)));
            }
        }
        {
            var render=ContractCheck.forCase("N047").translation("%% %2$s/%s/%s: %1$s");
            for(int i=0;i<100;i++){
                String[] args1={"a"+i,"b"+i};
                ok(render.apply(args1).equals(String.format(Locale.ROOT,"%% %2$s/%s/%s: %1$s",(Object[])args1)));
            }
            reject(()->ContractCheck.forCase("N047").translation("%0$s"));reject(()->ContractCheck.forCase("N047").translation("%d"));reject(()->ContractCheck.forCase("N047").translation("%"));
            int[] calls={0};
            var bind=ContractCheck.forCase("N048").macroArguments(new String[]{"x","y","x","x"});
            ok(Arrays.equals(bind.apply(s->{calls[0]++;return s+"1";}),new String[]{"x1","y1","x1","x1"}));
            ok(calls[0]==2);
            for(String s:List.of("","a\n\t\r\f\b","x\0\"\\","\u2028\u2029","\ud83d\udca1\u4e2d")){
                String escaped=s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r")
                        .replace("\t","\\t").replace("\f","\\f").replace("\b","\\b")
                        .replace("\0","\\u0000").replace("\u2028","\\u2028").replace("\u2029","\\u2029");
                int len=escaped.getBytes(StandardCharsets.UTF_8).length+2;
                ok(ContractCheck.forCase("N049").jsonLiteralFits(s,len) && !ContractCheck.forCase("N049").jsonLiteralFits(s,len-1));
            }
            ok(!ContractCheck.forCase("N049").jsonLiteralFits("\ud800",10));
            String[] labels={"root","a","b","c","d","e"};
            int[][] tree={{1,2,3},{4,5},{},{},{},{}};
            for(int n=0;n<12;n++){
                String expected="rootadebc";
                ok(ContractCheck.forCase("N050").boundedText(labels,tree,0,n,new int[6],new int[6]).equals(expected.substring(0,Math.min(expected.length(),n))));
            }
            reject(()->ContractCheck.forCase("N050").boundedText(new String[]{"a"},new int[][]{{0}},0,2,new int[1],new int[1]));
            reject(()->ContractCheck.forCase("N050").boundedText(new String[]{"",""},new int[][]{{1,1},{}},0,2,new int[2],new int[2]));
        }
        System.out.println("NetworkCheck passed assertions = " + checks);
    }
}
