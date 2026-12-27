package io.pulseguard;
import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.EngineTool.Option.*;
import java.nio.file.*;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
class EngineToolTest {
    @TempDir Path root;
    private Path write(String name,String value) throws IOException {
        Path f=root.resolve(name); Files.createDirectories(f.getParent());return Files.writeString(f,value);
    }
    @Test void strictAllowListAndExplicitOfflineFlag(){
        for(String[] a:new String[][]{{},{"apply","lz4"},{"apply","other","--offline"},{"undo","cache","--online"}})
            assertThrows(IOException.class,()->EngineTool.run(root,a));
    }
    @Test void propertiesRoundTripDoesNotSaveSecrets() throws IOException {
        String s="# test\r\nmotd=hello 中文\r\nrcon.password=dummy\r\nregion-file-compression=deflate\r\n";
        Path f=write(LZ4.file,s);
        EngineTool.run(root,"plan");assertEquals(s,Files.readString(f));
        EngineTool.run(root,"apply","lz4","--offline");
        assertEquals(s.replace("deflate","lz4"),Files.readString(f));
        assertFalse(Files.readString(root.resolve(".pulseguard-lz4.undo")).contains("dummy"));
        EngineTool.run(root,"undo","lz4","--offline");
        assertEquals(s,Files.readString(f));
    }
    @Test void doesNotClobberExistingUserChoices() throws IOException {
        var f=write(LZ4.file,"region-file-compression=none");
        assertThrows(IOException.class,()->EngineTool.change(root,LZ4,false));
        assertEquals("region-file-compression=none",Files.readString(f));
    }
    @Test void yamlKeepsCommentsAndOtherSections() throws IOException {
        String s="unrelated:\n  optimize-explosions: false\nenvironment:\n  optimize-explosions: false # no\n";
        Path f=write(EXPLOSIONS.file,s);
        EngineTool.change(root,EXPLOSIONS,false);
        assertEquals(s.replace("false #","true #"),Files.readString(f));
        EngineTool.change(root,EXPLOSIONS,true);assertEquals(s,Files.readString(f));
    }
    @Test void malformedDuplicateOrMissingInputCannotBeChanged(){
        for(String y:new String[]{"","environment:\n  optimize-explosions: false\n  optimize-explosions: true",
                "environment:\n  optimize-explosions: true\nenvironment:\n","  optimize-explosions: false",
                "environment:\n  optimize-explosions: 'false'","environment:\n    optimize-explosions: false"})
            assertThrows(IOException.class,()->EngineTool.locate(y,EXPLOSIONS));
        assertThrows(IOException.class,()->EngineTool.locate("region-file-compression=none\nregion-file-compression=deflate",LZ4));
    }
    @Test void twoTogglesAndExternalEditsAreIndependent() throws IOException {
        String s="misc:\n  region-file-cache-size: 256\nchunk-loading-advanced:\n  auto-config-send-distance: false\n";
        Path f=write(SEND.file,s);
        EngineTool.change(root,SEND,false);EngineTool.change(root,CACHE,false);
        String updated=Files.readString(f);
        assertTrue(updated.contains("512")&&updated.contains("true"));
        Files.writeString(f,updated+"another: setting\n");
        EngineTool.change(root,SEND,true);EngineTool.change(root,CACHE,true);
        assertEquals(s+"another: setting\n",Files.readString(f));
    }
    @Test void rollbackChecksOwnershipAndCurrentValue() throws IOException {
        var f=write(TRANSPORT.file,"use-native-transport=true");
        assertThrows(IOException.class,()->EngineTool.change(root,TRANSPORT,true));
        Files.writeString(f,"use-native-transport=false");
        EngineTool.change(root,TRANSPORT,false);Files.writeString(f,"use-native-transport=other");
        assertThrows(IOException.class,()->EngineTool.change(root,TRANSPORT,true));
    }
    @Test void existingUndoFileCannotBeOverwritten() throws IOException {
        var f=write(LZ4.file,"region-file-compression=deflate");
        write(".pulseguard-lz4.undo","old");
        assertThrows(IOException.class,()->EngineTool.change(root,LZ4,false));
        assertTrue(Files.readString(f).contains("deflate"));
    }
}
