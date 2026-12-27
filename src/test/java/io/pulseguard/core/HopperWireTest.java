package io.pulseguard.core;

import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static io.pulseguard.core.HopperWire.*;
import static org.junit.jupiter.api.Assertions.*;

/** Compile independent minimal fixtures, run the transformed instructions and compare results. */
public class HopperWireTest {
    public static class Stack {
        public int count;
        public static int visits;
        public boolean isEmpty(){visits++;return count==0;}
    }
    public interface Box {boolean isEmpty();}
    public static class Store implements Box {
        public int reads;
        public Object loot;
        public Object getLootTable(){return loot;}
        public boolean isEmpty(){reads++;return true;}
    }
    public static class Chest extends Store {}
    public static class Custom extends Chest {}
    public static class Slots implements Box {
        public List<Stack> items;
        public int unpacked;
        public void unpack(Object who){unpacked++;}
        public boolean isEmpty(){return true;}
    }
    public static class Pos {
        public static int aboveCalls;
        public int n;
        public Pos(int n){this.n=n;}
        public Pos relative(int d){return new Pos(3*d);}
        public Pos above(){aboveCalls++;return new Pos(n+1);}
        public Pos below(){return new Pos(n+2);}
    }
    public interface Grid {}
    public static class Level implements Grid {
        public State[] blocks=new State[16];
        public StringBuilder seen=new StringBuilder();
        public State getBlockState(Pos p){seen.append(p.n).append(',');return blocks[p.n];}
    }
    public static class Side {
        public boolean connected;
        public Side(boolean b){connected=b;}
        public boolean isConnected(){return connected;}
    }
    public static class State {
        public int mask,signal;
        public boolean conductor;
        public static int checks;
        public State(int m){mask=m;}
        public boolean isRedstoneConductor(Grid level,Pos p){checks++;return conductor;}
        public Object getValue(int dir){
            if(dir==0)return Integer.valueOf(signal);
            return new Side((mask&dir)!=0);
        }
        public Object setValue(int dir,Object v){return new State(mask|dir);}
    }
    public static class Fixture {
        public static int NORTH=1,SOUTH=2,EAST=4,WEST=8,POWER=0;
        public static int mixed(Slots hopper){
            hopper.unpack(null);
            List<Stack> slots=hopper.items;
            boolean empty=true,full=true;
            for(int i=0,n=slots.size();i<n;i++){
                Stack stack=slots.get(i);
                if(stack.isEmpty()){
                    full=false;
                    continue;
                }
                if(!full)return 1;
                empty=false;
                if(stack.count!=64)return 1;
            }
            return empty?0:full?2:1;
        }
        public State defaultState(){return new State(0);}
        public State result;
        public int calls;
        public static boolean isDot(State s){return s.mask==0;}
        public State fresh(Grid g,State s,Pos p){return result;}
        public State links(Grid g,State original,Pos p){
            boolean old=isDot(original);
            original=fresh(g,(State)defaultState().setValue(POWER,(Integer)original.getValue(POWER)),p);
            if(old&&isDot(original))return original;
            boolean n=((Side)original.getValue(NORTH)).isConnected();
            boolean s=((Side)original.getValue(SOUTH)).isConnected();
            boolean e=((Side)original.getValue(EAST)).isConnected();
            boolean w=((Side)original.getValue(WEST)).isConnected();
            boolean ns=!n&&!s;
            boolean ew=!e&&!w;
            if(!w&&ns)original=(State)original.setValue(WEST,null);
            if(!e&&ns)original=(State)original.setValue(EAST,null);
            if(!n&&ew)original=(State)original.setValue(NORTH,null);
            if(!s&&ew)original=(State)original.setValue(SOUTH,null);
            return original;
        }
        public int incoming(Level level,Pos p){
            int max=0;
            for(int i=0;i<4;i++){
                int d=i;
                Pos near=p.relative(d);
                State neighbor=level.getBlockState(near);
                max=Math.max(max,neighbor.signal);
                Pos top=p.above();
                if(neighbor.isRedstoneConductor(level,near)&&!level.getBlockState(top).isRedstoneConductor(level,top)){
                    Pos hi=near.above();
                    max=Math.max(max,level.getBlockState(hi).signal);
                }else if(!neighbor.isRedstoneConductor(level,near)){
                    Pos lo=near.below();
                    max=Math.max(max,level.getBlockState(lo).signal);
                }
            }
            return Math.max(0,max-1);
        }
    }
    static final Map<String,String> NAMES=Map.of(
            Type.getInternalName(Stack.class),STACK,Type.getInternalName(Pos.class),POS,
            Type.getInternalName(State.class),STATE,Type.getInternalName(Grid.class),LEVEL+"BlockGetter",
            Type.getInternalName(Side.class),BLOCK+"state/properties/RedstoneSide",
            Type.getInternalName(Box.class),CONTAINER,Type.getInternalName(Store.class),RANDOM,
            Type.getInternalName(Chest.class),BE+"ChestBlockEntity");
    private static String name(String in,boolean forward){
        if(!forward)in=in.replace("net/minecraft/resources/ResourceKey","java/lang/Object");
        for(var pair:NAMES.entrySet())in=forward?in.replace(pair.getKey(),pair.getValue()):in.replace(pair.getValue(),pair.getKey());
        if(!forward&&in.startsWith(BE))return "java/lang/String";
        return in;
    }
    static void map(MethodNode m,boolean forward){
        m.desc=name(m.desc,forward);
        for(var i:m.instructions){
            if(i instanceof MethodInsnNode c){
                c.owner=name(c.owner,forward);c.desc=name(c.desc,forward);
            }else if(i instanceof TypeInsnNode t)t.desc=name(t.desc,forward);
            else if(i instanceof LdcInsnNode l&&l.cst instanceof Type t)l.cst=Type.getObjectType(name(t.getInternalName(),forward));
            else if(i instanceof FrameNode f){
                for(int j=0;j<f.local.size();j++)if(f.local.get(j) instanceof String s)f.local.set(j,name(s,forward));
            }
        }
    }
    static Class<?> change(String method)throws Exception{
        var n=new ClassNode();
        try(InputStream in=Fixture.class.getResourceAsStream("/"+Type.getInternalName(Fixture.class)+".class")){
            new ClassReader(Objects.requireNonNull(in)).accept(n,ClassReader.EXPAND_FRAMES);
        }
        n.nestHostClass=null;n.innerClasses.clear();
        if(method.equals(PROBE)){
            var m=probe();m.access=Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC;
            map(m,false);n.methods.add(m);
        }else{
            MethodNode m=n.methods.stream().filter(x->x.name.equals(method)).findFirst().orElseThrow();
            map(m,true);
            assertTrue(switch(method){
                case "incoming" -> conductor(m);
                case "links" -> connections(n.name,m);
                case "mixed" -> mixed(m);
                default -> false;
            });
            map(m,false);
        }
        var writer=new ClassWriter(0);n.accept(writer);
        return new EditsTest.Loader().make(writer.toByteArray());
    }
    @Test void mixedSlotsPreserveAllThreeStatesAndSkipTheTail()throws Exception{
        var fn=change("mixed").getMethod("mixed",Slots.class);
        var h=new Slots();h.items=new ArrayList<>();
        for(int i=0;i<5;i++)h.items.add(new Stack());
        for(int code=0;code<1024;code++){
            int key=code;
            for(Stack s:h.items){s.count=new int[]{0,3,64,80}[key&3];key>>>=2;}
            Stack.visits=0;int expected=Fixture.mixed(h);int visits=Stack.visits;
            Stack.visits=0;assertEquals(expected,fn.invoke(null,h));assertTrue(Stack.visits<=visits);
            if(code==2)assertEquals(2,Stack.visits);
        }
        assertEquals(2048,h.unpacked);
    }
    @Test void receiverKeepsLootAndCustomInventoryBehavior()throws Exception{
        var fn=change(PROBE).getMethod(PROBE,Box.class);
        var chest=new Chest();
        assertEquals(false,fn.invoke(null,chest));assertEquals(0,chest.reads);
        chest.loot=new Object();
        assertEquals(true,fn.invoke(null,chest));assertEquals(1,chest.reads);
        var other=new Custom();assertEquals(true,fn.invoke(null,other));assertEquals(1,other.reads);
        assertEquals(true,fn.invoke(null,new Slots()));
    }
    @Test void dotAndCrossMatchAllConnectionMasks()throws Exception{
        var changed=change("links");
        var obj=changed.getConstructor().newInstance();
        var fn=changed.getMethod("links",Grid.class,State.class,Pos.class);
        var orig=new Fixture();
        for(int old=0;old<16;old++)for(int fresh=0;fresh<16;fresh++){
            var s=new State(old);orig.result=new State(fresh);
            changed.getField("result").set(obj,orig.result);
            assertEquals(orig.links(null,s,null).mask,((State)fn.invoke(obj,null,s,null)).mask);
        }
    }
    @Test void conductorUsesOneDecisionAndPreservesWorldReads()throws Exception{
        var changed=change("incoming");
        var obj=changed.getConstructor().newInstance();
        var fn=changed.getMethod("incoming",Level.class,Pos.class);
        var rng=new Random(43811);var original=new Fixture();var p=new Pos(12);
        for(int mask=0;mask<32;mask++){
            var level=new Level();
            for(int i=0;i<16;i++){
                var block=level.blocks[i]=new State(0);
                block.conductor=(mask&(1<<(i/3)))!=0;
                block.signal=rng.nextInt(16);
            }
            State.checks=Pos.aboveCalls=0;
            int expected=original.incoming(level,p),checks=State.checks,above=Pos.aboveCalls;
            String sequence=level.seen.toString();
            State.checks=Pos.aboveCalls=0;level.seen.setLength(0);
            assertEquals(expected,fn.invoke(obj,level,p));
            assertEquals(sequence,level.seen.toString());
            assertTrue(State.checks<=checks);assertTrue(Pos.aboveCalls<=above);
            if(mask==0){assertEquals(4,State.checks);assertEquals(0,Pos.aboveCalls);}
        }
    }
}
