package io.pulseguard;

import java.util.Set;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import static org.junit.jupiter.api.Assertions.*;

class MachineGuardTest {
    @Test void malformedOrDestructiveOptionsRejected() {
        for(String path:List.of("piston.action","hopper.action","fluid.action","redstone.action",
                "invalid","bell.side","capacity","piston","note.rate","cooldown-ticks")) {
            YamlConfiguration y=new YamlConfiguration();
            y.set("machines."+path,switch(path) {
                case "piston.action" -> "always";
                case "invalid","piston" -> "bad";
                case "bell.side","capacity" -> 7;
                case "note.rate","cooldown-ticks" -> 0;
                default -> "critical";
            });
            assertThrows(IllegalArgumentException.class,()->new MachineGuard(y,Set.of()),path);
        }
        var d=new MachineGuard(new YamlConfiguration(),Set.of());
        assertEquals(6,d.lines().size());
    }
    @Test void busyAndCriticalPolicies() {
        for (var band:Governor.Band.values()) {
            assertFalse(MachineGuard.Action.OBSERVE.enforce(band));
            assertFalse(MachineGuard.Action.OFF.enforce(band));
            assertEquals(band!=Governor.Band.NORMAL,MachineGuard.Action.BUSY.enforce(band));
            assertEquals(band==Governor.Band.CRITICAL,MachineGuard.Action.CRITICAL.enforce(band));
        }
    }
    private static BlockPistonExtendEvent extend(Block b) {
        return new BlockPistonExtendEvent(b,List.of(),BlockFace.UP);
    }

    @Test void registrationHonorsExclusionsCancellationModeAndClose() {
        var server=MockBukkit.mock();
        try {
            var p=MockBukkit.createMockPlugin();
            var world=server.addSimpleWorld("active");
            var b=world.getBlockAt(-1,65,0);
            b.setType(Material.PISTON);
            var excluded=server.addSimpleWorld("protected").getBlockAt(0,65,0);
            YamlConfiguration y=new YamlConfiguration();
            y.set("machines.piston.action","critical");
            y.set("machines.piston.burst",1);
            y.set("machines.hopper.action","observe");
            y.set("machines.fluid.action","observe");
            MachineGuard g=new MachineGuard(y,Set.of("protected"));
            g.registerExtras(p);
            var pm=server.getPluginManager();
            g.tick(10,Governor.Band.CRITICAL,true);
            var cancelled=extend(b);
            cancelled.setCancelled(true);
            pm.callEvent(cancelled);
            var first=extend(b);
            pm.callEvent(first);
            assertFalse(first.isCancelled());
            var second=extend(b);
            pm.callEvent(second);
            assertTrue(second.isCancelled());
            g.tick(11,Governor.Band.CRITICAL,false);
            var observed=extend(b);
            pm.callEvent(observed);
            assertFalse(observed.isCancelled());
            g.tick(12,Governor.Band.BUSY,true);
            var busy=extend(b);
            pm.callEvent(busy);
            assertFalse(busy.isCancelled());
            g.tick(12,Governor.Band.CRITICAL,true);
            for(int i=0;i<5;i++) {
                var e=extend(excluded);
                pm.callEvent(e);
                assertFalse(e.isCancelled());
            }
            assertTrue(g.lines().get(1).contains("4/2/1"),g.lines().get(1));
            var wire=new BlockRedstoneEvent(b,0,15);
            pm.callEvent(wire);
            assertEquals(15,wire.getNewCurrent());
            assertTrue(g.lines().stream().anyMatch(s->s.contains("红石变化") && s.contains("1/0/0")));
            g.unload(world.getUID());
            assertFalse(g.lines().get(1).contains("active"));
            g.close();
            for(int i=0;i<4;i++) {
                var e=extend(b);
                pm.callEvent(e);
                assertFalse(e.isCancelled());
            }
            assertTrue(g.lines().get(1).contains("4/2/1"));
        } finally { MockBukkit.unmock(); }
    }
}
