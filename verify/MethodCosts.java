import net.minecraft.core.Cursor3D;
import net.minecraft.core.NonNullList;
import net.minecraft.util.StringUtil;
import net.minecraft.util.random.Weighted;
import java.lang.invoke.*;
import java.util.*;

/** CPU-only, seeded method probes. No Paper main, world, or network activity. */
public final class MethodCosts {
    static volatile int sink;
    interface Operation { int run(int n) throws Throwable; }
    static void measure(String label,int count,Operation task)throws Throwable {
        int hash=0;
        for(int i=0;i<8;i++)sink=task.run(count);
        long[] times=new long[11];
        for(int i=0;i<times.length;i++){
            long start=System.nanoTime();
            int result=task.run(count);
            times[i]=System.nanoTime()-start;
            sink=result;hash=hash*31+result;
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT,"%s n=%d ns/op=%.2f checksum=%d samplesNs=%s%n",
                label,count,times[5]/(double)count,hash,Arrays.toString(times));
    }
    public static void main(String[] args)throws Throwable{
        Random r=new Random(39420);
        int[] sides=r.ints(512,5,16).toArray();
        measure("cursor",3000,n->{
            int h=1;
            for(int i=0;i<n;i++){
                Cursor3D c=new Cursor3D(-2,2,3,sides[i&511],8,10);
                while(c.advance())h=31*h+c.nextX()+c.nextY()*3+c.nextZ()*17;
            }
            return h;
        });
        String[] lines=new String[128];
        for(int i=0;i<lines.length;i++)lines[i]="Player "+i+"\r\nScore: "+r.nextInt(25)+"\nWorld \u2028 tick "+i;
        measure("lines",80000,n->{
            int h=1;
            for(int i=0;i<n;i++)h=h*31+StringUtil.lineCount(lines[i&127]);
            return h;
        });
        var list=NonNullList.<Object>createWithCapacity(1024);
        Object tag=new Object();
        measure("fillClear1024",700,n->{
            int h=1;
            for(int i=0;i<n;i++){
                for(int j=0;j<1024;j++)list.add(tag);
                h=31*h+list.size();list.clear();
                h=31*h+list.size();
            }
            return h;
        });
        Class<?> sel=Class.forName("net.minecraft.util.random.WeightedList$Compact");
        var lookup=MethodHandles.privateLookupIn(sel,MethodHandles.lookup());
        MethodHandle pick=lookup.findVirtual(sel,"get",MethodType.methodType(Object.class,int.class))
                .asType(MethodType.methodType(Object.class,Object.class,int.class));
        var ctor=lookup.findConstructor(sel,MethodType.methodType(void.class,List.class));
        for(int size:new int[]{8,16,256}){
            var data=new ArrayList<Weighted<Integer>>();
            for(int i=0;i<size;i++)data.add(new Weighted<>(i,10));
            Object table=ctor.invoke(data);
            int[] tickets=r.ints(4096,0,size*10).toArray();
            measure("weight"+size,120000,n->{
                int h=1;
                for(int i=0;i<n;i++)h=h*31+(Integer)(Object)pick.invokeExact(table,tickets[i&4095]);
                return h;
            });
        }
    }
}
