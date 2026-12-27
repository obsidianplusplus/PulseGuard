import java.io.*;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.*;
import net.minecraft.world.Container;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;

/** Run once with the original Paper classes, then with -javaagent. Compare every line printed by emit(). */
public final class Real {
    static final Map<String,java.security.MessageDigest> digest=new TreeMap<>();
    static final Map<String,Integer> count=new TreeMap<>();
    static void emit(String key,String row)throws Exception{
        if(!digest.containsKey(key))digest.put(key,java.security.MessageDigest.getInstance("SHA-256"));
        digest.get(key).update((row+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        count.merge(key,1,Integer::sum);
    }
    static final PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out),true);
    public static void main(String[] args) {
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            out.println("Bootstrapped registries");
            run();
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace(out);System.exit(1);
        }
    }
    static void run() throws Exception {
        try { Items.STONE.builtInRegistryHolder().getClass().getMethod("bindComponents",DataComponentMap.class)
                .invoke(Items.STONE.builtInRegistryHolder(),DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE,64).build());
                out.println("Fixture binds MAX_STACK_SIZE=64 to stone in memory");
        } catch(NoSuchMethodException ignored){}
        BlockPos pos=BlockPos.ZERO;
        HopperBlockEntity h=new HopperBlockEntity(pos,Blocks.HOPPER.defaultBlockState());
        Method full=HopperBlockEntity.class.getDeclaredMethod("getFullState",HopperBlockEntity.class);
        full.setAccessible(true);
        for(int i=0;i<1024;i++){
            int k=i;
            for(int j=0;j<5;j++,k>>>=2){
                int amount=new int[]{0,3,64,80}[k&3];
                h.setItem(j, amount==0?ItemStack.EMPTY:new ItemStack(Items.STONE,amount));
                if(amount!=0)h.getItem(j).setCount(amount);
            }
            emit("slot",i+" "+full.invoke(null,h));
        }
        var move=HopperBlockEntity.class.getDeclaredMethod("tryMoveInItem",Container.class,Container.class,ItemStack.class,int.class,Direction.class);
        move.setAccessible(true);
        for(var dest:List.of(new ChestBlockEntity(pos,Blocks.CHEST.defaultBlockState()),
                new BarrelBlockEntity(pos,Blocks.BARREL.defaultBlockState()),
                new TrappedChestBlockEntity(pos,Blocks.TRAPPED_CHEST.defaultBlockState()),
                new ShulkerBoxBlockEntity(pos,Blocks.SHULKER_BOX.defaultBlockState()),
                new DispenserBlockEntity(pos,Blocks.DISPENSER.defaultBlockState()),
                new DropperBlockEntity(pos,Blocks.DROPPER.defaultBlockState()))){
            for(int amount:new int[]{1,3,60,3}){
                var left=(ItemStack)move.invoke(null,h,dest,new ItemStack(Items.STONE,amount),0,null);
                emit("move",dest.getClass().getSimpleName()+" "+amount+" "+left.getCount()+" "+dest.getItem(0).getCount());
            }
        }
        var wire=Blocks.REDSTONE_WIRE;
        Method links=wire.getClass().getDeclaredMethod("getConnectionState",BlockGetter.class,BlockState.class,BlockPos.class);
        links.setAccessible(true);
        int n=0;
        for(int mask=0;mask<16;mask++){
            int connected=mask;
            BlockGetter world=(BlockGetter)Proxy.newProxyInstance(Real.class.getClassLoader(),new Class<?>[]{BlockGetter.class},(o,method,a)->{
                if(method.getName().equals("getBlockState")){
                    BlockPos p=(BlockPos)a[0];
                    if(p.getY()==0&&((p.getX()==1&&(connected&1)!=0)||(p.getX()==-1&&(connected&2)!=0)
                        ||(p.getZ()==1&&(connected&4)!=0)||(p.getZ()==-1&&(connected&8)!=0)))return wire.defaultBlockState();
                    return Blocks.AIR.defaultBlockState();
                }
                return method.invoke(EmptyBlockGetter.INSTANCE,a);
            });
            for(BlockState state:wire.getStateDefinition().getPossibleStates()){
                emit("links",(n++)+" "+links.invoke(wire,world,state,pos));
            }
        }
        digest.forEach((k,v)->out.println("RESULT "+k+" "+count.get(k)+" "+HexFormat.of().formatHex(v.digest())));
        out.println("ACTIVE hopper="+System.getProperty("pulseguard.core.hopper")+" wire="+System.getProperty("pulseguard.core.wire")+" errors="+System.getProperty("pulseguard.core.errors"));
        out.println("OK");
    }
}
