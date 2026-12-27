import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.world.phys.Vec2;
import net.minecraft.network.chat.TextColor;

/** Standalone allocation probe. Does not start the Minecraft server. */
public final class Workload {
    static volatile int sink;
    static final Object[] inputs=new Object[4096];
    static int sample(int n){
        int acc=1;
        for(int i=0;i<n;i++)acc=acc*31+inputs[i&4095].hashCode();
        sink=acc;
        return acc;
    }
    public static void main(String[] args) {
        var mem=(ThreadMXBean)ManagementFactory.getThreadMXBean();
        if(!mem.isThreadAllocatedMemorySupported())throw new UnsupportedOperationException();
        mem.setThreadAllocatedMemoryEnabled(true);
        Random random=new Random(12052026);
        for(int i=0;i<inputs.length;i++){
            inputs[i]=args[0].equals("color") ? TextColor.fromRgb(random.nextInt(1<<24)) :
                    new Vec2(Float.intBitsToFloat(random.nextInt()),Float.intBitsToFloat(random.nextInt()));
        }
        for(int j=0;j<12;j++)sample(250000);
        long[] b=new long[7];
        int checksum=0;
        int n=1000000;
        for(int j=0;j<b.length;j++){
            long start=mem.getCurrentThreadAllocatedBytes();
            checksum=sample(n);
            b[j]=mem.getCurrentThreadAllocatedBytes()-start;
        }
        System.out.println("subject="+args[0]+" n="+n+" hash="+checksum+" samples="+Arrays.toString(b));
        Arrays.sort(b);
        System.out.println("medianBytes="+b[3]+" transformations="+System.getProperty("pulseguard.core.scalar","0"));
    }
}
