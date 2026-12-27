import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.core.BlockPos;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.*;
public class TestPaths {
    public static void main(String[] args)throws Throwable{
        var lookup=MethodHandles.privateLookupIn(PathFinder.class,MethodHandles.lookup());
        var build=lookup.findVirtual(PathFinder.class,"reconstructPath",MethodType.methodType(Path.class,Node.class,BlockPos.class,boolean.class));
        var finder=new PathFinder(null,4096);
        var target=new BlockPos(120,30,-35);
        var chain=new ArrayList<Node>();
        Node last=null;int comparisons=0;
        for(int n=1;n<=2048;n++){
            Node node=new Node(n,-n,n%7);node.cameFrom=last;chain.add(node);last=node;
            if(n==1||n==2||n==127||n==128||n==1024||n==2048)for(boolean reached:new boolean[]{true,false}){
                Path p=(Path)build.invokeExact(finder,last,target,reached);
                if(p.getNodeCount()!=n||p.getTarget()!=target||p.canReach()!=reached)throw new AssertionError("wrong result");
                for(int i=0;i<n;i++)if(chain.get(i)!=p.getNode(i))throw new AssertionError("wrong identity or order");
                comparisons++;
            }
        }
        System.out.println("path checks="+comparisons+" order, node identity, target and reachability PASS path transforms="+System.getProperty("pulseguard.core.path","0"));
    }
}
