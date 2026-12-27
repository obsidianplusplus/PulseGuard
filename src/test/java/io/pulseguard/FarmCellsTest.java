package io.pulseguard;

import java.util.UUID;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FarmCellsTest {
    private static final UUID WORLD=new UUID(11,42);
    private static final UUID COW=new UUID(0,1);
    private static final UUID PIG=new UUID(0,2);
    private static final FarmCells.Key K=new FarmCells.Key(WORLD,"pasture",-1,4,77,false);
    private static final FarmCells.Key K2=new FarmCells.Key(WORLD,"pasture",-1,4,77,true);
    private static final FarmCells.Key K3=new FarmCells.Key(WORLD,"pasture",-1,5,77,false);

    @Test void activityIsDeduplicatedAndExpires() {
        var table=new FarmCells(1);
        var c=table.get(K,0,true);
        for(int i=0;i<500;i++) c.touch(COW,true);
        assertEquals(1,c.distinct());
        c.touch(PIG,false);
        assertEquals(2,c.distinct());
        assertEquals(500,table.leaders(50,5).getFirst().paths());
        table.get(K,100,true).touch(PIG,true);
        assertEquals(2,c.distinct());
        assertEquals(501,table.leaders(101,5).getFirst().paths());
        assertEquals(1,table.get(K,200,true).distinct());
        assertEquals(0,table.get(K,450,true).distinct());
        assertTrue(table.leaders(450,5).isEmpty());
    }
    @Test void worldAndHeightAndGroupDoNotShareQuotas() {
        var table=new FarmCells(4);
        var elsewhere=new FarmCells.Key(new UUID(9,9),"other",-1,4,77,false);
        for(var k:List.of(K,K2,K3,elsewhere)) {
            var c=table.get(k,0,true);
            c.touch(COW,true);
            assertFalse(c.excess(FarmCells.Cause.NATURAL,1));
            assertTrue(c.excess(FarmCells.Cause.NATURAL,1));
            assertFalse(c.excess(FarmCells.Cause.SPAWNER,1));
            assertFalse(c.excess(FarmCells.Cause.BREED,0));
            assertFalse(table.get(k,100,true).excess(FarmCells.Cause.NATURAL,1));
        }
        table.unload(WORLD);
        assertEquals(List.of(new FarmCells.Row(elsewhere,1,1,0)),table.leaders(101,5));
    }
    @Test void capRejectsNewSectionsAndEvictsOnlyExpiredEntries() {
        var table=new FarmCells(2);
        table.get(K,0,true).touch(COW,true);
        table.get(K2,50,true).touch(PIG,true);
        assertNull(table.get(K3,150,true));
        assertEquals(1,table.overflow());
        table.get(K,165,true).touch(PIG,true);
        assertNotNull(table.get(K3,200,true));
        assertNull(table.get(K2,200,false));
        assertNotNull(table.get(K,200,false));
    }
    @Test void changedGoalAndInteractionGrantImmediatePassage() {
        var p=new FarmCells.Paths();
        assertFalse(p.repeated(COW,WORLD,-3,65,4,10,6));
        assertTrue(p.repeated(COW,WORLD,-3,65,4,11,6));
        assertFalse(p.repeated(COW,WORLD,-3,65,4,16,6));
        assertFalse(p.repeated(COW,WORLD,-3,66,4,17,6));
        assertTrue(p.repeated(COW,WORLD,-3,66,4,18,6));
        p.protect(COW,19,120);
        assertTrue(p.protectedAt(COW,138));
        assertFalse(p.repeated(COW,WORLD,-3,66,4,20,6));
        assertFalse(p.repeated(COW,WORLD,-3,66,4,139,6));
        p.forget();
        assertFalse(p.repeated(COW,WORLD,-3,66,4,140,6));
        assertFalse(p.repeated(COW,WORLD,-3,66,4,140,0));
    }
    @Test void sectionDefaultsAndBadValues() {
        var y=new YamlConfiguration();
        assertNotNull(new FarmGuard(y,java.util.Set.of()));
        y.set("farm.max-sections",1_000_000);
        assertThrows(IllegalArgumentException.class,()->new FarmGuard(y,java.util.Set.of()));
        y.set("farm.max-sections",1024);
        y.set("farm.enabled","false");
        assertThrows(IllegalArgumentException.class,()->new FarmGuard(y,java.util.Set.of()));
    }
}
