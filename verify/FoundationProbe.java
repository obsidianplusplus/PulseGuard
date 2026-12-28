import java.util.*;
import java.io.*;
import java.lang.reflect.*;
import net.minecraft.core.*;
import net.minecraft.util.*;
import net.minecraft.util.random.*;
import net.minecraft.world.ticks.*;

/** No server bootstrap. Run on the same Paper build twice with and without the startup component. */
public final class FoundationProbe {
    public static void main(String[] args)throws Exception{
        Random r=new Random(9384312);
        try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            for(int w=0;w<15;w++)for(int h=1;h<10;h++)for(int d=1;d<8;d++){
                Cursor3D c=new Cursor3D(-5,3,-8,w-6,2+h,d-9);int i=0;
                while(c.advance()){
                    out.writeInt(c.nextX());out.writeInt(c.nextY());out.writeInt(c.nextZ());out.writeInt(c.getNextType());i++;
                }
                if(c.advance() || i!=w*h*d)throw new AssertionError();
            }
            for(int i=0;i<150000;i++){
                long v=i<192?(1L<<(i/3))+(i%3)-1:r.nextLong();
                int n=(int)v;
                out.writeLong(SectionPos.blockToSection(v));
                out.writeInt(Mth.log2(n));out.writeInt(Mth.ceillog2(n));
                out.writeInt(Mth.smallestEncompassingPowerOfTwo(n));
                out.writeDouble(Mth.wrapDegrees(Double.longBitsToDouble(v)));
                out.writeFloat(Mth.wrapDegrees(Float.intBitsToFloat(n)));
                out.writeInt(ARGB.average(n,r.nextInt()));
            }
            String pool="§k§r§cfaz01\t\n\r\u000b\f\u0085\u2028\u2029\u0000\u007f\ud800\udfff界";
            for(int i=0;i<10000;i++){
                StringBuilder s=new StringBuilder();
                for(int j=0;j<i%40;j++)s.append(pool.charAt(r.nextInt(pool.length())));
                String v=s.toString();
                out.writeInt(StringUtil.lineCount(v));
                out.writeBoolean(StringUtil.endsWithNewLine(v));
                out.writeUTF(StringUtil.stripColor(v));
                out.writeUTF(StringUtil.filterText(v,false));out.writeUTF(StringUtil.filterText(v,true));
            }
            var a=NonNullList.<Integer>create();
            var fixed=NonNullList.withSize(128,5);
            for(int i=0;i<128;i++){a.add(i);fixed.set(i,i);}
            a.clear();fixed.clear();out.writeInt(a.size());out.writeInt(fixed.hashCode());
            var queue=new ArrayListDeque<Integer>(7);
            for(int i=0;i<5000;i++){
                if(i%3==0)queue.addFirst(i);
                else queue.addLast(i);
                if(i%7!=0)out.writeInt(queue.removeFirst());
                out.writeInt(queue.get(i%queue.size()));
            }
            for(Integer v:queue)out.writeInt(v);
            var types=new ClassInstanceMultiMap<Number>(Number.class);
            for(int i=0;i<500;i++){
                if(i==200)types.find(Integer.class);
                if((i&1)==0)types.add(i);else types.add((double)i);
                if(i%3==0)out.writeBoolean(types.remove(i));
            }
            out.writeInt(types.size());out.writeInt(types.find(Integer.class).size());
            var ticks=new LevelChunkTicks<String>();var pos=new BlockPos(-1,70,21);
            for(int i=0;i<3;i++){
                out.writeBoolean(ticks.hasScheduledTick(pos,"test"));
                out.writeUTF(ticks.pack(4).toString());
                ticks.schedule(new ScheduledTick<>("test",pos,20L+i,(long)i));pos=pos.above();
            }
            Class<?> selector=Class.forName("net.minecraft.util.random.WeightedList$Compact");
            var ctor=selector.getDeclaredConstructor(List.class);ctor.setAccessible(true);
            var get=selector.getDeclaredMethod("get",int.class);get.setAccessible(true);
            int samples=0;
            for(int n:new int[]{2,15,16,17,32,65,257}){
                var choices=new ArrayList<Weighted<Integer>>();int total=0;
                for(int i=0;i<n;i++){
                    int w=i%5==0?0:r.nextInt(35)+1;
                    total+=w;choices.add(new Weighted<>(i,w));
                }
                Object obj=ctor.newInstance(choices);
                for(int index=0;index<total;index++){out.writeInt((int)get.invoke(obj,index));samples++;}
            }
            System.out.println("cursors=945 packed+math+colors=150000 text=10000 queue=5000 weights="+samples+" inventory+ticks+types=PASS");
            System.out.println("foundation="+Integer.getInteger("pulseguard.core.foundation",0));
        }
    }
}
