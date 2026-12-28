package io.pulseguard;

import com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent;
import java.util.*;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Coalesces only pending plain drops within one event. Does not search for, spawn,
 * remove, teleport or retain entities across events, or intercept XP pickups.
 */
final class DropGuard implements Listener {
    private static final Set<String> MOBS = Set.of("ZOMBIE","HUSK","DROWNED","SKELETON","STRAY","BOGGED",
            "SPIDER","CAVE_SPIDER","CREEPER","SLIME","MAGMA_CUBE","BLAZE","ENDERMAN","WITCH","GUARDIAN",
            "ZOMBIFIED_PIGLIN","CHICKEN","COW","PIG","SHEEP","RABBIT","COD","SALMON","SQUID","GLOW_SQUID");
    private static final Set<String> LOOT = Set.of("ROTTEN_FLESH","BONE","ARROW","GUNPOWDER","STRING",
            "SPIDER_EYE","SLIME_BALL","MAGMA_CREAM","BLAZE_ROD","ENDER_PEARL","REDSTONE","GLOWSTONE_DUST",
            "GLASS_BOTTLE","STICK","SUGAR","GOLD_NUGGET","PRISMARINE_SHARD","PRISMARINE_CRYSTALS",
            "FEATHER","LEATHER","RABBIT_HIDE","BEEF","COOKED_BEEF","PORKCHOP","COOKED_PORKCHOP",
            "MUTTON","COOKED_MUTTON","CHICKEN","COOKED_CHICKEN","RABBIT","COOKED_RABBIT",
            "COD","COOKED_COD","SALMON","COOKED_SALMON","INK_SAC","GLOW_INK_SAC");
    private static final Set<String> BLOCKS = Set.of("WHEAT","CARROTS","POTATOES","BEETROOTS","NETHER_WART",
            "COCOA","MELON","GLOWSTONE","SEA_LANTERN","CLAY","AMETHYST_CLUSTER","GRAVEL","BOOKSHELF",
            "NETHER_GOLD_ORE","NETHER_QUARTZ_ORE","GILDED_BLACKSTONE");
    private static final Set<String> MINED = Set.of("WHEAT","WHEAT_SEEDS","CARROT","POTATO","BEETROOT",
            "BEETROOT_SEEDS","NETHER_WART","COCOA_BEANS","MELON_SLICE","GLOWSTONE_DUST","PRISMARINE_CRYSTALS",
            "CLAY_BALL","AMETHYST_SHARD","FLINT","BOOK","GOLD_NUGGET","QUARTZ","REDSTONE","LAPIS_LAZULI",
            "COAL","DIAMOND","EMERALD","RAW_COPPER","RAW_IRON","RAW_GOLD");
    private static final Set<String> HARVEST = Set.of("SWEET_BERRIES","GLOW_BERRIES");
    private enum Source { MOB, BLOCK, HARVEST, PLAYER_SHEAR, DISPENSER_SHEAR }

    // Subscribe only to requested sources. The suite owns and unregisters each listener.
    void subscribe(List<Listener> target){
        if(!enabled)return;
        if(mobs) target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
            public void onDeath(EntityDeathEvent e){death(e);}
        });
        if(blocks) target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
            public void onBroken(BlockDropItemEvent e){broken(e);}
        });
        if(harvest) target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
            public void onHarvested(PlayerHarvestBlockEvent e){harvested(e);}
        });
        if(shear) target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
            public void onByplayer(PlayerShearEntityEvent e){byPlayer(e);}
            @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
            public void onBydispenser(BlockShearEntityEvent e){byDispenser(e);}
        });
        if(mergeStats) target.add(new Listener(){
            @EventHandler(priority=EventPriority.MONITOR)
            public void onItemmerge(ItemMergeEvent e){itemMerge(e);}
            @EventHandler(priority=EventPriority.MONITOR)
            public void onXpmerge(ExperienceOrbMergeEvent e){xpMerge(e);}
        });
    }

    private final Set<String> excluded;
    private final boolean enabled, mobs, blocks, harvest, shear, mergeStats;
    private final int eventLimit, tickLimit;
    private final Governor.Band threshold;
    private boolean apply, closed, estimating;
    private int remaining;
    private long checked, candidates, skipped, incompatible, merges, xpMerges, cancelledItems, cancelledXp;
    private final long[] saved = new long[Source.values().length];

    DropGuard(YamlConfiguration yaml, Set<String> excluded) {
        if (yaml.contains("drops") && !yaml.isConfigurationSection("drops"))
            throw new IllegalArgumentException("drops 必须是配置节");
        this.excluded=Set.copyOf(excluded);
        enabled=flag(yaml,"enabled");
        mobs=flag(yaml,"mob-loot");
        blocks=flag(yaml,"block-break");
        harvest=flag(yaml,"harvest");
        shear=flag(yaml,"shearing");
        mergeStats=flag(yaml,"merge-stats");
        eventLimit=limit(yaml,"max-event-stacks",32,2,64);
        tickLimit=limit(yaml,"max-tick-stacks",256,eventLimit,4096);
        remaining=tickLimit;
        try { threshold=Governor.Band.valueOf(yaml.getString("drops.activate-at","BUSY").toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("drops.activate-at 必须为 NORMAL、BUSY 或 CRITICAL");
        }
    }

    private static boolean flag(YamlConfiguration c, String name) {
        String key="drops."+name;
        if (c.contains(key) && !c.isBoolean(key)) throw new IllegalArgumentException(key+" 必须为布尔值");
        return c.getBoolean(key,true);
    }
    private static int limit(YamlConfiguration c,String name,int fallback,int min,int max) {
        String key="drops."+name;
        int value=c.getInt(key,fallback);
        if ((c.contains(key) && !c.isInt(key)) || value<min || value>max)
            throw new IllegalArgumentException(key+" 必须为 "+min+" 到 "+max+" 的整数");
        return value;
    }
    void tick(long tick, Governor.Band band, boolean adaptive) {
        apply=adaptive && band.compareTo(threshold)>=0;
        estimating=!adaptive;
        remaining=tickLimit;
    }
    void unload(UUID world) { /* No world or entity references are retained. */ }
    void close() { closed=true; apply=false; }
    private boolean active(World w) { return enabled && !closed && !excluded.contains(w.getName()); }
    private boolean admit(int size, World world) {
        if ((!apply && !estimating) || size<2 || !active(world)) return false;
        if (size>eventLimit || size>remaining) { skipped++; return false; }
        remaining-=size;
        checked+=size;
        return true;
    }
    private static boolean regular(Entity entity) {
        return entity.customName()==null && entity.getScoreboardTags().isEmpty()
                && entity.getPersistentDataContainer().isEmpty();
    }
    private static boolean plain(ItemStack stack, Source source) {
        if (stack==null || stack.getAmount()<1 || stack.getAmount()>=stack.getMaxStackSize()) return false;
        String name=stack.getType().name();
        boolean known=switch (source) {
            case MOB -> LOOT.contains(name);
            case BLOCK -> MINED.contains(name);
            case HARVEST -> HARVEST.contains(name);
            case PLAYER_SHEAR, DISPENSER_SHEAR -> name.endsWith("_WOOL");
        };
        // Compare against a fresh default stack, not just against the other drop.
        if (!known) return false;
        ItemStack standard=ItemStack.of(stack.getType());
        return stack.hasItemMeta()==standard.hasItemMeta() && stack.isSimilar(standard);
    }
    private static boolean pending(Item item, Block origin) {
        if (item.isValid() || item.isInWorld() || item.isDead() || item.getOwner()!=null || item.getThrower()!=null
                || item.getPickupDelay()!=10 || !item.canMobPickup() || !item.canPlayerPickup()
                || item.getTicksLived()>1 || item.isUnlimitedLifetime() || !item.willAge() || item.isInvulnerable()
                || item.getHealth()!=5 || !regular(item)) return false;
        Location pos=item.getLocation();
        return origin.getWorld().equals(pos.getWorld()) && origin.getX()==pos.getBlockX()
                && origin.getY()==pos.getBlockY() && origin.getZ()==pos.getBlockZ();
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void death(EntityDeathEvent event) {
        if (!mobs || event.isCancelled() || event instanceof PlayerDeathEvent || event.getEntity() instanceof Player
                || !(event.getEntity() instanceof Mob mob) || !admit(event.getDrops().size(),mob.getWorld())) return;
        if (!MOBS.contains(mob.getType().name()) || !regular(mob)) return;
        process(event.getDrops(),Source.MOB,null,null);
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void broken(BlockDropItemEvent event) {
        if (!blocks || event.isCancelled() || !admit(event.getItems().size(),event.getBlock().getWorld())) return;
        String name=event.getBlockState().getType().name();
        if (!BLOCKS.contains(name) && !name.endsWith("_ORE")) return;
        process(event.getItems(),Source.BLOCK,event.getBlock(),null);
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void harvested(PlayerHarvestBlockEvent event) {
        if (!harvest || event.isCancelled() || !admit(event.getItemsHarvested().size(),event.getHarvestedBlock().getWorld())) return;
        Material type=event.getHarvestedBlock().getType();
        if (type==Material.SWEET_BERRY_BUSH || type==Material.CAVE_VINES || type==Material.CAVE_VINES_PLANT)
            process(event.getItemsHarvested(),Source.HARVEST,null,null);
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void byPlayer(PlayerShearEntityEvent event) {
        if (shear && !event.isCancelled() && event.getEntity() instanceof Sheep sheep
                && admit(event.getDrops().size(),sheep.getWorld()) && regular(sheep))
            process(event.getDrops(),Source.PLAYER_SHEAR,null,event::setDrops);
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void byDispenser(BlockShearEntityEvent event) {
        if (shear && !event.isCancelled() && event.getEntity() instanceof Sheep sheep
                && admit(event.getDrops().size(),sheep.getWorld()) && regular(sheep))
            process(event.getDrops(),Source.DISPENSER_SHEAR,null,event::setDrops);
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void itemMerge(ItemMergeEvent event) {
        if (!mergeStats || !active(event.getTarget().getWorld())) return;
        merges++;
        if (event.isCancelled()) cancelledItems++;
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void xpMerge(ExperienceOrbMergeEvent event) {
        if (!mergeStats || !active(event.getMergeTarget().getWorld())) return;
        xpMerges++;
        if (event.isCancelled()) cancelledXp++;
    }

    /**
     * Only whole donors are folded away. A donor may fill several previous stacks,
     * e.g. three stacks of 40 become 64 + 56. The dry run uses the exact same plan.
     * Paper exposes a read-only shearing list and a setter. For death drops, keep
     * surviving stack objects in place so the server's per-drop callbacks survive.
     */
    private void process(List<?> list, Source source, Block origin, Consumer<List<ItemStack>> replace) {
        int n=list.size();
        var stacks=new ItemStack[n];
        var amounts=new int[n];
        var allocation=new int[n];
        var entities=origin==null?null:new Item[n];
        var identities=new IdentityHashMap<ItemStack,Boolean>(n);
        var ids=origin==null?null:new HashSet<UUID>();
        try {
            for (int i=0;i<n;i++) {
                ItemStack held;
                if (origin!=null) {
                    Item item=(Item)list.get(i);
                    if (!ids.add(item.getUniqueId())) return;
                    if (!pending(item,origin)) continue;
                    entities[i]=item;
                    held=item.getItemStack();
                } else held=(ItemStack)list.get(i);
                if (!plain(held,source)) continue;
                if (identities.put(held,true)!=null) return; // Same mutable stack repeated in a synthetic event.
                stacks[i]=held;
                amounts[i]=held.getAmount();
            }
        } catch (UnsupportedOperationException ex) {
            incompatible++;
            return;
        }
        // There are at most 64 positions per event. A bucket collision only causes a
        // type comparison. The lowest set bit is always the earliest remaining donor target.
        int removed=0;
        long gone=0, open=0;
        long[] buckets=n>=8?new long[16]:null;
        for (int i=0;i<n;i++) {
            if (amounts[i]==0) continue;
            Material type=stacks[i].getType();
            int bucket=buckets==null?0:System.identityHashCode(type)&15;
            long candidatesMask=buckets==null?open:open & buckets[bucket];
            long credited=0;
            int left=amounts[i];
            for(long bits=candidatesMask;bits!=0 && left>0;bits&=bits-1) {
                int k=Long.numberOfTrailingZeros(bits);
                ItemStack target=stacks[k];
                if(target.getType()!=type)continue;
                int space=target.getMaxStackSize()-amounts[k];
                if(space<=0 || !target.isSimilar(stacks[i]))continue;
                allocation[k]=Math.min(space,left);
                left-=allocation[k];
                credited|=1L<<k;
            }
            if(left!=0){
                open|=1L<<i;
                if(buckets!=null)buckets[bucket]|=1L<<i;
                continue;
            }
            candidates++;
            if (apply && replace==null) {
                try {
                    for(long bits=credited;bits!=0;bits&=bits-1){
                        int k=Long.numberOfTrailingZeros(bits);
                        write(stacks,entities,k,amounts[k]+allocation[k]);
                    }
                    // Rank the surviving position without rescanning untouched entries.
                    for(long bits=credited|(1L<<i);bits!=0;bits&=bits-1){
                        int k=Long.numberOfTrailingZeros(bits);
                        Object obj=list.get(k-Long.bitCount(gone & ((1L<<k)-1)));
                        ItemStack current=entities==null?(ItemStack)obj:((Item)obj).getItemStack();
                        int expected=amounts[k]+(k==i?0:allocation[k]);
                        if(current.getAmount()!=expected || !current.isSimilar(stacks[k]))
                            throw new IllegalStateException("Drop change was not retained");
                    }
                    list.remove(i-removed);
                } catch (RuntimeException ex) {
                    for(long bits=credited;bits!=0;bits&=bits-1){
                        int k=Long.numberOfTrailingZeros(bits);
                        write(stacks,entities,k,amounts[k]);
                    }
                    incompatible++;
                    return;
                }
                saved[source.ordinal()]++;
                gone|=1L<<i;
            }
            for(long bits=credited;bits!=0;bits&=bits-1){
                int k=Long.numberOfTrailingZeros(bits);
                amounts[k]+=allocation[k];
                if(amounts[k]>=stacks[k].getMaxStackSize())open&=~(1L<<k);
            }
            amounts[i]=0;
            removed++;
        }
        if (apply && replace!=null && removed>0) {
            List<ItemStack> updated=new ArrayList<>(n-removed);
            for (int i=0;i<n;i++) {
                if (stacks[i]==null) updated.add((ItemStack)list.get(i));
                else if (amounts[i]>0) updated.add(stacks[i].asQuantity(amounts[i]));
            }
            replace.accept(updated);
            saved[source.ordinal()]+=removed;
        }
    }

    private static void write(ItemStack[] stacks,Item[] entities,int index,int amount) {
        if (entities==null) stacks[index].setAmount(amount);
        else entities[index].setItemStack(stacks[index].asQuantity(amount));
    }

    List<String> lines() {
        if (!enabled || closed) return List.of("掉落合批已关闭");
        return List.of("掉落合批 "+(apply?"执行中":estimating?"仅估算":"低负载待命")+"（触发档位 "+threshold+"）  检查 "+checked+
                " 堆，可减少 "+candidates+" 堆，已压缩 "+Arrays.stream(saved).sum()+" 堆",
                "死亡 "+saved[0]+"  方块 "+saved[1]+"  采摘 "+saved[2]+"  手动剪羊 "+saved[3]+"  发射器剪羊 "+saved[4]+
                        "  超预算跳过 "+skipped+" 场  不兼容 "+incompatible+" 场",
                mergeStats?"原版合并事件 / 已取消  物品 "+merges+"/"+cancelledItems+"  经验 "+xpMerges+"/"+cancelledXp:
                        "原版合并统计已关闭");
    }
}
