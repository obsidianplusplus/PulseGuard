package io.pulseguard;
import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.EngineTool.Option.*;
import java.nio.file.*;
import java.nio.ByteBuffer;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NativeOptionsTest {
    @TempDir Path root;
    private Path write(String name,String value) throws IOException {
        Path f=root.resolve(name);Files.createDirectories(f.getParent());return Files.writeString(f,value);
    }
    @Test void modernOptionsRoundTripIncludingCrLfAndOtherKeys()throws IOException{
        String yaml="players:\r\n  save-user-cache-on-stop-only: false\r\nmisc:\r\n  compression-level: default # untouched\r\n  use-map-color-cache: false\r\n";
        String props="motd=server\r\nnetwork-compression-threshold=256\r\n";
        Path a=write(EngineTool.GLOBAL,yaml),b=write(THRESHOLD.file,props);
        var options=List.of(THRESHOLD,COMPRESSION,PALETTE,USERCACHE);
        for(var op:options)EngineTool.run(root,"apply",op.id(),"--offline");
        assertEquals(yaml.replace("false","true").replace("default","1"),Files.readString(a));
        assertEquals(props.replace("256","512"),Files.readString(b));
        for(var op:options)EngineTool.run(root,"undo",op.id(),"--offline");
        assertEquals(yaml,Files.readString(a));assertEquals(props,Files.readString(b));
    }
    @Test void legacyLocationsHaveIndependentBackups()throws IOException{
        Path global=write(EngineTool.GLOBAL,"misc:\n  region-file-cache-size: 256\n");
        for(var op:List.of(PALETTE,USERCACHE)){
            String data="settings:\n  "+op.key+": false\n";
            Path actual=write(op==PALETTE?"bukkit.yml":"spigot.yml",data);
            assertEquals(actual,EngineTool.file(root,op));
            EngineTool.change(root,op,false);assertEquals(data.replace("false","true"),Files.readString(actual));
            EngineTool.change(root,op,true);assertEquals(data,Files.readString(actual));
        }
        assertEquals("misc:\n  region-file-cache-size: 256\n",Files.readString(global));
    }
    @Test void optionCannotUndoAcrossSchemaMigration()throws IOException{
        Path global=write(EngineTool.GLOBAL,"misc:\n  compression-level: default\n");
        Path legacy=write("spigot.yml","settings:\n  save-user-cache-on-stop-only: false\n");
        EngineTool.change(root,USERCACHE,false);
        String newer="players:\n  save-user-cache-on-stop-only: true\n";
        Files.writeString(global,newer);
        assertEquals(global,EngineTool.file(root,USERCACHE));
        assertThrows(IOException.class,()->EngineTool.change(root,USERCACHE,true));
        assertTrue(Files.readString(legacy).contains("true"));assertEquals(newer,Files.readString(global));
    }
    @Test void skipCustomizedValuesAndMissingNewKeys()throws IOException{
        var global=write(EngineTool.GLOBAL,"players:\n  user-cache-size: 1000\nmisc:\n  compression-level: 8\n");
        var legacy=write("bukkit.yml","settings:\n  use-map-color-cache: false\n");
        var pf=write("server.properties","network-compression-threshold=-1\n");
        for(var op:List.of(COMPRESSION,THRESHOLD,PALETTE))assertThrows(IOException.class,()->EngineTool.change(root,op,false));
        assertTrue(Files.readString(global).contains(": 8"));
        assertTrue(Files.readString(legacy).contains("false"));assertTrue(Files.readString(pf).contains("-1"));
    }
    private Path region()throws IOException{return Files.createDirectories(root.resolve("world/region"));}
    private byte[] sample(){
        ByteBuffer b=ByteBuffer.allocate(9*4096);
        for(int i=0;i<6;i++){
            int offset=(i+2)*4096;
            b.putInt(i*4,((i+2)<<8)|1);
            b.putInt(offset,i==5?1:7);
            b.put(offset+4,(byte)(i==5?130:i+1));
        }
        return b.array();
    }
    @Test void validRecordsAndUnknownOrExternalRemainReadOnly()throws IOException{
        byte[] before=sample();
        var f=Files.write(region().resolve("r.-1.2.mca"),before);
        Files.writeString(region().resolve("c.-1.2.mcc"),"external not read");
        var stats=RegionSurvey.scan(root,"world/region");
        assertEquals(1,stats.files);assertEquals(6,stats.records);assertEquals(1,stats.external);
        assertEquals(30,stats.payload);assertEquals(1,stats.freeSectors);
        assertArrayEquals(new int[]{0,1,1,1,1,1},stats.codecs);
        assertArrayEquals(before,Files.readAllBytes(f));
        assertThrows(IOException.class,()->EngineTool.run(root,"regions","world/region"));
        EngineTool.run(root,"regions","world/region","--offline");
    }
    @Test void invalidFilesDoNotContributePartialResults()throws IOException{
        var dir=region();
        Files.write(dir.resolve("r.1.1.mca"),ByteBuffer.wrap(sample()).putInt(4,513).array());
        Files.write(dir.resolve("r.2.1.mca"),ByteBuffer.wrap(sample()).putInt(2*4096,4096).array());
        Files.write(dir.resolve("r.3.1.mca"),ByteBuffer.wrap(sample()).putInt(20,4097).array());
        Files.write(dir.resolve("r.4.1.mca"),new byte[21]);
        Files.write(dir.resolve("r.5.1.mca"),ByteBuffer.wrap(sample()).putInt(7*4096,8).array());
        Files.createDirectories(dir.resolve("r.6.1.mca"));
        var stats=RegionSurvey.scan(root,"world/region");
        assertEquals(5,stats.malformed);assertEquals(1,stats.unsafe);
        assertEquals(0,stats.files);assertEquals(0,stats.records);
    }
    @Test void limitedSampleDoesNotFollowDirectoriesOrAcceptParentPaths()throws IOException{
        var dir=region();
        for(int i=0;i<=RegionSurvey.MAX_FILES;i++)Files.write(dir.resolve("r."+i+".0.mca"),new byte[8192]);
        var result=RegionSurvey.scan(root,"world/region");
        assertTrue(result.capped);assertEquals(RegionSurvey.MAX_FILES,result.files);
        for(String arg:List.of("..","../world/region","world/../world/region","world","world/./region",dir.toString()))
            assertThrows(IOException.class,()->RegionSurvey.scan(root,arg));
    }
}
