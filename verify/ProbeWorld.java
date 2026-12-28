import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.lighting.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.structures.*;
import net.minecraft.world.ticks.ProtoChunkTicks;

/** Compare stdout lines beginning with RESULT in separate baseline and agent JVMs. */
public final class ProbeWorld {
    static final PrintStream out=new PrintStream(new FileOutputStream(FileDescriptor.out),true);
    static final Map<String,java.security.MessageDigest> hashes=new TreeMap<>();
    static final Map<String,Integer> counts=new TreeMap<>();
    static void emit(String k,Object value){
        try{
            if(!hashes.containsKey(k))hashes.put(k,java.security.MessageDigest.getInstance("SHA-256"));
            hashes.get(k).update((String.valueOf(value)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            counts.merge(k,1,Integer::sum);
        }catch(Exception e){throw new RuntimeException(e);}
    }
    public static void main(String[] args){
        try{
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            run();
            hashes.forEach((k,h)->out.println("RESULT "+k+" "+counts.get(k)+" "+HexFormat.of().formatHex(h.digest())));
            out.println("ACTIVE world="+System.getProperty("pulseguard.core.world")+" errors="+System.getProperty("pulseguard.core.errors"));
            System.exit(0);
        }catch(Throwable failure){failure.printStackTrace(out);System.exit(1);}
    }
    static void run()throws Exception {
        Random rng=new Random(1009237);
        Constructor<?> z=BiomeManager.class.getConstructors()[0];
        Class<?> target=z.getParameterTypes()[0];
        Object sampler=Proxy.newProxyInstance(target.getClassLoader(),new Class<?>[]{target},(obj,method,a)->{
            emit("W01",Arrays.toString(a));return null;
        });
        Method get=Arrays.stream(BiomeManager.class.getDeclaredMethods()).filter(m->m.getName().equals("getBiome")&&(m.getParameterCount()==3||m.getParameterCount()==1)).findFirst().orElseThrow();
        for(int i=0;i<80;i++){
            Object zoom=z.newInstance(sampler,rng.nextLong());
            for(int j=0;j<1000;j++){
                int x=rng.nextInt(),y=rng.nextInt(),w=rng.nextInt();
                if(get.getParameterCount()==3)get.invoke(zoom,x,y,w);else get.invoke(zoom,new BlockPos(x,y,w));
            }
        }
        Class<?> leaf=Class.forName("net.minecraft.world.level.biome.Climate$RTree$Leaf");
        Constructor<?> lc=leaf.getDeclaredConstructors()[0];lc.setAccessible(true);
        var temp=Climate.Parameter.point(0.3f);
        var pt=new Climate.ParameterPoint(temp,temp,temp,temp,temp,temp,146);
        Object climate=lc.newInstance(pt,"x");
        var dist=leaf.getSuperclass().getDeclaredMethod("distance",long[].class);dist.setAccessible(true);
        for(int i=0;i<10000;i++)emit("W02",dist.invoke(climate,rng.longs(7).toArray()));
        var sky=ChunkSkyLightSources.class;
        var set=sky.getDeclaredMethod("fill",int.class);set.setAccessible(true);
        var raw=sky.getDeclaredField("heightmap");raw.setAccessible(true);
        for(int h:new int[]{16,64,128,256,384,400,1024,2048,4096}){
            var columns=new ChunkSkyLightSources(LevelHeightAccessor.create(-64,h));
            BitStorage storage=(BitStorage)raw.get(columns);
            for(int i=0;i<200;i++){
                long[] words=storage.getRaw();
                for(int j=0;j<words.length;j++)words[j]=rng.nextLong();
                emit("W04",columns.getHighestLowestSourceY());
                set.invoke(columns,i==0?-65:rng.nextInt(h)-64);
                emit("W03",Arrays.toString(words));
                emit("W04",columns.getHighestLowestSourceY());
            }
        }
        var states=new PalettedContainer<>(Blocks.AIR.defaultBlockState(),Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
        var section=new LevelChunkSection(states,null);
        var samples=List.of(Blocks.AIR,Blocks.WHEAT,Blocks.WATER,Blocks.HAY_BLOCK,Blocks.WATER,Blocks.STONE,Blocks.LAVA,Blocks.CAVE_AIR);
        for(int i=0;i<8192;i++){
            int x=i&15,y=i>>>8&15,w=i>>>4&15;
            var current=samples.get(rng.nextInt(samples.size())).defaultBlockState();
            for(int j=0;j<2;j++){
                var prev=section.setBlockState(x,y,w,current,(i&1)==1);
                emit("W05",prev.toString()+section.hasOnlyAir()+section.isRandomlyTickingBlocks()+section.isRandomlyTickingFluids());
            }
            if((i&63)==0)states.count((block,count)->emit("W06",block.toString()+":"+count));
        }
        Class<?> spread=Class.forName("net.minecraft.world.level.material.FlowingFluid$SpreadContext");
        var sc=spread.getDeclaredConstructors()[0];sc.setAccessible(true);
        var hole=spread.getDeclaredMethod("isHole",BlockPos.class);hole.setAccessible(true);
        int[] reads={0};
        BlockGetter level=(BlockGetter)Proxy.newProxyInstance(ProbeWorld.class.getClassLoader(),new Class<?>[]{BlockGetter.class},(o,method,a)->{
            if(method.getName().equals("getBlockState")){
                reads[0]++;
                BlockPos p=(BlockPos)a[0];
                if(p.getY()==-1&&(p.getX()+p.getZ())%2==0)return Blocks.STONE.defaultBlockState();
                return Blocks.AIR.defaultBlockState();
            }
            return method.invoke(EmptyBlockGetter.INSTANCE,a);
        });
        for(var fluid:List.of(Fluids.WATER,Fluids.LAVA)){
            Object ctx=sc.newInstance(fluid,level,BlockPos.ZERO);
            for(int j=0;j<5;j++)for(int x=-7;x<=7;x++)for(int w=-7;w<=7;w++)
                emit("W07",hole.invoke(ctx,new BlockPos(x,0,w))+":"+reads[0]);
        }
        BlockState crop=Blocks.WHEAT.defaultBlockState(),chest=Blocks.CHEST.defaultBlockState();
        for(int i=0;i<256;i++){
            crop=crop.cycle(BlockStateProperties.AGE_7);
            chest=chest.cycle(BlockStateProperties.HORIZONTAL_FACING);
            emit("W08",crop.toString()+":"+chest);
        }
        List<StructurePiece> pieces=new ArrayList<>();
        var random=RandomSource.create(231104L);
        var ctor=Class.forName("net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces$MineShaftRoom").getDeclaredConstructor(
                int.class,RandomSource.class,int.class,int.class,MineshaftStructure.Type.class);
        ctor.setAccessible(true);
        for(int i=0;i<20;i++){
            pieces.add((StructurePiece)ctor.newInstance(i,random,i*3,i*5,MineshaftStructure.Type.NORMAL));
            var container=new PiecesContainer(pieces);
            emit("W10",container.calculateBoundingBox());
            for(int j=0;j<200;j++)emit("W09",container.isInsidePiece(new BlockPos(rng.nextInt(70),rng.nextInt(15)+45,rng.nextInt(115))));
        }
        Class<?> palette=Class.forName("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate$Palette");
        var ctor2=palette.getDeclaredConstructor(List.class);ctor2.setAccessible(true);
        var blocks=palette.getDeclaredMethod("blocks",Block.class);blocks.setAccessible(true);
        Object pal=ctor2.newInstance(List.of());
        for(var b:samples){
            Object first=blocks.invoke(pal,b);
            for(int n=0;n<10;n++)emit("W11",first==blocks.invoke(pal,b));
        }
        var chunk=new ProtoChunk(new ChunkPos(0,0),UpgradeData.EMPTY,new LevelChunkSection[]{section},new ProtoChunkTicks<>(),new ProtoChunkTicks<>(),
            LevelHeightAccessor.create(0,16),null,null);
        for(int j=0;j<16;j++){
            EnumSet<Heightmap.Types> mask=EnumSet.noneOf(Heightmap.Types.class);
            for(var type:Heightmap.Types.values())if(rng.nextBoolean())mask.add(type);
            Heightmap.primeHeightmaps(chunk,mask);
            for(var type:mask)emit("W12",Arrays.toString(chunk.getOrCreateHeightmapUnprimed(type).getRawData()));
        }
    }
}
