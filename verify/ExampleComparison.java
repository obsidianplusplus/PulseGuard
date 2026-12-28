package io.pulseguard.lab;
import java.lang.reflect.*;
import java.util.*;
import org.bukkit.Location;
import io.pulseguard.lab.ComputeEngine;
public final class ExampleComparison {
  public static void main(String[] args)throws Exception {
    var plugin=java.nio.file.Path.of(args[0]);
    var engine=ComputeEngine.open(plugin,ComputeGate.receipt(plugin,"M002,E017,W003,N014"));
    Class<?> ops=Class.forName("example.pulseguard.ComputeExample$Ops");
    Class<?> bridge=Class.forName("example.pulseguard.ComputeExample$Bridge");
    var c1=ops.getDeclaredConstructor();c1.setAccessible(true);
    var c2=bridge.getDeclaredConstructor(ComputeEngine.class);c2.setAccessible(true);
    Object fallback=c1.newInstance(), active=c2.newInstance(engine);
    var r=new Random(770714L);
    int work=0;
    for(Method m:ops.getDeclaredMethods()){
      m.setAccessible(true);
      for (int trial=0;trial<200;trial++) {
        int n=r.nextInt(75);
        Object[] data = switch(m.getName()) {
          case "nearest" -> new Object[]{r.longs(n,0,3).toArray(),r.longs(n,0,4010).toArray()};
          case "nearby" -> new Object[]{r.doubles(n,-100,100).sorted().toArray(),r.doubles(n,-12,12).toArray(),r.doubles(n,-20,20).toArray(),new Location(null,1,2,3)};
          case "centers" -> {
            boolean[] loaded=new boolean[81];
            for (int i=0;i<81;i++) loaded[i]=r.nextInt(10)!=0;
            yield new Object[]{loaded};
          }
          case "leftover" -> new Object[]{r.ints(n,-1,2).toArray(),r.ints(n,0,65).toArray(),r.nextInt(65)};
          default -> throw new AssertionError(m);
        };
        var a=m.invoke(fallback,data);
        var b=m.invoke(active,data);
        if(!Objects.deepEquals(a,b))throw new AssertionError(m);
        work++;
      }
    }
    System.out.println(work+" fallback comparisons PASS");
  }
}
