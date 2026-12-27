package io.pulseguard;

import java.util.*;
import java.util.function.Function;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Read-only inventory. The holder (never the title) identifies our own view. */
final class Panel implements Listener {
    private static final int[] SLOTS={10,11,12,13,14,15,16,20,21,22,23,24};
    private static final String[] KEYS={"status","doctor","worlds","chunks","network","farms","drops","machines","hot","incidents","bench","trace"};
    private static final String[] LABELS={"负载概览","诊断建议","世界与视距","区块流量","发送距离","村民与农场","物品合批","机器与电路","区块热点","异常记录","前后对照","主线程采样"};
    private static final Material[] ICONS={Material.CLOCK,Material.SPYGLASS,Material.GRASS_BLOCK,Material.MAP,
            Material.ENDER_PEARL,Material.WHEAT,Material.CHEST,Material.REPEATER,Material.COMPASS,Material.BELL,Material.COMPARATOR,Material.BOOK};
    private static final class Window implements InventoryHolder {
        final Inventory inv;
        Window(){inv=Bukkit.createInventory(this,36,Component.text("PulseGuard  /  性能控制台",NamedTextColor.DARK_AQUA));}
        public Inventory getInventory(){return inv;}
    }
    private final Function<String,List<String>> values;
    private final PulseGuard plugin;
    private final Set<UUID> watching=new HashSet<>();
    private static Window window(Inventory inv) {
        return inv!=null && inv.getSize()==36 && inv.getHolder() instanceof Window w ? w : null;
    }
    Panel(PulseGuard plugin,Function<String,List<String>> values){this.plugin=plugin;this.values=values;}
    void open(Player p) {
        Window w=new Window();
        for(int i=0;i<SLOTS.length;i++) {
            ItemStack stack=new ItemStack(ICONS[i]);
            var meta=stack.getItemMeta();
            meta.displayName(Component.text(LABELS[i],NamedTextColor.AQUA));
            List<Component> lore=new ArrayList<>();
            List<String> lines=values.apply(KEYS[i]);
            if(!lines.isEmpty()) {
                String lead=lines.getFirst();
                for(int off=0;off<lead.length() && off<72;off+=24) {
                    String piece=lead.substring(off,Math.min(off+24,lead.length()));
                    lore.add(Component.text(piece,NamedTextColor.WHITE));
                }
            }
            lore.add(Component.text("点击在聊天栏展开  /pulse "+KEYS[i],NamedTextColor.GRAY));
            meta.lore(lore);
            stack.setItemMeta(meta);w.inv.setItem(SLOTS[i],stack);
        }
        p.openInventory(w.inv);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void click(InventoryClickEvent event) {
        Window owner=window(event.getView().getTopInventory());
        if(owner==null)return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player p)||!p.hasPermission("pulseguard.admin"))return;
        for(int i=0;i<SLOTS.length;i++) if(event.getRawSlot()==SLOTS[i]){
            int selected=i;
            Bukkit.getScheduler().runTask(plugin,()->{
                if(!p.isOnline()||!p.hasPermission("pulseguard.admin")||
                        window(p.getOpenInventory().getTopInventory())!=owner)return;
                p.closeInventory();
                p.sendMessage(Component.text("PulseGuard  /  "+LABELS[selected],NamedTextColor.AQUA));
                values.apply(KEYS[selected]).forEach(p::sendMessage);
            });
            return;
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void drag(InventoryDragEvent event) {
        if(window(event.getView().getTopInventory())!=null)event.setCancelled(true);
    }
    @EventHandler
    public void quit(org.bukkit.event.player.PlayerQuitEvent e){
        watching.remove(e.getPlayer().getUniqueId());
    }
    void toggle(Player p) {
        if(watching.remove(p.getUniqueId()))p.sendMessage("已关闭实时负载栏。");
        else {watching.add(p.getUniqueId());p.sendMessage("已开启实时负载栏。再次 /pulse watch 关闭。");}
    }
    void refresh(Governor.Sample sample, double p99, int heap) {
        if(watching.isEmpty()||sample==null)return;
        Component bar=Component.text(String.format(Locale.ROOT,"%s    %.1f ms    P95 %.1f    P99 %.1f    堆 %d%%",
                    sample.band(),sample.average(),sample.p95(),p99,heap),
                switch(sample.band()){case NORMAL->NamedTextColor.GREEN;case BUSY->NamedTextColor.YELLOW;case CRITICAL->NamedTextColor.RED;});
        watching.removeIf(id->{
            Player p=Bukkit.getPlayer(id);
            if(p==null||!p.hasPermission("pulseguard.admin"))return true;
            p.sendActionBar(bar);
            return false;
        });
    }
    void close(){
        watching.clear();
        for(Player p:Bukkit.getOnlinePlayers())
            if(window(p.getOpenInventory().getTopInventory())!=null)p.closeInventory();
    }
}
