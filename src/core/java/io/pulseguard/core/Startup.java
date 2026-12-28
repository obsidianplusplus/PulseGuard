package io.pulseguard.core;

import java.io.*;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.charset.StandardCharsets;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Only runs at JVM startup. No dynamic attachment, retransformation or server file writes. */
public final class Startup implements ClassFileTransformer {
    private final Map<String,Map<String,String>> checked=new HashMap<>();
    private final AtomicInteger classes=new AtomicInteger(),skip=new AtomicInteger(),errors=new AtomicInteger(),
            loops=new AtomicInteger(),guards=new AtomicInteger(),planes=new AtomicInteger(),
            scalar=new AtomicInteger(),streams=new AtomicInteger();
    static final List<String> GROUPS=List.of("ai","path","collision","hopper","wire","chunk","packet","foundation","world","mob","network");
    private final Set<String> excluded;
    private final AtomicInteger optedOut=new AtomicInteger();
    private final Map<String,AtomicInteger> groupSites=new LinkedHashMap<>();
    Startup(InputStream input)throws IOException {this(input,"");}
    Startup(InputStream input,String disabled) throws IOException {
        var names=new TreeSet<String>();
        for(String key:disabled.split(",")){
            if(key.isBlank())continue;
            String group=key.trim().toLowerCase(Locale.ROOT);
            if(!GROUPS.contains(group))throw new IOException("Unknown disabled group: "+group);
            names.add(group);
        }
        excluded=Collections.unmodifiableSet(names);
        for(String key:GROUPS)groupSites.put(key,new AtomicInteger());
        try(var reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            String line;
            while((line=reader.readLine())!=null){
                if(line.isBlank()||line.startsWith("#"))continue;
                String[] row=line.split(" ");
                if(row.length!=3||!Edits.scope(row[0])||!row[1].matches("[0-9a-f]{64}")||!row[2].matches("[0-9a-f]{64}"))
                    throw new IOException("Malformed checksums");
                checked.computeIfAbsent(row[0],unused->new HashMap<>()).put(row[1],row[2]);
            }
        }
        if(checked.isEmpty())throw new IOException("Empty class index");
    }
    public static void premain(String args,Instrumentation instrumentation){
        try{
            if(System.getProperty("pulseguard.core.version")!=null)return;
            Startup transformer;
            try(var input=Objects.requireNonNull(Startup.class.getResourceAsStream("/META-INF/pulseguard-v7.sha256"))){
                transformer=new Startup(input,System.getProperty("pulseguard.core.disable",""));
            }
            System.setProperty("pulseguard.core.disabled",String.join(",",transformer.excluded));
            instrumentation.addTransformer(transformer,false);
            System.setProperty("pulseguard.core.version","7.0.0");
            System.out.println("[PulseGuard Core 7.0.0] Startup checks enabled for "+transformer.checked.size()+" class names. See /pulse core.");
        }catch(Exception|LinkageError failure){
            System.err.println("[PulseGuard Core] Inactive: "+failure);
        }
    }
    private synchronized void publish(){
        groupSites.forEach((k,c)->System.setProperty("pulseguard.core."+k,Integer.toString(c.get())));
        System.setProperty("pulseguard.core.excluded",Integer.toString(optedOut.get()));
        System.setProperty("pulseguard.core.classes",Integer.toString(classes.get()));
        System.setProperty("pulseguard.core.skip",Integer.toString(skip.get()));
        System.setProperty("pulseguard.core.errors",Integer.toString(errors.get()));
        System.setProperty("pulseguard.core.loops",Integer.toString(loops.get()));
        System.setProperty("pulseguard.core.planes",Integer.toString(planes.get()));
        System.setProperty("pulseguard.core.scalar",Integer.toString(scalar.get()));
        System.setProperty("pulseguard.core.streams",Integer.toString(streams.get()));
        System.setProperty("pulseguard.core.guards",Integer.toString(guards.get()));
    }
    @Override public byte[] transform(ClassLoader loader,String name,Class<?> previous,ProtectionDomain domain,byte[] bytes){
        if(previous!=null||loader==null||name==null||!checked.containsKey(name))return null;
        try{
            String output=checked.get(name).get(Edits.sha(bytes));
            if(output==null){System.setProperty("pulseguard.core.lastSkip",name);skip.incrementAndGet();publish();return null;}
            var product=Edits.patch(name,bytes);
            if(product==null||!output.equals(Edits.sha(product.bytes())))throw new IOException("unexpected result");
            // Never emit a partly verified variant. Opting out retains the entire original class.
            for(String key:excluded)if(product.count(key)>0){
                optedOut.incrementAndGet();publish();return null;
            }
            for(String site:product.sites()){
                var count=groupSites.get(site.substring(0,site.indexOf(' ')));
                if(count!=null)count.incrementAndGet();
            }
            classes.incrementAndGet();loops.addAndGet(product.loops());guards.addAndGet(product.guards());
            planes.addAndGet(product.count("plane"));scalar.addAndGet(product.count("scalar"));
            streams.addAndGet(product.count("stream"));publish();
            return product.bytes();
        }catch(Exception|LinkageError failure){
            errors.incrementAndGet();
            System.err.println("[PulseGuard Core] Keeping original "+name+" ("+failure.getClass().getSimpleName()+")");
            publish();return null;
        }
    }
}
