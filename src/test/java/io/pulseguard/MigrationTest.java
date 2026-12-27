package io.pulseguard;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;
import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import org.bukkit.event.block.*;
import java.util.*;

class MigrationTest{
    ServerMock server;PulseGuard plugin;Path root,live;
    @BeforeEach void before()throws Exception{
        server=MockBukkit.mock();
        plugin=MockBukkit.load(PulseGuard.class);
        root=plugin.getDataFolder().toPath();live=root.resolve("settings.yml");
        assertTrue(Files.isRegularFile(live));assertFalse(Files.exists(root.resolve("config.yml")));
    }
    @AfterEach void after(){MockBukkit.unmock();}
    String fixture(String file)throws Exception{
        try(var in=MigrationTest.class.getResourceAsStream("/"+file)){
            return new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    YamlConfiguration migrate(String profile)throws Exception{
        Files.delete(live);
        String old=fixture("config.yml"),more=fixture("advanced.yml").replace("profile: vanilla","profile: "+profile);
        Files.writeString(root.resolve("config.yml"),old);Files.writeString(root.resolve("advanced.yml"),more);
        assertTrue(server.executeConsole("pulse","reload").hasSucceeded());
        assertTrue(Files.isRegularFile(live));
        assertEquals(old,Files.readString(root.resolve("config.yml")));assertEquals(more,Files.readString(root.resolve("advanced.yml")));
        YamlConfiguration out=new YamlConfiguration();out.load(live.toFile());
        assertFalse(out.contains("profile"));ConfigFile.check(out);
        assertNull(ConfigFile.read(plugin).target());return out;
    }
    @Test void vanillaStaysNonInvasive()throws Exception{
        var out=migrate("vanilla");
        for(var key:List.of("telemetry.events","telemetry.redstone","distance.view","farm.enabled","drops.enabled","network.enabled"))
            assertFalse(out.getBoolean(key,true));
        assertEquals("off",out.getString("machines.piston.action"));
    }
    @Test void allLegacyOptionsAreFlattened()throws Exception{
        var dense=migrate("dense");assertEquals(96,dense.getInt("limits.natural"));assertTrue(dense.getBoolean("farm.enabled"));
        var exp=migrate("exploration");assertEquals(140,exp.getInt("chunks.new-per-window"));
        var tech=migrate("technical");assertFalse(tech.getBoolean("distance.simulation"));assertFalse(tech.getBoolean("drops.enabled"));
        var custom=migrate("custom");assertTrue(custom.getBoolean("telemetry.events"));assertTrue(custom.getBoolean("distance.view"));
    }
    @Test void missingLegacyHalfNeverOverwritesInputs()throws Exception{
        Files.delete(live);Files.writeString(root.resolve("advanced.yml"),fixture("advanced.yml"));
        assertThrows(java.io.IOException.class,()->ConfigFile.read(plugin));
        assertFalse(Files.exists(live));
    }
    @Test void invalidLegacyNameRemainsRecoverable()throws Exception{
        Files.delete(live);Files.writeString(root.resolve("advanced.yml"),"profile: misspelled");
        Files.writeString(root.resolve("config.yml"),fixture("config.yml"));
        assertThrows(IllegalArgumentException.class,()->ConfigFile.read(plugin));
        assertFalse(Files.exists(live));
    }
    @Test void v1DocumentsDoNotEnableNewGameplayFeatures()throws Exception{
        Files.delete(live);Files.writeString(root.resolve("config.yml"),fixture("config.yml"));
        var input=ConfigFile.read(plugin);
        assertTrue(input.migrated());assertFalse(input.values().getBoolean("drops.enabled"));
        assertFalse(input.values().getBoolean("network.enabled"));assertTrue(input.values().getBoolean("distance.view"));
    }
    @Test void justOneConfiguredLimitSubscribesOnlyToThatKind()throws Exception{
        Files.writeString(live,Files.readString(live).replace("natural: 0","natural: 4"));
        server.executeConsole("pulse","reload");
        assertEquals(1,Arrays.stream(PreCreatureSpawnEvent.getHandlerList().getRegisteredListeners()).filter(r->r.getPlugin()==plugin).count());
        assertEquals(0,Arrays.stream(BlockRedstoneEvent.getHandlerList().getRegisteredListeners()).filter(r->r.getPlugin()==plugin).count());
        assertEquals(0,Arrays.stream(BlockPistonExtendEvent.getHandlerList().getRegisteredListeners()).filter(r->r.getPlugin()==plugin).count());
    }
}
