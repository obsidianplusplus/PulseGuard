package io.pulseguard.core;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

/** Run only against the pinned local Paper JARs. This prints information, not the server classes. */
public class Inspect{
    public static void main(String[] args)throws Exception{
        var all=new TreeSet<String>();
        for(int n=2;n<args.length;n++){
            Path file=Path.of(args[n]);int c=0,l=0,g=0,h=0,s=0,t=0;
            String build=file.getParent().getParent().getParent().getFileName().toString();
            var report=new ArrayList<String>();
            try(var jar=new JarFile(file.toFile())){
                for(var e:Collections.list(jar.entries())){
                    String path=e.getName();
                    if(!path.endsWith(".class")||!Edits.scope(path))continue;
                    String name=path.substring(0,path.length()-6);
                    byte[] bytes;
                    try(var in=jar.getInputStream(e)){bytes=in.readAllBytes();}
                    var product=Edits.patch(name,bytes);
                    if(product==null)continue;
                    c++;l+=product.loops();g+=product.guards();
                    h+=product.count("plane");s+=product.count("scalar");t+=product.count("stream");
                    all.add(name+" "+Edits.sha(bytes)+" "+Edits.sha(product.bytes()));
                    for(var site:product.sites())report.add(name+" "+site);
                }
            }
            if(c==0||l==0||g<3||h==0||s==0)throw new AssertionError("Review "+build+" classes "+c+" loops "+l+" guards "+g);
            Map<String,Integer> groups=new TreeMap<>();
            for(String site:report)groups.merge(site.split(" ")[1],1,Integer::sum);
            Collections.sort(report);
            Files.write(Path.of(args[1],build+".txt"),report);
            System.out.println(build+" classes="+c+" loops="+l+" guards="+g+" planes="+h+" scalar="+s+" streams="+t+" groups="+groups+" core="+Edits.sha(Files.readAllBytes(file)));
        }
        Files.write(Path.of(args[0]),all);
    }
}
