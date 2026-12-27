package io.pulseguard;

import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class PluginTest {
    private ServerMock server;
    private TuningWorld world;
    // The upstream mock leaves multiple Paper getters/setters unimplemented.
    private static class TuningWorld extends WorldMock {
        int sim=9, view=10, players=1, spawnTicks=1;
        @Override public int getPlayerCount(){ return players; }
        @Override public int getViewDistance(){ return view; }
        @Override public int getSendViewDistance(){return view;}
        boolean reject;
        @Override public void setViewDistance(int distance){
            if (reject) throw new IllegalStateException("test: setter unavailable");
            view=distance;
        }
        @Override public int getSimulationDistance(){ return sim; }
        @Override public void setSimulationDistance(int distance){ sim=distance; }
        @Override public int getEntityCount(){ return 10; }
        @Override public int getTileEntityCount(){ return 3; }
        @Override public int getChunkCount(){ return 12; }
        @Override public long getTicksPerSpawns(org.bukkit.entity.SpawnCategory cat){return spawnTicks;}
        @Override public void setTicksPerSpawns(org.bukkit.entity.SpawnCategory cat,int val){spawnTicks=val;}
    }
    private PulseGuard plugin;
    private Path config;

    @BeforeEach void setup() {
        server=MockBukkit.mock();
        world=new TuningWorld();
        world.setName("testWorld");
        server.addWorld(world);
        plugin=MockBukkit.load(PulseGuard.class);
        config=plugin.getDataFolder().toPath().resolve("settings.yml");
        assertTrue(plugin.isEnabled());
        // Repeat v2 behavioral tests in the explicit legacy configuration.
        try {
            String old=Files.readString(config).replace("view: false","view: true").replace("simulation: false","simulation: true")
                    .replace("events: false","events: true").replace("adaptive: false","adaptive: true")
                    .replace("network:\n  enabled: false","network:\n  enabled: true").replace("drops:\n  enabled: false","drops:\n  enabled: true")
                    .replace("farm:\n  enabled: false","farm:\n  enabled: true");
            Files.writeString(config,old);
            assertTrue(console("reload").contains("已按配置"));
        } catch(java.io.IOException e){throw new AssertionError(e);}
    }
    @AfterEach void teardown() { MockBukkit.unmock(); }

    private String console(String... args) {
        var result=server.executeConsole("pulse",args);
        assertTrue(result.hasSucceeded());
        var messages=result.getSender();
        StringBuilder all=new StringBuilder();
        String part;
        while ((part=messages.nextMessage())!=null) all.append(part).append('\n');
        return all.toString();
    }
    private void simulate(int count,double ms) {
        for(int i=0;i<count;i++) server.getPluginManager().callEvent(new ServerTickEndEvent(i,ms,0));
    }
    @Test void observeAndStatus() {
        assertTrue(console("status").contains("ADAPTIVE"));
        assertTrue(console("mode","observe").contains("OBSERVE"));
        simulate(600,78);
        assertTrue(console("status").contains("CRITICAL"));
        assertTrue(console("history").contains("BUSY"));
        simulate(1300,14);
        assertTrue(console("status").contains("NORMAL"));
        assertTrue(console("pregen","status").contains("空闲"));
        assertTrue(console("pregen","start","testWorld","0","0","129").contains("128"));
        assertTrue(console("hot","unknown").contains("NATURAL"));
    }
    @Test void invalidReloadRetainsPreviousMode() throws Exception {
        console("mode","observe");
        Files.writeString(config,Files.readString(config).replace("busy-ms: 41","busy-ms: 1"));
        assertTrue(console("reload").contains("未应用"));
        assertTrue(console("status").contains("OBSERVE"));
    }
    @Test void inspectRejectsMissingWorldAndUnloadedChunks() {
        assertTrue(console("inspect","missing","1","2").contains("未加载"));
        assertTrue(console("inspect","testWorld","2147483647","0").contains("越界"));
        assertTrue(console("inspect","testWorld","90000","-4000").contains("未加载"));
        assertTrue(console("inspect","testWorld","notANumber","0").contains("整数"));
    }
    @Test void defaultLimitsDoNotBlockNaturalSpawns() {
        simulate(800,80);
        for(int i=0;i<300;i++) assertFalse(natural(EntityType.ZOMBIE,-1).isCancelled());
        assertTrue(console("status").contains("累计拦截 0"));
    }
    private Path advanced(){return config;}
    @Test void advancedFileFailsAtomicallyAndPreservesMode() throws Exception {
        console("mode","observe");
        String original=Files.readString(advanced());
        Files.writeString(advanced(),original.replace("batch: 12","batch: 0"));
        assertTrue(console("reload").contains("未应用"));
        assertTrue(console("status").contains("OBSERVE"));
        assertTrue(console("farms").contains("农场"));
        assertTrue(console("drops").contains("估算"));
        Files.writeString(advanced(),original);
        assertTrue(console("reload").contains("已按配置"));
        assertTrue(console("status").contains("ADAPTIVE"));
    }
    @Test void localBudgetAdaptsBeforeGlobalLagAndRollsBack() throws Exception {
        Files.writeString(advanced(), Files.readString(advanced()).replace("world-limits: {}","world-limits: {testWorld: 10}"));
        assertTrue(console("reload").contains("已按配置"));
        simulate(800,12);
        assertTrue(console("status").contains("NORMAL"));
        assertEquals(8,world.view);
        assertEquals(7,world.sim);
        assertTrue(console("chunks").contains("4/4"));
        console("mode","observe");
        assertEquals(10,world.view);assertEquals(9,world.sim);
    }
    @Test void legacySelectionCannotOverrideLiveSettings() throws Exception {
        String before=Files.readString(config);
        console("mode","observe");
        assertTrue(console("profile","dense").contains("settings.yml"));
        assertTrue(console("status").contains("OBSERVE"));
        assertEquals(before,Files.readString(config));
        assertTrue(console("core").contains("Core"));
        assertTrue(console("reload").contains("已按配置"));
    }
    @Test void fastFuseRespectsObserveAndAutoRecovery() throws Exception {
        Files.writeString(config,Files.readString(config).replace("natural: 0","natural: 1"));
        console("reload");
        simulate(200,16);
        simulate(8,150);
        assertTrue(console("status").contains("生效中"));
        assertFalse(natural(EntityType.ZOMBIE,0).isCancelled());
        assertTrue(natural(EntityType.ZOMBIE,0).isCancelled());
        console("mode","observe");
        assertFalse(natural(EntityType.ZOMBIE,0).isCancelled());
        assertTrue(console("incidents").contains("快速保护"));
        simulate(100,16);
        assertTrue(console("status").contains("待命"));
    }
    @Test void diagnosticCommandsAndBenchmarkLifecycle() {
        for (String op:new String[]{"network","doctor","incidents","trace","bench","machines","drops","farms","chunks","panel","watch"})
            assertFalse(console(op).isBlank(),op);
        console("mode","observe");
        console("bench","a","10");
        simulate(200,40);
        console("mode","adaptive");
        console("bench","b");
        simulate(200,30);
        assertTrue(console("bench").contains("-10.00 ms"));
        assertTrue(console("trace","start","10").contains("已开启"));
        assertTrue(console("trace","stop").contains("已结束"));
    }
    @Test void playerPanelAndPermissions() {
        var player=server.addPlayer("Staff");
        var cmd=plugin.getCommand("pulse");
        assertNotNull(cmd);
        assertFalse(player.hasPermission("pulseguard.admin"));
        assertTrue(plugin.onTabComplete(player,cmd,"pulse",new String[]{""}).isEmpty());
        player.setOp(true);
        assertTrue(player.performCommand("pulse panel"));
        assertEquals(36,player.getOpenInventory().getTopInventory().getSize());
        assertEquals(org.bukkit.Material.CLOCK,player.getOpenInventory().getTopInventory().getItem(10).getType());
        var opened=player.getOpenInventory().getTopInventory();
        var click=new org.bukkit.event.inventory.InventoryClickEvent(player.getOpenInventory(),
                org.bukkit.event.inventory.InventoryType.SlotType.CONTAINER,10,
                org.bukkit.event.inventory.ClickType.LEFT,org.bukkit.event.inventory.InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(click);
        assertTrue(click.isCancelled());
        server.getScheduler().performTicks(1);
        assertNotSame(opened,player.getOpenInventory().getTopInventory());
        assertTrue(player.performCommand("pulse watch"));
        simulate(200,12);
        assertTrue(player.performCommand("pulse watch"));
    }
    @Test void playerSendOverrideReturnsToWorldAndRespectsExternalChanges() {
        class Client extends org.mockbukkit.mockbukkit.entity.PlayerMock {
            int send=-1;
            Client(){super(PluginTest.this.server,"IdleCase");}
            @Override public int getClientViewDistance(){return 16;}
            @Override public int getSendViewDistance(){return send;}
            @Override public void setSendViewDistance(int distance){send=distance;}
        }
        Client client=new Client();
        client.setLocation(new Location(world,0,80,0));
        var state=new ClientBudget.State();
        state.apply(client,ClientBudget.Reason.AWAY,4);
        assertEquals(8,client.send);
        state.apply(client,ClientBudget.Reason.AWAY,4);
        assertEquals(6,client.send);
        state.release(client);
        assertEquals(-1,client.send);
        state.apply(client,ClientBudget.Reason.AWAY,4);
        client.send=9;
        state.release(client);
        assertEquals(9,client.send);
        assertTrue(state.conflict);
    }
    @Test void generatedReportIsLocalAndRateLimited() throws Exception {
        simulate(400,35);
        assertTrue(console("report").contains("排队"));
        server.getScheduler().performTicks(1);
        server.getScheduler().waitAsyncTasksFinished();
        try(var files=Files.list(config.resolveSibling("reports"))) {
            String html=Files.readString(files.filter(f->f.toString().endsWith(".html")).findFirst().orElseThrow());
            assertTrue(html.contains("testWorld"));
            assertTrue(html.contains("P99"));
            assertTrue(html.contains("polyline"));
            assertFalse(html.contains("<script"));
        }
        assertTrue(console("report").contains("冷却"));
    }
    private PreCreatureSpawnEvent natural(EntityType type, int x) {
        var event=new PreCreatureSpawnEvent(new Location(world,x,64,0),type,SpawnReason.NATURAL);
        server.getPluginManager().callEvent(event);
        return event;
    }
    @Test void gradualDistanceAndRestoration() {
        simulate(400,75);
        assertEquals(9,world.view);
        assertEquals(8,world.sim);
        simulate(600,75);
        assertEquals(7,world.view);
        assertEquals(6,world.sim);
        assertTrue(console("worlds").contains("7/6"));
        simulate(1800,20);
        assertEquals(10,world.view);
        assertEquals(9,world.sim);
        simulate(1000,75);
        world.view=12;
        console("mode","observe");
        assertEquals(12,world.view);
        assertEquals(9,world.sim);
    }

    @Test void failedRestoreDoesNotBecomeNewBaseline() {
        simulate(800,75);
        world.reject=true;
        console("mode","observe");
        assertTrue(console("worlds").contains("待重试"));
        assertEquals(7,world.view);
        world.reject=false;
        simulate(400,20);
        assertEquals(10,world.view);
    }

    @Test void unloadRestoresOwnedProperties() throws Exception {
        Files.writeString(config,Files.readString(config).replace("enabled: false","enabled: true"));
        assertTrue(console("reload").contains("已按配置"));
        simulate(800,80);
        assertEquals(3,world.spawnTicks);
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(1,world.spawnTicks);
        assertEquals(10,world.view);
        assertEquals(9,world.sim);
    }

    @Test void excludeIgnoresHotWorld() throws Exception {
        Files.writeString(config,Files.readString(config).replace("excluded-worlds: []","excluded-worlds: [testWorld]"));
        console("reload");
        simulate(1000,75);
        assertEquals(10,world.view);
        assertEquals(9,world.sim);
        assertFalse(natural(EntityType.ZOMBIE,-1).isCancelled());
        assertTrue(console("hot","natural").contains("暂无"));
    }

    @Test void gateAndReset() throws Exception {
        Files.writeString(config,Files.readString(config).replace("natural: 0","natural: 1")
                .replace("spawner: 0","spawner: 1").replace("idle-path-gap: 0","idle-path-gap: 5")
                .replace("hopper: false","hopper: true"));
        assertTrue(console("reload").contains("已按配置"));
        simulate(600,80);
        assertFalse(natural(EntityType.ZOMBIE,-1).isCancelled());
        var denied=natural(EntityType.ZOMBIE,-2);
        assertTrue(denied.isCancelled());
        assertTrue(denied.shouldAbortSpawn());
        assertFalse(natural(EntityType.ZOMBIE,0).isCancelled());
        assertFalse(natural(EntityType.COW,-1).isCancelled());
        for(int i=0;i<2;i++) {
            var spawn=new PreSpawnerSpawnEvent(new Location(world,16,64,0),EntityType.ZOMBIE,new Location(world,15,64,0));
            server.getPluginManager().callEvent(spawn);
            assertEquals(i==1,spawn.isCancelled());
        }
        assertTrue(console("hot","spawner").contains("0/0"));
        console("mode","observe");
        assertFalse(natural(EntityType.ZOMBIE,-2).isCancelled());
        assertTrue(console("status").contains("NATURAL=1"));
    }
}
