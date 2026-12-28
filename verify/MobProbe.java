import java.util.*;
import java.util.function.*;
import java.io.*;
import java.lang.reflect.Method;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.component.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.sensing.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.pathfinder.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Runs only registry bootstrap. No worlds, server main or player data. */
public final class MobProbe {
    static final PrintStream out=new PrintStream(new FileOutputStream(FileDescriptor.out),true);
    static final Map<String,java.security.MessageDigest> digests=new TreeMap<>();
    static final Map<String,Integer> counts=new TreeMap<>();
    static void emit(String kind,String line)throws Exception{
        if(!digests.containsKey(kind))digests.put(kind,java.security.MessageDigest.getInstance("SHA-256"));
        digests.get(kind).update((line+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        counts.merge(kind,1,Integer::sum);
    }
    static Method method(Class<?> c,String name,Class<?>... args)throws Exception{
        Method m=c.getDeclaredMethod(name,args);m.setAccessible(true);return m;
    }
    static String vector(Vec3 v){
        return Long.toHexString(Double.doubleToLongBits(v.x))+" "+Long.toHexString(Double.doubleToLongBits(v.y))+" "+Long.toHexString(Double.doubleToLongBits(v.z));
    }
    public static void main(String[] a){
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            run(Boolean.parseBoolean(a[0]));
            digests.forEach((k,d)->out.println("RESULT "+k+" "+counts.get(k)+" "+HexFormat.of().formatHex(d.digest())));
            out.println("ACTIVE mob="+System.getProperty("pulseguard.core.mob")+" errors="+System.getProperty("pulseguard.core.errors"));
            System.exit(0);
        }catch(Throwable t){t.printStackTrace(out);System.exit(1);}
    }
    static void run(boolean patched)throws Exception{
        for(Item item:new Item[]{Items.STONE,Items.DIRT,Items.DIAMOND_SWORD,Items.AIR}){
            try { item.builtInRegistryHolder().getClass().getMethod("bindComponents",DataComponentMap.class)
                  .invoke(item.builtInRegistryHolder(),DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE,item==Items.DIAMOND_SWORD?1:64).build());
            }catch(NoSuchMethodException ignored){}
        }
        Random r=new Random(171928L);
        var sight=new Sensing(null);
        int slots=0;
        for(String key:new String[]{"seen","unseen"}){
            var field=Sensing.class.getDeclaredField(key);field.setAccessible(true);
            var set=(it.unimi.dsi.fastutil.ints.IntSet)field.get(sight);
            var array=set.getClass().getDeclaredField("key");array.setAccessible(true);
            slots+=((int[])array.get(set)).length;
            for(int i=-20;i<=400;i++)set.add(i);
            for(int i=-20;i<=400;i++)if(!set.contains(i))throw new AssertionError();
            sight.tick();if(!set.isEmpty())throw new AssertionError();
        }
        out.println("WORK sight-int-slots="+slots);
        var rank=patched?method(NearestLivingEntitySensor.class,"pulseguard$mob$rank",List.class,ToDoubleFunction.class):null;
        for(int size:new int[]{0,1,2,31,32,33,47,63,64,65,125,500,10000}){
            ArrayList<Integer> list=new ArrayList<>();
            for(int i=0;i<size;i++)list.add(i);
            Collections.shuffle(list,r);
            int[] calls={0};
            ToDoubleFunction<Integer> distance=x->{calls[0]++;return x%127==0?Double.NaN:x%17;};
            if(patched)rank.invoke(null,list,distance);
            else list.sort(Comparator.comparingDouble(distance));
            if(size==500)out.println("WORK rank-500-distance-calls="+calls[0]);
            emit("rank",list.toString());
        }
        for(double v:new double[]{-1,0,2,10.5,1000,1e9}){
            AttributeInstance attr=new AttributeInstance(Attributes.MAX_HEALTH,x->{});
            attr.setBaseValue(v);emit("attributes",Double.toString(attr.getValue()));
        }
        var search=method(PathFinder.class,"findPath",Node.class,List.class,float.class,int.class,float.class);
        for(int i=0;i<40;i++){
            var finder=new PathFinder(new WalkNodeEvaluator(),2);
            var list=new ArrayList<Map.Entry<Target,BlockPos>>();
            for(int k=0;k<1+i%7;k++){
                var b=new BlockPos(k+1,k%2,5-k);
                list.add(Map.entry(new Target(b.getX(),b.getY(),b.getZ()),b));
            }
            var path=(Path)search.invoke(finder,new Node(i,0,0),list,0f,(i&1)==0?0:100,1f);
            emit("path",path.getTarget()+" "+path.getNodeCount()+" "+path.canReach());
        }
        for(int n:new int[]{1,2,128,129,512}){
            BinaryHeap h=new BinaryHeap();
            for(int j=0;j<n;j++)h.insert(new Node(j,0,0));
            Node first=h.peek();h.clear();
            if(first!=h.peek()||h.getHeap().length!=0)throw new AssertionError();
            if(n==512){
                var raw=BinaryHeap.class.getDeclaredField("heap");raw.setAccessible(true);
                long held=Arrays.stream((Object[])raw.get(h)).filter(Objects::nonNull).count();
                out.println("WORK retained-in-512-heap="+held);
            }
            h.insert(new Node(1,0,0));
            emit("heap",n+" "+h.pop().x);
        }
        for(int i=0;i<1600;i++){
            int x=1+r.nextInt(18),y=1+r.nextInt(18),z=1+r.nextInt(27);
            int a=r.nextInt(x+1),b=r.nextInt(y+1),c=r.nextInt(z+1);
            var s=BitSetDiscreteVoxelShape.withFilledBounds(x,y,z,a,b,c,x-r.nextInt(x-a+1),y-r.nextInt(y-b+1),z-r.nextInt(z-c+1));
            emit("shape",Arrays.toString(s.storage.toLongArray()));
            for(int j=0;j<11;j++)s.fill(r.nextInt(x),r.nextInt(y),r.nextInt(z));
            for(Direction.Axis axis:Direction.Axis.values())for(int j=0;j<10;j++){
                int u=r.nextInt(x+2)-1,v=r.nextInt(y+2)-1;
                emit("columns",s.firstFull(axis,u,v)+" "+s.lastFull(axis,u,v));
            }
        }
        var hopper=new HopperBlockEntity(BlockPos.ZERO,Blocks.HOPPER.defaultBlockState());
        var intake=patched?method(HopperBlockEntity.class,"pulseguard$mob$intake",AABB.class,double.class,double.class,double.class,HopperBlockEntity.class):null;
        for(int i=0;i<25000;i++){
            var v=new Vec3(r.nextGaussian(),r.nextGaussian(),r.nextGaussian());
            var axis=i%7==0?Vec3.ZERO:new Vec3(r.nextGaussian(),r.nextGaussian(),r.nextGaussian());
            Vec3 result=v.projectedOn(axis);
            emit("project",vector(result)+" "+(result==axis));
            var box=new AABB(v,axis);
            double x=i%5==0?0:-1.0,y=i%3==0?0:1.0,z=i%7==0?-1.0:0;
            boolean hit=patched?(boolean)intake.invoke(null,box,x,y,z,hopper):box.move(x,y,z).intersects(hopper.getSuckAabb());
            emit("intake",Boolean.toString(hit));
        }
        var full=method(HopperBlockEntity.class,"isFullContainer",Container.class,Direction.class);
        for(int size:new int[]{0,1,5,27,54,55,100,379}){
            var inv=new SimpleContainer(size);
            for(int i=0;i<=size;i++){
                emit("capacity",size+" "+i+" "+full.invoke(null,inv,Direction.DOWN));
                if(i<size)inv.setItem(i,new ItemStack(Items.STONE,64));
            }
        }
        for(Item x:new Item[]{Items.STONE,Items.DIRT,Items.DIAMOND_SWORD,Items.AIR})
            for(Item y:new Item[]{Items.STONE,Items.DIRT,Items.DIAMOND_SWORD,Items.AIR})
                for(int n=0;n<=66;n++)emit("drop",Boolean.toString(ItemEntity.areMergable(new ItemStack(x,n),new ItemStack(y,1))));
    }
}
