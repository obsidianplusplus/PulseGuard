package io.pulseguard.core;

import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import net.minecraft.core.Direction;
import org.bukkit.entity.Entity;
import org.bukkit.block.Block;
import org.bukkit.event.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.core.EditsTest.*;

public class HotPathsTest {
    public static class Directions {
        public static int visit(long seed,int skip,int stop){
            int result=(int)seed;
            for(Direction d:Direction.Plane.HORIZONTAL){
                if(d.ordinal()==stop)break;
                if(d.ordinal()==skip)continue;
                result=31*result+d.ordinal();
            }
            return result;
        }
        public static Iterator<Direction> escapes(){return Direction.Plane.HORIZONTAL.iterator();}
    }
    public static class BlockShape {
        public static void entityInside(Entity actor,Block block){
            if(!new EntityInsideBlockEvent(actor,block).callEvent())return;
            HotPathsTest.entries++;
        }
    }
    public static int entries;
    @Test void planeMatchesServerOrderAndDoesNotReuseEscapedIterators()throws Exception{
        String n="net/minecraft/world/level/PlaneProbe";
        var p=Edits.patch(n,fixture(Directions.class,n));
        assertNotNull(p);assertEquals(1,p.count("plane"));
        var c=new Loader().make(p.bytes());
        var visit=c.getMethod("visit",long.class,int.class,int.class);
        int[][] values=new int[6][6];
        for(int i=0;i<6;i++)for(int j=0;j<6;j++)values[i][j]=Directions.visit(-79L,i,j);
        Direction.Plane.calls=0;
        for(int i=0;i<10000;i++)assertEquals(values[i%6][i/6%6],visit.invoke(null,-79L,i%6,i/6%6));
        assertEquals(1,Direction.Plane.calls);
        var escape=c.getMethod("escapes");
        assertNotSame(escape.invoke(null),escape.invoke(null));
        assertEquals(3,Direction.Plane.calls);
    }
    @Test void insideChecksCurrentHandlersAndPreservesVeto()throws Exception{
        String n="net/minecraft/world/level/block/Probe";
        var p=Edits.patch(n,fixture(BlockShape.class,n));
        assertNotNull(p);assertEquals(1,p.guards());
        var c=new Loader().make(p.bytes()).getMethod("entityInside",Entity.class,Block.class);
        var server=MockBukkit.mock();
        try{
            var plugin=MockBukkit.createMockPlugin();
            var player=server.addPlayer();
            var block=player.getLocation().getBlock();
            entries=0;
            c.invoke(null,player,block);
            assertEquals(1,entries);
            class Capture implements Listener {
                boolean cancel=true;
                int calls=0;
                @EventHandler public void inside(EntityInsideBlockEvent event){
                    calls++;assertSame(player,event.getEntity());assertEquals(block,event.getBlock());
                    event.setCancelled(cancel);
                }
            }
            var listener=new Capture();
            server.getPluginManager().registerEvents(listener,plugin);
            c.invoke(null,player,block);assertEquals(1,entries);
            listener.cancel=false;
            c.invoke(null,player,block);assertEquals(2,entries);
            HandlerList.unregisterAll(listener);
            c.invoke(null,player,block);assertEquals(3,entries);assertEquals(2,listener.calls);
        }finally{MockBukkit.unmock();}
    }
    public static class Fields {
        public Object a;
        public int b;
        public float c;
        public long d;
        public Object e;
        public int hashCode(){return Objects.hash(a,b,c,d,e);}
    }
    public static class WithCall {
        public Object a;
        public int b;
        public int hashCode(){return Objects.hash(String.valueOf(a),b);}
    }
    static Edits.Product fields(Class<?> fixture)throws Exception{
        String n="net/minecraft/network/chat/Style";
        var node=new ClassNode();
        new ClassReader(fixture(fixture,n)).accept(node,0);
        for(var m:node.methods)for(var i:m.instructions)if(i instanceof FieldInsnNode f)f.owner=n;
        var writer=new ClassWriter(0);node.accept(writer);
        return Edits.patch(n,writer.toByteArray());
    }
    @Test void unchangedWhenArgumentIsNotPlainFieldRead()throws Exception{
        assertNull(fields(WithCall.class));
    }
    @Test void scalarHandlesNullNaNSignedZeroOverflowAndPrimitiveExtremes()throws Exception{
        var p=fields(Fields.class);
        assertNotNull(p);assertEquals(1,p.count("scalar"));
        var node=new ClassNode();new ClassReader(p.bytes()).accept(node,0);
        for(var m:node.methods)for(var i:m.instructions){
            assertNotEquals(Opcodes.ANEWARRAY,i.getOpcode());
            if(i instanceof MethodInsnNode call)assertNotEquals("valueOf",call.name);
        }
        var c=new Loader().make(p.bytes());var o=c.getConstructor().newInstance();
        var random=new Random(704);
        for(int i=0;i<10000;i++){
            int b=i==0?Integer.MAX_VALUE:random.nextInt();
            long d=i==0?Long.MIN_VALUE:random.nextLong();
            float f=switch(i){case 0->-0f;case 1->0f;case 2->Float.NaN;default->Float.intBitsToFloat(random.nextInt());};
            Object a=i%2==0?null:"x";Object e=i%3==0?null:"y";
            c.getField("a").set(o,a);c.getField("b").setInt(o,b);c.getField("c").setFloat(o,f);
            c.getField("d").setLong(o,d);c.getField("e").set(o,e);
            assertEquals(Objects.hash(a,b,f,d,e),o.hashCode());
        }
    }
    @Test void scalarObservesAllFieldsBeforeUserHashCode()throws Exception{
        var c=new Loader().make(fields(Fields.class).bytes());var o=c.getConstructor().newInstance();
        Object a=new Object(){public int hashCode(){
            try{c.getField("b").setInt(o,777);}catch(Exception ex){throw new RuntimeException(ex);}return 1;
        }};
        c.getField("a").set(o,a);
        assertEquals(Objects.hash(1,0,0f,0L,null),o.hashCode());
        assertEquals(777,c.getField("b").getInt(o));
    }
}
