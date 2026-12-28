package io.pulseguard.lab;

import io.pulseguard.PulseGuard;
import java.lang.reflect.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.*;
import static org.junit.jupiter.api.Assertions.*;

public class ComputeActivationTest {
    @TempDir Path dir;
    private Path marker;
    @BeforeEach void setup() throws IOException {marker=Files.writeString(dir.resolve("probe.jar"),"first");}

    @Test void changedBytecodeOrSelectionForcesFallback() throws Exception {
        String proof=ComputeGate.receipt(marker,"M002,W003");
        try (var c=ComputeEngine.open(marker,proof)) {
            assertTrue(c.available("M002"));
            assertFalse(c.available("N014"));
            assertEquals(6,c.planInsertion(new int[]{1},new int[]{2},1,8).leftover());
            assertThrows(IllegalStateException.class,()->c.readVarInt(null,1,1));
            assertThrows(UnsupportedOperationException.class,()->c.enabled().clear());
        }
        assertThrows(IllegalArgumentException.class,()->ComputeEngine.open(marker,proof.replace("W003","W004")));
        Files.writeString(marker,"second");
        assertThrows(IllegalArgumentException.class,()->ComputeEngine.open(marker,proof));
        Files.delete(marker);
        assertThrows(IOException.class,()->ComputeEngine.open(marker,proof));
    }

    @Test void rejectsTyposAndOldIds() {
        for(String s:List.of("","M001,M001","E000","M01","N051","W100","W003,","M001,all","*"," E001"))
            assertThrows(IllegalArgumentException.class,()->ComputeGate.parse(s),s);
    }

    @Test void closedServiceBlocksAll200BeforeTouchingInput() throws Exception {
        var engine=ComputeEngine.open(marker,ComputeGate.receipt(marker,"all"));
        assertEquals(200,engine.enabled().size());
        engine.close();
        int calls=0;
        for(var type:List.of(EntityKernels.class,MechanicsKernels.class,NetworkKernels.class,WorldKernels.class)) {
            for(Method m:type.getDeclaredMethods()){
                if(m.isSynthetic()||Modifier.isPrivate(m.getModifiers())||!Modifier.isStatic(m.getModifiers()))continue;
                var f=ComputeEngine.class.getMethod(m.getName(),m.getParameterTypes());
                Object[] args=Arrays.stream(f.getParameterTypes()).map(c->c.isPrimitive()?Array.get(Array.newInstance(c,1),0):null).toArray();
                InvocationTargetException error=assertThrows(InvocationTargetException.class,()->f.invoke(engine,args));
                assertInstanceOf(IllegalStateException.class,error.getCause());
                calls++;
            }
        }
        assertEquals(200,calls);
    }

    @Test void unverifiedStartupLeavesThePluginUsable(){
        var server=MockBukkit.mock();
        String previous=System.getProperty("pulseguard.compute");
        try {
            System.setProperty("pulseguard.compute","bad");
            PulseGuard plugin=MockBukkit.load(PulseGuard.class);
            assertTrue(plugin.isEnabled());
            assertNull(server.getServicesManager().load(ComputeEngine.class));
        } finally {
            if(previous==null) System.clearProperty("pulseguard.compute"); else System.setProperty("pulseguard.compute",previous);
            MockBukkit.unmock();
        }
    }

    public static class TestPlugin extends PulseGuard {
        @Override protected File getFile() { return new File(System.getProperty("compute.test.jar")); }
    }

    @Test void serviceIsRemovedAndOldHandlesCloseOnDisable() throws Exception {
        var server=MockBukkit.mock();
        String previous=System.getProperty("pulseguard.compute");
        try {
            System.setProperty("compute.test.jar",marker.toString());
            System.setProperty("pulseguard.compute",ComputeGate.receipt(marker,"M002,E017"));
            String yaml = "name: PulseGuard\nversion: 7.1.0\nmain: "+TestPlugin.class.getName()+"\napi-version: '1.21.11'\n";
            var input=new ByteArrayInputStream(yaml.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            PulseGuard plugin=MockBukkit.loadWith(TestPlugin.class,input);
            var manager=server.getServicesManager();
            var engine=manager.load(ComputeEngine.class);
            assertNotNull(engine);
            assertEquals(Set.of("M002","E017"),engine.enabled());
            assertEquals(3,engine.planInsertion(new int[]{-1},new int[]{4},1,7).leftover());
            server.getPluginManager().disablePlugin(plugin);
            assertNull(manager.load(ComputeEngine.class));
            assertTrue(engine.enabled().isEmpty());
        } finally {
            if(previous==null) System.clearProperty("pulseguard.compute"); else System.setProperty("pulseguard.compute",previous);
            System.clearProperty("compute.test.jar");
            MockBukkit.unmock();
        }
    }
}
