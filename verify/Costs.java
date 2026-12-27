import io.netty.buffer.*;
import java.lang.invoke.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.VarLong;
import net.minecraft.world.level.pathfinder.*;
import net.minecraft.util.SimpleBitStorage;

/** Isolated method timings, never starts the server. Run in separate JVMs with and without Core. */
public final class Costs {
    static volatile int sink;
    interface Sample { int run(int n) throws Throwable; }
    static void measure(String label,int n,Sample sample)throws Throwable {
        int checksum=0;
        for(int i=0;i<8;i++)sink=sample.run(n);
        long[] ns=new long[11];
        for(int i=0;i<ns.length;i++){
            long t=System.nanoTime();
            sink=sample.run(n);
            ns[i]=System.nanoTime()-t;
            checksum=31*checksum+sink;
        }
        Arrays.sort(ns);
        System.out.printf(Locale.ROOT,"%s n=%d ns/op=%.2f checksum=%d samplesNs=%s%n",label,n,ns[5]/(double)n,checksum,Arrays.toString(ns));
    }
    public static void main(String[] args)throws Throwable {
        var lookup=MethodHandles.privateLookupIn(PathFinder.class,MethodHandles.lookup());
        var build=lookup.findVirtual(PathFinder.class,"reconstructPath",MethodType.methodType(Path.class,Node.class,BlockPos.class,boolean.class));
        var finder=new PathFinder(null,4096);
        var target=new BlockPos(7,3,15);
        Node end=null;
        for(int j=1;j<=1024;j++){
            Node next=new Node(j,0,0);next.cameFrom=end;end=next;
            if(j!=8 && j!=128 && j!=1024)continue;
            final Node last=end;
            measure("path-"+j,Math.max(384,480000/j),count->{
                int k=1;
                for(int i=0;i<count;i++){
                    Path p=(Path)build.invokeExact(finder,last,target,true);
                    k=31*k+p.getNode(i&(p.getNodeCount()-1)).x;
                }
                return k;
            });
        }
        Random random=new Random(5637);
        for(int width:new int[]{4,8,13}){
            var storage=new SimpleBitStorage(width,4096,random.ints(4096,0,1<<width).toArray());
            int[] dst=new int[4096];
            measure("unpack-"+width,4096,count->{
                int k=1;
                for(int i=0;i<count;i++){storage.unpack(dst);k=31*k+dst[i&4095];}
                return k;
            });
        }
        ByteBuf buf=Unpooled.buffer(32);
        for(int bits:new int[]{7,64}){
            long[] data=random.longs(4096).map(x->x>>>(64-bits)).toArray();
            measure("varlong-"+bits,600000,count->{
                int k=1;
                for(int i=0;i<count;i++){
                    buf.clear();VarLong.write(buf,data[i&4095]);k=31*k+buf.getByte(buf.writerIndex()-1)+buf.writerIndex();
                }
                return k;
            });
        }
        buf.release();
    }
}
