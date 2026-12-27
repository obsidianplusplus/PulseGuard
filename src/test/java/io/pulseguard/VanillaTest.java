package io.pulseguard;

import org.bukkit.event.HandlerList;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import org.mockbukkit.mockbukkit.*;
import org.junit.jupiter.api.*;
import java.util.Arrays;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class VanillaTest {
    ServerMock server;
    PulseGuard plugin;
    @BeforeEach void start(){server=MockBukkit.mock();plugin=MockBukkit.load(PulseGuard.class);}
    @AfterEach void stop(){MockBukkit.unmock();}
    int count(HandlerList l){
        return (int)Arrays.stream(l.getRegisteredListeners()).filter(r->r.getPlugin()==plugin).count();
    }
    void change(String name){
        var path=plugin.getDataFolder().toPath().resolve("settings.yml");
        try {
            String text=java.nio.file.Files.readString(path);
            boolean on=name.equals("custom");
            java.nio.file.Files.writeString(path,text.replace("redstone: "+(!on),"redstone: "+on));
        } catch(java.io.IOException ex){throw new AssertionError(ex);}
        assertTrue(server.executeConsole("pulse","reload").hasSucceeded());
    }
    void set(Object... pairs)throws Exception{
        var p=plugin.getDataFolder().toPath().resolve("settings.yml");
        var y=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(p.toFile());
        for(int i=0;i<pairs.length;i+=2)y.set((String)pairs[i],pairs[i+1]);
        y.save(p.toFile());
        assertTrue(server.executeConsole("pulse","reload").hasSucceeded());
    }
    @Test void onlyRequestedDropsRegisterAndMergeFastPathCanStayFree()throws Exception{
        var xp=com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent.getHandlerList();
        var merge=org.bukkit.event.entity.ItemMergeEvent.getHandlerList();
        var harvest=org.bukkit.event.player.PlayerHarvestBlockEvent.getHandlerList();
        var shear=org.bukkit.event.player.PlayerShearEntityEvent.getHandlerList();
        set("drops.enabled",true,"drops.mob-loot",false,"drops.block-break",false,
                "drops.harvest",true,"drops.shearing",false,"drops.merge-stats",false);
        assertEquals(1,count(harvest));
        for(var l:List.of(shear,xp,merge,BlockDropItemEvent.getHandlerList(),
                org.bukkit.event.entity.EntityDeathEvent.getHandlerList()))assertEquals(0,count(l));
        set("drops.merge-stats",true,"drops.harvest",false,"drops.shearing",true);
        assertEquals(0,count(harvest));assertEquals(1,count(xp));assertEquals(1,count(merge));assertEquals(1,count(shear));
        set("drops.enabled",false);assertEquals(0,count(xp));assertEquals(0,count(shear));
    }
    @Test void disabledFarmRulesAvoidUnneededHandlers()throws Exception{
        var hurt=org.bukkit.event.entity.EntityDamageEvent.getHandlerList();
        var breed=org.bukkit.event.entity.EntityBreedEvent.getHandlerList();
        var spawn=org.bukkit.event.entity.CreatureSpawnEvent.getHandlerList();
        set("farm.enabled",true,"farm.villager-repeat-ticks",0,"farm.livestock-repeat-ticks",0);
        assertEquals(0,count(hurt));assertEquals(0,count(breed));assertEquals(1,count(spawn));
        assertEquals(1,count(EntityPathfindEvent.getHandlerList()));
        set("farm.natural-limit",3,"farm.breeding-limit",1);
        assertEquals(1,count(hurt));assertEquals(1,count(breed));assertEquals(2,count(spawn));
        set("farm.enabled",false);assertEquals(0,count(hurt));assertEquals(0,count(spawn));
    }
    @Test void pathOnlyKeepsListenerWithoutChunkTable()throws Exception{
        set("limits.idle-path-gap",3);
        assertEquals(1,count(EntityPathfindEvent.getHandlerList()));
        assertEquals(0,count(PreCreatureSpawnEvent.getHandlerList()));
        assertTrue(server.executeConsole("pulse","hot").hasSucceeded());
        set("limits.idle-path-gap",0);assertEquals(0,count(EntityPathfindEvent.getHandlerList()));
    }
    @Test void defaultIsLowCostAndNeverRegistersGameplayEvents(){
        for(var list:List.of(BlockPistonExtendEvent.getHandlerList(),BlockRedstoneEvent.getHandlerList(),
                ItemSpawnEvent.getHandlerList(),EntityPathfindEvent.getHandlerList(),PreCreatureSpawnEvent.getHandlerList(),
                HopperInventorySearchEvent.getHandlerList(),InventoryMoveItemEvent.getHandlerList(),
                BlockFromToEvent.getHandlerList(),NotePlayEvent.getHandlerList(),TNTPrimeEvent.getHandlerList()))
            assertEquals(0,count(list));
        assertEquals(1,count(ChunkLoadEvent.getHandlerList()));
    }
    @Test void repeatedSwitchesReturnToExactlyOneFlowListener(){
        for(int i=0;i<4;i++){
            change("custom");
            assertEquals(1,count(BlockRedstoneEvent.getHandlerList()));
            assertEquals(1,count(ChunkLoadEvent.getHandlerList()));
            assertEquals(0,count(InventoryMoveItemEvent.getHandlerList()));
            change("vanilla");
            assertEquals(0,count(BlockRedstoneEvent.getHandlerList()));
            assertEquals(1,count(ChunkLoadEvent.getHandlerList()));
            assertEquals(0,count(EntityPathfindEvent.getHandlerList()));
        }
    }
    @Test void brokerAndReadOnlyEngineHelpAreAvailable(){
        assertNotNull(plugin.chunks());assertSame(plugin.chunks(),plugin.chunks());
        assertTrue(server.executeConsole("pulse","engine").hasSucceeded());
        assertTrue(server.executeConsole("pulse","decor","preview").hasSucceeded());
    }
    @Test void profileBlocksAllAutonomousModifications(){
        var a=new org.bukkit.configuration.file.YamlConfiguration();
        var b=new org.bukkit.configuration.file.YamlConfiguration();
        LegacyProfile.VANILLA.overlay(a,b);
        for(String key:List.of("distance.simulation","distance.view","monster-pacing.enabled"))
            assertFalse(a.getBoolean(key,true));
        for(String key:List.of("network.enabled","farm.enabled","drops.enabled","chunks.adaptive"))
            assertFalse(b.getBoolean(key,true));
        for(String s:List.of("piston","bell","redstone","dispenser","note","fluid","hopper"))
            assertEquals("off",b.getString("machines."+s+".action"));
    }
}
