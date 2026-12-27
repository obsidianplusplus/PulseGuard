package io.pulseguard.core;

import com.destroystokyo.paper.event.entity.*;
import java.io.*;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.*;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

public class EditsTest {
    public static int preparations;
    public static Location prepare(Location l){preparations++;return l;}

    // Compile event shapes, then run optimized and original in separate, test-only class loaders.
    public static class Shapes{
        public static int createPath(Entity mob,Location target,Entity other,boolean border) {
            if(!border||!new EntityPathfindEvent(mob,EditsTest.prepare(target),other==null?null:other).callEvent())return -1;
            return 1;
        }
        public static int isValidSpawnPostitionForType(Location l){
            var watch=new PreCreatureSpawnEvent(EditsTest.prepare(l),EntityType.ZOMBIE,SpawnReason.NATURAL);
            if(!watch.callEvent())return watch.shouldAbortSpawn()?-2:-1;
            return 1;
        }
    }
    public static class Sequence {
        public static int calls;
        public static Sequence[] values(){calls++;return new Sequence[]{new Sequence(),new Sequence()};}
    }
    public static class Loop {
        public static int sum(){
            int count=0;
            for(Sequence s:Sequence.values())if(s!=null)count++;
            return count;
        }
        public static Sequence[] escape(){return Sequence.values();}
    }
    static class Loader extends ClassLoader{
        Loader(){super(EditsTest.class.getClassLoader());}
        Class<?> make(byte[] b){return defineClass(null,b,0,b.length);}
    }
    static byte[] fixture(Class<?> source,String name)throws IOException{
        String self=source.getName().replace('.','/');
        String from=Sequence.class.getName().replace('.','/');
        String to="net/minecraft/core/Direction";
        try(var input=source.getResourceAsStream("/"+self+".class")){
            var node=new ClassNode();
            new ClassReader(Objects.requireNonNull(input)).accept(node,0);
            node.name=name;node.innerClasses.clear();node.nestHostClass=null;
            for(MethodNode m:node.methods){
                m.desc=m.desc.replace(from,to);
                for(var i:m.instructions){
                    if(i instanceof MethodInsnNode call){
                        call.owner=call.owner.replace(from,to);call.desc=call.desc.replace(from,to);
                    }else if(i instanceof FieldInsnNode f)f.owner=f.owner.replace(from,to);
                    else if(i instanceof TypeInsnNode t)t.desc=t.desc.replace(from,to);
                }
                if(m.localVariables!=null)m.localVariables.clear();
            }
            ClassWriter output=new ClassWriter(ClassWriter.COMPUTE_FRAMES);
            node.accept(output);
            return output.toByteArray();
        }
    }
    @Test void dynamicConstantIsPrivateToTheExactCompiledLoop() throws Exception {
        var loader=new Loader();
        Class<?> seq=loader.make(fixture(Sequence.class,"net/minecraft/core/Direction"));
        String n="net/minecraft/world/level/Probe";
        var p=Edits.patch(n,fixture(Loop.class,n));
        assertNotNull(p);assertEquals(1,p.loops());
        var shape=loader.make(p.bytes());
        var method=shape.getMethod("sum");
        for(int i=0;i<10000;i++)assertEquals(2,method.invoke(null));
        assertEquals(1,seq.getField("calls").getInt(null));
        var escape=shape.getMethod("escape");
        assertNotSame(escape.invoke(null),escape.invoke(null));
        assertEquals(3,seq.getField("calls").getInt(null));
    }
    @Test void outsideNamespaceDoesNothing()throws Exception{
        assertNull(Edits.patch("example/Other",new byte[0]));
        assertNull(Edits.patch(Edits.SPAWN,fixture(Shapes.class,Edits.PATH)));
    }
    @Test void badInputOrOutputFingerprintAndRedefinitionCannotApply()throws Exception{
        var bytes=fixture(Shapes.class,Edits.PATH);var p=Edits.patch(Edits.PATH,bytes);
        assertNotNull(p);
        String row=Edits.PATH+" "+Edits.sha(bytes)+" "+Edits.sha(p.bytes());
        var agent=new Startup(new ByteArrayInputStream(row.getBytes()));
        var loader=new Loader();
        assertArrayEquals(p.bytes(),agent.transform(loader,Edits.PATH,null,null,bytes));
        assertNull(agent.transform(loader,Edits.PATH,null,null,p.bytes()));
        assertNull(agent.transform(loader,Edits.PATH,Shapes.class,null,bytes));
        var changed=new Startup(new ByteArrayInputStream(row.replace(Edits.sha(p.bytes()),"0".repeat(64)).getBytes()));
        assertNull(changed.transform(loader,Edits.PATH,null,null,bytes));
        assertThrows(IOException.class,()->new Startup(new ByteArrayInputStream("bad".getBytes())));
    }
    @Test void dynamicRegistrationCancellationAndBorderArePreserved()throws Exception{
        var server=MockBukkit.mock();
        try{
            var plugin=MockBukkit.createMockPlugin();
            var actor=server.addPlayer();
            var l=actor.getLocation();
            var loader=new Loader();
            var p=Edits.patch(Edits.PATH,fixture(Shapes.class,Edits.PATH));
            var s=Edits.patch(Edits.SPAWN,fixture(Shapes.class,Edits.SPAWN));
            assertEquals(1,p.guards());assertEquals(1,s.guards());
            var path=loader.make(p.bytes()).getMethod("createPath",Entity.class,Location.class,Entity.class,boolean.class);
            var spawn=loader.make(s.bytes()).getMethod("isValidSpawnPostitionForType",Location.class);
            preparations=0;
            assertEquals(1,path.invoke(null,actor,l,null,true));
            assertEquals(-1,path.invoke(null,actor,l,null,false));
            assertEquals(1,spawn.invoke(null,l));
            assertEquals(0,preparations);
            class Capture implements Listener {
                boolean abort=false,allow=false;
                @EventHandler public void path(EntityPathfindEvent e){e.setCancelled(!allow);}
                @EventHandler public void spawn(PreCreatureSpawnEvent e){e.setCancelled(!allow);e.setShouldAbortSpawn(abort);}
            }
            var events=new Capture();
            server.getPluginManager().registerEvents(events,plugin);
            assertEquals(-1,path.invoke(null,actor,l,null,false));assertEquals(0,preparations);
            assertEquals(-1,path.invoke(null,actor,l,null,true));
            assertEquals(-1,spawn.invoke(null,l));events.abort=true;
            assertEquals(-2,spawn.invoke(null,l));events.allow=true;
            assertEquals(1,path.invoke(null,actor,l,actor,true));
            assertEquals(1,spawn.invoke(null,l));assertEquals(5,preparations);
            HandlerList.unregisterAll(events);
            assertEquals(1,spawn.invoke(null,l));assertEquals(1,path.invoke(null,actor,l,null,true));
            assertEquals(5,preparations);
        }finally{MockBukkit.unmock();}
    }
}
