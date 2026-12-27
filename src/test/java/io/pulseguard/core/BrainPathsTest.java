package io.pulseguard.core;

import java.util.*;
import java.util.function.Predicate;
import java.util.concurrent.atomic.AtomicInteger;
import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.core.BrainPaths.*;

/** Small javac fixtures, renamed in isolation. No Paper classes are in the test JAR. */
public class BrainPathsTest {
    public static class Node {public Node cameFrom;}
    public static class Pos {}
    public static class Path {
        public List<Node> nodes;
        public Pos target;
        public boolean reached;
        public Path(List<Node> nodes,Pos target,boolean reached){
            this.nodes=nodes;this.target=target;this.reached=reached;
        }
    }
    public static class Finder {
        public Path reconstructPath(Node node,Pos pos,boolean reached){
            List<Node> nodes=new ArrayList<>();
            Node n=node;
            nodes.add(0,n);
            while(n.cameFrom!=null){
                n=n.cameFrom;
                nodes.add(0,n);
            }
            return new Path(nodes,pos,reached);
        }
    }
    public static class Activity {}
    public static class Brain {
        public Map<Activity,Set<Integer>> activityRequirements;
        public boolean activityRequirementsAreMet(Activity a){
            if(!activityRequirements.containsKey(a))return false;
            for(int cond:activityRequirements.get(a))if(cond<0)return false;
            return true;
        }
    }
    public static Object hit;
    public static final List<Object> observed=new ArrayList<>();
    public static class Entity {
        public double score;
        public double distanceToSqr(Entity other){return other.score;}
    }
    public static class Item extends Entity {}
    public static class Mob extends Entity {
        public boolean hasLineOfSight(Entity other){
            BrainPathsTest.observed.add(other);
            return BrainPathsTest.hit==other;
        }
    }
    public static class Box {}
    public static class Level {
        public List<Item> entries;
        public List<Item> getEntitiesOfClass(Class<?> type, Box box, Predicate<Item> predicate){return entries;}
    }
    public static class Sensor {
        public void doTick(Level level,Mob mob){
            List<Object> out=BrainPathsTest.observed;
            List<Item> entries=level.getEntitiesOfClass(Item.class,null,null);
            entries.sort(Comparator.comparingDouble(mob::distanceToSqr));
            Item chosen=null;
            for(Item candidate:entries){
                if(mob.hasLineOfSight(candidate)){
                    chosen=candidate;
                    break;
                }
            }
            out.add(chosen);
        }
    }
    private static final Map<Class<?>,String> MAPPING=Map.ofEntries(
        Map.entry(Node.class,PF+"Node"),Map.entry(Path.class,PF+"Path"),Map.entry(Pos.class,"net/minecraft/core/BlockPos"),
        Map.entry(Finder.class,FINDER),Map.entry(Brain.class,BRAIN),Map.entry(Activity.class,ENT+"schedule/Activity"),
        Map.entry(Entity.class,ENT+"Entity"),Map.entry(Item.class,ITEM),Map.entry(Mob.class,MOB),
        Map.entry(Level.class,LEVEL),Map.entry(Box.class,"net/minecraft/world/phys/AABB"),Map.entry(Sensor.class,SENSOR));
    static String map(String s){
        for(var pair:MAPPING.entrySet())s=s.replace(Type.getInternalName(pair.getKey()),pair.getValue());
        return s;
    }
    private static class Fixtures extends ClassLoader {
        Fixtures(){super(BrainPathsTest.class.getClassLoader());}
        Class<?> load(Class<?> type,boolean transform)throws Exception{
            ClassNode c=new ClassNode();
            try(var in=type.getResourceAsStream("/"+Type.getInternalName(type)+".class")){
                new ClassReader(Objects.requireNonNull(in)).accept(c,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
            }
            c.name=map(c.name);c.superName=map(c.superName);c.nestHostClass=null;c.innerClasses.clear();
            for(var f:c.fields){f.desc=map(f.desc);f.signature=null;}
            for(var m:c.methods){
                m.desc=map(m.desc);m.signature=null;
                for(var i:m.instructions){
                    if(i instanceof FieldInsnNode f){f.owner=map(f.owner);f.desc=map(f.desc);}
                    if(i instanceof MethodInsnNode a){a.owner=map(a.owner);a.desc=map(a.desc);}
                    if(i instanceof TypeInsnNode a)a.desc=map(a.desc);
                    if(i instanceof LdcInsnNode a&&a.cst instanceof Type t)a.cst=Type.getType(map(t.getDescriptor()));
                    if(i instanceof FrameNode f){
                        for(var list:List.of(f.local,f.stack))list.replaceAll(o->o instanceof String s?map(s):o);
                    }
                    if(i instanceof InvokeDynamicInsnNode d){
                        d.desc=map(d.desc);
                        for(int k=0;k<d.bsmArgs.length;k++){
                            Object a=d.bsmArgs[k];
                            if(a instanceof Type t)d.bsmArgs[k]=Type.getType(map(t.getDescriptor()));
                            if(a instanceof Handle h)d.bsmArgs[k]=new Handle(h.getTag(),map(h.getOwner()),h.getName(),map(h.getDesc()),h.isInterface());
                        }
                    }
                }
            }
            if(transform){
                var sites=new ArrayList<String>();
                BrainPaths.rewrite(c,sites);
                assertEquals(1,sites.size());
                BrainPaths.rewrite(c,sites);
                assertEquals(1,sites.size());
            }
            var w=new ClassWriter(0);c.accept(w);
            byte[] b=w.toByteArray();
            return defineClass(null,b,0,b.length);
        }
    }

    @Test void keepsStartToEndNodeIdentityTargetAndReachability()throws Exception{
        for(boolean rewrite:new boolean[]{false,true}){
            var l=new Fixtures();var node=l.load(Node.class,false);var pos=l.load(Pos.class,false);
            var path=l.load(Path.class,false);var finder=l.load(Finder.class,rewrite);
            var search=finder.getConstructor().newInstance();var target=pos.getConstructor().newInstance();
            var build=finder.getMethod("reconstructPath",node,pos,boolean.class);
            List<Object> expected=new ArrayList<>();Object last=null;
            for(int n=1;n<=2048;n++){
                Object o=node.getConstructor().newInstance();
                node.getField("cameFrom").set(o,last);
                expected.add(o);last=o;
                if(n==1||n==2||n==127||n==2048)for(boolean reached:new boolean[]{true,false}){
                    Object p=build.invoke(search,last,target,reached);
                    assertEquals(expected,path.getField("nodes").get(p));
                    assertSame(target,path.getField("target").get(p));
                    assertEquals(reached,path.getField("reached").get(p));
                }
            }
        }
    }
    @Test void activityPreservesMissingNullEmptyAndChangedRequirements()throws Exception{
        for(boolean rewrite:new boolean[]{false,true}){
            var l=new Fixtures();var activity=l.load(Activity.class,false);var type=l.load(Brain.class,rewrite);
            var a=activity.getConstructor().newInstance();var b=type.getConstructor().newInstance();
            var req=new HashMap<Object,Set<Integer>>();
            type.getField("activityRequirements").set(b,req);
            var test=type.getMethod("activityRequirementsAreMet",activity);
            assertEquals(false,test.invoke(b,a));
            req.put(a,Set.of());assertEquals(true,test.invoke(b,a));
            req.put(a,Set.of(1,2));assertEquals(true,test.invoke(b,a));
            req.put(a,Set.of(1,-1));assertEquals(false,test.invoke(b,a));
            req.put(a,null);
            assertInstanceOf(NullPointerException.class,assertThrows(InvocationTargetException.class,()->test.invoke(b,a)).getCause());
            req.remove(a);assertEquals(false,test.invoke(b,a));
        }
    }
    @Test void sensorLambdasLinkAndVisitTiesInStableOrder()throws Exception{
        for(boolean rewrite:new boolean[]{false,true}){
            var l=new Fixtures();var entity=l.load(Entity.class,false);var mob=l.load(Mob.class,false);
            var item=l.load(Item.class,false);l.load(Box.class,false);var level=l.load(Level.class,false);
            var sensor=l.load(Sensor.class,rewrite);
            Object actor=mob.getConstructor().newInstance(),world=level.getConstructor().newInstance(),s=sensor.getConstructor().newInstance();
            var tick=sensor.getMethod("doTick",level,mob);
            var field=entity.getField("score");var entries=level.getField("entries");
            var src=new ArrayList<Object>();
            for(int i=0;i<50;i++){
                Object e=item.getConstructor().newInstance();field.setDouble(e,(i*7)%6);src.add(e);
            }
            List<Object> expected=new ArrayList<>(src);
            expected.sort(Comparator.comparingDouble(o->(src.indexOf(o)*7)%6));
            for(int n:new int[]{0,1,12,49,50}){
                hit=n==50?null:expected.get(n);observed.clear();
                entries.set(world,new ArrayList<>(src));
                tick.invoke(s,world,actor);
                assertEquals(expected.subList(0,Math.min(n+1,50)),observed.subList(0,observed.size()-1));
                assertSame(hit,observed.getLast());
            }
            hit=null;observed.clear();
        }
    }
    record Entry(int index,double score){}
    private static void compareDistanceCalls(){
        // Deterministic comparison of distance evaluations, not a server-time benchmark.
        List<Object> data=new ArrayList<>();
        for(int i=0;i<256;i++)data.add(i);
        var count=new AtomicInteger();
        java.util.function.ToDoubleFunction<Object> distance=o->{count.incrementAndGet();return ((int)o*97)%256;};
        var sorted=new ArrayList<>(data);
        sorted.sort(Comparator.comparingDouble(distance));
        int full=count.getAndSet(0);
        var visits=new ArrayList<>();
        Object match=Ranked.pulseguard$rank(data,distance,o->{visits.add(o);return visits.size()==4;});
        assertEquals(sorted.get(3),match);
        assertEquals(sorted.subList(0,4),visits);
        assertEquals(256,count.get());
        System.out.println("NearestItem fixture: sort="+full+" heap="+count.get()+" visited="+visits);
    }
    @Test void heapAndSortMatchAtThresholdNaNTiesZeroAndMissingTarget(){
        compareDistanceCalls();
        var r=new Random(911);
        for(int n:new int[]{0,1,2,10,11,12,13,32,127,1024}){
            List<Object> src=new ArrayList<>();
            for(int i=0;i<n;i++)src.add(new Entry(i,switch(r.nextInt(16)){
                case 0 -> Double.NaN;case 1->-0d;case 2->0d;case 3->Double.POSITIVE_INFINITY;default->r.nextInt(6);}));
            var expected=new ArrayList<>(src);
            expected.sort(Comparator.comparingDouble(o->((Entry)o).score));
            for(int pos:new int[]{0,n/2,n-1,n}){
                Object chosen=pos<0||pos==n?null:expected.get(pos);
                var seen=new ArrayList<>();
                var count=new AtomicInteger();
                var hit=Ranked.pulseguard$rank(new ArrayList<>(src),o->{count.incrementAndGet();return ((Entry)o).score;},
                        o->{seen.add(o);return o==chosen;});
                assertSame(chosen,hit);
                assertEquals(expected.subList(0,Math.min(n,pos+1)),seen);
                if(n>=12)assertEquals(n,count.get());
            }
        }
    }
    @Test void customListsKeepSortDispatch(){
        var invoked=new AtomicInteger();
        List<Object> custom=new ArrayList<>(){
            @Override public void sort(Comparator<? super Object> comparator){invoked.incrementAndGet();super.sort(comparator);}
        };
        for(int i=40;i>0;i--)custom.add(i);
        assertEquals(1,Ranked.pulseguard$rank(custom,o->(int)o,o->true));
        assertEquals(1,invoked.get());
    }
}
