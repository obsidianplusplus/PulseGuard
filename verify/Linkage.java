import java.nio.file.*;
import java.util.*;
public final class Linkage {
    public static void main(String[] args) throws Exception {
        var classes=new TreeSet<String>();
        var counts=new HashMap<String,Integer>();
        for(String row:Files.readAllLines(Path.of(args[0]))){
            classes.add(row.split(" ")[0].replace('/','.'));
            counts.merge(row.split(" ")[1],1,Integer::sum);
        }
        var names=new LinkedHashMap<>(Map.of("enum","loops","event","guards","plane","planes","scalar","scalar","stream","streams"));
        for(String key:List.of("ai","path","collision","hopper","wire","chunk","packet","foundation","world","mob","network"))names.put(key,key);
        for(String kind:counts.keySet())if(!names.containsKey(kind))throw new AssertionError(kind);
        int linked=0,missing=0;
        for(String type:classes){
            try{
                var c=Class.forName(type,false,Linkage.class.getClassLoader());
                c.getDeclaredMethods();
                linked++;
            }catch(NoClassDefFoundError e){
                System.out.println("Missing dependency "+type+" "+e.getMessage());missing++;
            }
        }
        for(String key:List.of("classes","loops","guards","planes","scalar","streams","ai","path","collision","hopper","wire","chunk","packet","foundation","world","mob","network","skip","errors"))
            System.out.print(key+"="+Integer.getInteger("pulseguard.core."+key,0)+" ");
        if(System.getProperty("pulseguard.core.lastSkip")!=null)System.out.print("lastSkip="+System.getProperty("pulseguard.core.lastSkip")+" ");
        System.out.println("linked="+linked+" unavailable="+missing);
        for(var entry:names.entrySet())if(!Integer.getInteger("pulseguard.core."+entry.getValue(),0).equals(counts.getOrDefault(entry.getKey(),0)))throw new AssertionError(entry);
        int skipped=Integer.getInteger("pulseguard.core.skip",0);
        String last=System.getProperty("pulseguard.core.lastSkip","");
        // The three oldest builds have no Vec2.hashCode. In newer releases Feature
        // lacks the reviewed loop. These can load as dependencies outside the site list.
        boolean dependency=last.equals("net/minecraft/world/level/levelgen/feature/Feature")
                || (last.equals("net/minecraft/world/phys/Vec2") && counts.getOrDefault("scalar",0)==5);
        if(skipped!=0&&(skipped!=1||!dependency||classes.contains(last.replace('/','.'))))
            throw new AssertionError("unreviewed skip");
        if(Integer.getInteger("pulseguard.core.classes",0)!=classes.size()
                ||Integer.getInteger("pulseguard.core.errors",0)!=0||missing!=0)throw new AssertionError("verification incomplete");
    }
}
