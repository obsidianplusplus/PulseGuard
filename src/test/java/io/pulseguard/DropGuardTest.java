package io.pulseguard;

import com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.damage.DamageSourceMock;
import org.mockbukkit.mockbukkit.entity.*;
import org.mockbukkit.mockbukkit.world.WorldMock;
import static org.junit.jupiter.api.Assertions.*;

class DropGuardTest {
    private ServerMock server;
    private WorldMock world;
    private ZombieMock zombie;
    private DropGuard guard;
    private PlayerMock player;

    @BeforeEach void setUp() {
        server=MockBukkit.mock();
        world=server.addSimpleWorld("orchard");
        player=server.addPlayer();
        zombie=new ZombieMock(server,UUID.randomUUID());
        zombie.setLocation(new Location(world,0,70,0));
        guard=new DropGuard(new YamlConfiguration(),Set.of());
        guard.tick(1,Governor.Band.BUSY,true);
    }
    @AfterEach void cleanup() { MockBukkit.unmock(); }
    private EntityDeathEvent death(LivingEntity victim,List<ItemStack> drops) {
        return new EntityDeathEvent(victim,new DamageSourceMock(DamageType.GENERIC,null,null,null),drops,13);
    }
    private static List<ItemStack> stacks(Material type,int... counts) {
        List<ItemStack> result=new ArrayList<>();
        for (int n:counts) result.add(ItemStack.of(type,n));
        return result;
    }
    private static List<Integer> amounts(List<ItemStack> drops) {
        return drops.stream().map(ItemStack::getAmount).toList();
    }

    @Test void preservesCountsStackCeilingAndExperience() {
        var drops=stacks(Material.BONE,40,40,40);
        drops.addAll(stacks(Material.ENDER_PEARL,9,7,2));
        var event=death(zombie,drops);
        guard.death(event);
        assertEquals(List.of(64,56,16,2),amounts(drops));
        assertEquals(13,event.getDroppedExp());
        assertTrue(guard.lines().getFirst().contains("已压缩 2"));
    }
    @Test void randomConservationAtBothStackLimits() {
        Random rnd=new Random(134687);
        for (int i=0;i<120;i++) {
            guard.tick(i+1,Governor.Band.CRITICAL,true);
            Material type=i%2==0?Material.BONE:Material.ENDER_PEARL;
            int max=type.getMaxStackSize();
            var drops=stacks(type,rnd.ints(16,1,max+1).toArray());
            int before=drops.stream().mapToInt(ItemStack::getAmount).sum();
            guard.death(death(zombie,drops));
            assertEquals(before,drops.stream().mapToInt(ItemStack::getAmount).sum());
            assertEquals((before+max-1)/max,drops.size());
            assertTrue(drops.stream().allMatch(s -> s.getType()==type && s.getAmount()>0 && s.getAmount()<=max));
        }
    }
    @Test void customDataNamesAndMixedTypesAreProtected() {
        var drops=stacks(Material.BONE,1,2,3,4);
        var named=drops.get(1);
        named.editMeta(m -> m.displayName(Component.text("Rare item")));
        var tagged=drops.get(2);
        tagged.editMeta(m -> m.getPersistentDataContainer().set(new NamespacedKey("test","type"),PersistentDataType.INTEGER,4));
        drops.addAll(stacks(Material.ARROW,2,3));
        drops.addAll(stacks(Material.DIAMOND,4,5));
        guard.death(death(zombie,drops));
        assertEquals(List.of(5,2,3,5,4,5),amounts(drops));
        assertSame(named,drops.get(1));
        assertSame(tagged,drops.get(2));
    }
    @Test void observeThresholdCancelledAndPlayerDeaths() {
        var d=stacks(Material.BONE,1,1);
        guard.tick(1,Governor.Band.CRITICAL,false);
        guard.death(death(zombie,d));
        assertTrue(guard.lines().getFirst().contains("可减少 1"));
        guard.tick(2,Governor.Band.NORMAL,true);
        guard.death(death(zombie,d));
        guard.tick(3,Governor.Band.CRITICAL,true);
        var event=death(zombie,d);
        event.setCancelled(true);
        guard.death(event);
        guard.death(death(player,d));
        zombie.customName(Component.text("custom"));
        guard.death(death(zombie,d));
        assertEquals(List.of(1,1),amounts(d));
    }
    @Test void immutableAndSharedInputsFailOpen() {
        var raw=stacks(Material.STRING,3,4);
        guard.death(death(zombie,List.copyOf(raw)));
        assertEquals(List.of(3,4),amounts(raw));
        var d=new ArrayList<>(List.of(raw.getFirst(),raw.getFirst()));
        guard.death(death(zombie,d));
        assertEquals(List.of(3,3),amounts(d));
    }
    @Test void readOnlyCopiesNeverLoseADonor() {
        List<ItemStack> raw=stacks(Material.STRING,3,4);
        List<ItemStack> copies=new AbstractList<>() {
            public int size(){return raw.size();}
            public ItemStack get(int i){return raw.get(i).clone();}
            public ItemStack remove(int i){return raw.remove(i);}
        };
        guard.death(death(zombie,copies));
        assertEquals(List.of(3,4),amounts(raw));
        assertTrue(guard.lines().get(1).contains("不兼容 1"));
    }
    @Test void shearingBothWaysAndHandHarvest() {
        var sheep=new SheepMock(server,UUID.randomUUID());
        sheep.setLocation(zombie.getLocation());
        var shears=ItemStack.of(Material.SHEARS);
        Block b=world.getBlockAt(0,70,0);
        var byHand=new PlayerShearEntityEvent(player,sheep,shears,EquipmentSlot.HAND,stacks(Material.PINK_WOOL,1,1,1));
        guard.byPlayer(byHand);
        assertEquals(List.of(3),amounts(byHand.getDrops()));
        var byMachine=new BlockShearEntityEvent(b,sheep,shears,stacks(Material.GRAY_WOOL,1,1));
        guard.byDispenser(byMachine);
        assertEquals(List.of(2),amounts(byMachine.getDrops()));
        b.setType(Material.SWEET_BERRY_BUSH);
        var picked=new PlayerHarvestBlockEvent(player,b,EquipmentSlot.HAND,stacks(Material.SWEET_BERRIES,1,2));
        guard.harvested(picked);
        assertEquals(List.of(3),amounts(picked.getItemsHarvested()));
    }
    @Test void blockDropRejectsOwnersAndOtherCoordinates() {
        Block b=world.getBlockAt(0,70,0);
        b.setType(Material.CARROTS);
        Item holder=new Pending(server,world,0);
        Item privateDrop=new Pending(server,world,0);
        privateDrop.setOwner(player.getUniqueId());
        Item neighbor=new Pending(server,world,-1);
        List<Item> items=new ArrayList<>(List.of(holder,privateDrop,neighbor,new Pending(server,world,0)));
        var event=new BlockDropItemEvent(b,b.getState(),player,items);
        guard.broken(event);
        assertEquals(3,items.size());
        assertEquals(2,holder.getItemStack().getAmount());
        assertEquals(1,privateDrop.getItemStack().getAmount());
        assertEquals(1,neighbor.getItemStack().getAmount());
    }
    @Test void limitsAndWorldExclusion() {
        YamlConfiguration y=new YamlConfiguration();
        y.set("drops.max-event-stacks",2);
        y.set("drops.max-tick-stacks",2);
        var g=new DropGuard(y,Set.of());
        g.tick(1,Governor.Band.BUSY,true);
        var d=stacks(Material.BONE,1,1,1);
        g.death(death(zombie,d));
        assertEquals(3,d.size());
        d.removeLast();
        g.death(death(zombie,d));
        assertEquals(1,d.size());
        d.add(ItemStack.of(Material.BONE,1));
        g.death(death(zombie,d));
        assertEquals(2,d.size());
        var g2=new DropGuard(y,Set.of(world.getName()));
        g2.tick(2,Governor.Band.BUSY,true);
        g2.death(death(zombie,d));
        assertEquals(2,d.size());
        g.tick(2,Governor.Band.BUSY,true);
        g.death(death(zombie,d));
        assertEquals(List.of(3),amounts(d));
        y.set("drops.max-tick-stacks",1);
        assertThrows(IllegalArgumentException.class,()->new DropGuard(y,Set.of()));
    }
    @Test void xpObserverRespectsCancellationAndOrbValues() {
        var a=new ExperienceOrbMock(server,UUID.randomUUID(),7);
        var b=new ExperienceOrbMock(server,UUID.randomUUID(),3);
        a.setLocation(zombie.getLocation());
        b.setLocation(zombie.getLocation());
        var merge=new ExperienceOrbMergeEvent(a,b);
        merge.setCancelled(true);
        guard.xpMerge(merge);
        assertTrue(merge.isCancelled());
        assertEquals(7,a.getExperience());
        assertEquals(3,b.getExperience());
        assertTrue(guard.lines().getLast().contains("经验 1/1"));
    }

    private static final class Pending extends ItemMock {
        private UUID owner;
        Pending(ServerMock server, World world,int x) {
            super(server,UUID.randomUUID(),ItemStack.of(Material.CARROT));
            setLocation(new Location(world,x+0.5,70,0.5));
        }
        @Override public boolean isInWorld() {return false;}
        @Override public boolean isValid() {return false;}
        @Override public boolean isDead() {return false;}
        @Override public UUID getThrower() {return null;}
        @Override public UUID getOwner() {return owner;}
        @Override public void setOwner(UUID id) {owner=id;}
        @Override public int getPickupDelay() {return 10;}
        @Override public boolean canMobPickup() {return true;}
        @Override public boolean canPlayerPickup() {return true;}
        @Override public int getTicksLived() {return 0;}
        @Override public boolean isUnlimitedLifetime() {return false;}
        @Override public boolean willAge() {return true;}
        @Override public boolean isInvulnerable() {return false;}
        @Override public int getHealth() {return 5;}
    }

    @Test void indexedRecipientsMatchWholeDonorReferenceIncludingBit63(){
        var yaml=new YamlConfiguration();
        yaml.set("drops.max-event-stacks",64);
        var large=new DropGuard(yaml,Set.of());
        var r=new Random(28732);
        Material[] types={Material.BONE,Material.ARROW,Material.STRING,Material.ENDER_PEARL,
                Material.ROTTEN_FLESH,Material.DIAMOND,Material.GUNPOWDER};
        for(int trial=0;trial<90;trial++){
            large.tick(trial+1,Governor.Band.BUSY,true);
            List<ItemStack> input=new ArrayList<>(),survivors=new ArrayList<>();
            int[] target=new int[64];
            for(int i=0;i<64;i++){
                var t=trial==0?Material.BONE:types[r.nextInt(types.length)];
                int n=trial==0?1:r.nextInt(t.getMaxStackSize())+1;
                var item=ItemStack.of(t,n);
                input.add(item);
                int left=n;
                if(t!=Material.DIAMOND){
                    int[] trialCounts=target.clone();
                    for(int j=0;j<survivors.size() && left>0;j++){
                        var old=survivors.get(j);
                        if(old.getType()!=t)continue;
                        int move=Math.min(left,t.getMaxStackSize()-target[j]);
                        trialCounts[j]+=move;left-=move;
                    }
                    if(left==0){target=trialCounts;continue;}
                }
                target[survivors.size()]=n;
                survivors.add(item);
            }
            large.death(death(zombie,input));
            assertEquals(survivors.size(),input.size());
            for(int j=0;j<input.size();j++){
                assertSame(survivors.get(j),input.get(j));
                assertEquals(target[j],input.get(j).getAmount());
            }
        }
    }
}
