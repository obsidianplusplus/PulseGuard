package io.pulseguard;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.CompletableFuture;
import org.bukkit.World;

/** Link only the public, optional Paper World method. Never call a synchronous generation-state lookup. */
final class GenerationProbe {
    /** Test seam for Paper calls. No references escape a single main-thread dispatch. */
    interface Access {
        boolean supportsState();
        boolean loaded(Pregenerator.Point p);
        CompletableFuture<?> state(Pregenerator.Point p);
        CompletableFuture<?> load(Pregenerator.Point p);
    }
    record PaperAccess(World world) implements Access {
        @Override public boolean supportsState(){return available();}
        @Override public boolean loaded(Pregenerator.Point p){return world.isChunkLoaded(p.x(),p.z());}
        @Override public CompletableFuture<?> state(Pregenerator.Point p){return query(world,p.x(),p.z());}
        @Override public CompletableFuture<?> load(Pregenerator.Point p){return world.getChunkAtAsync(p.x(),p.z(),true);}
    }
    private static final MethodHandle ASYNC=find();
    static MethodHandle find(){
        try {
            return MethodHandles.publicLookup().findVirtual(World.class,"getChunkGenerationStateAsync",
                    MethodType.methodType(CompletableFuture.class,int.class,int.class));
        } catch(NoSuchMethodException | IllegalAccessException | SecurityException unsupported){return null;}
    }
    static boolean available(){return ASYNC!=null;}
    static CompletableFuture<?> query(World world,int x,int z){
        if(ASYNC==null)return null;
        try {
            return (CompletableFuture<?>)ASYNC.invokeExact(world,x,z);
        } catch(Throwable ex){
            if(ex instanceof Error error && !(error instanceof LinkageError))throw error;
            return null;
        }
    }
    static boolean full(Object value){return value instanceof Enum<?> e && e.name().equals("GENERATED");}
}
