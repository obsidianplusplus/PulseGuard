package io.pulseguard;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import java.util.*;

/** Only controls outbound chunk distance, not the player's simulation or loading radius. */
final class ClientBudget implements Listener {
    enum Reason { FREE, AWAY, LATENCY }
    static final class Signal {
        int strikes;
        Reason measure(Player player,Governor.Band band,Options o) {
            // Motion wins over idle time. Ping only participates in the remaining, overloaded branch.
            if(player.isGliding()||player.isInsideVehicle()||player.isFlying()) {
                strikes=0;
                return Reason.FREE;
            }
            int idle=(int)Math.min(Integer.MAX_VALUE,player.getIdleDuration().toSeconds());
            int ping=idle<o.idleSeconds() && band!=Governor.Band.NORMAL ? player.getPing() : 0;
            return measure(idle,ping,false,band,o);
        }
        Reason measure(int seconds,int ping,boolean movingFast,Governor.Band band,Options o) {
            if (movingFast) { strikes=0; return Reason.FREE; }
            if (seconds>=o.idleSeconds()) return Reason.AWAY;
            if(band==Governor.Band.NORMAL) strikes=0;
            else if (ping>=o.ping()) strikes=Math.min(5,strikes+1);
            else if (ping<=o.ping()*0.8) strikes=Math.max(0,strikes-1);
            return strikes>=3?Reason.LATENCY:Reason.FREE;
        }
    }
    static final class State {
        final Signal signal=new Signal();
        Reason reason=Reason.FREE;
        int last=-1, original=-1;
        long next;
        boolean conflict, active;
        static int target(int live,int cap,int client) {
            return Math.max(2,Math.min(Math.min(live,cap),client<2?32:client));
        }
        void release(Player p) {
            if(!active)return;
            if(p.getSendViewDistance()==last) p.setSendViewDistance(original);
            else conflict=true;
            active=false;
        }
        void apply(Player p, Reason target, int cap) {
            reason=target;
            if (conflict) return;
            if (target==Reason.FREE) { release(p); return; }
            int live=p.getSendViewDistance();
            if (active && live!=last) { conflict=true; active=false; return; }
            World world=p.getWorld();
            int inherited=world.getSendViewDistance();
            if(inherited<2) inherited=world.getViewDistance();
            if(!active) {
                if(live>=2 && live!=inherited) return; // external override
                original=-1;
            }
            int client=p.getClientViewDistance();
            int dest=target(Math.max(2,inherited),cap,client);
            if(dest>=inherited || (client>=2 && client<=cap)) {
                release(p); return;
            }
            int from=live<2?inherited:live;
            int value=Math.max(dest,from-2);
            if(value!=from) {
                p.setSendViewDistance(value);
                active=true; last=value;
            }
        }
    }
    private final LinkedHashMap<UUID,State> queue=new LinkedHashMap<>();
    private final Options o;
    private final Set<String> excluded;
    private long changes,errors;
    ClientBudget(Options o,Set<String> excluded){this.o=o;this.excluded=excluded;}
    void load(Collection<? extends Player> players) {
        if(o.clients()) for(Player p:players)queue.putIfAbsent(p.getUniqueId(),new State());
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void join(PlayerJoinEvent e) { if(o.clients()) queue.put(e.getPlayer().getUniqueId(),new State()); }
    @EventHandler(priority=EventPriority.MONITOR)
    public void leave(PlayerQuitEvent e) {
        Player player=e.getPlayer();
        State s=queue.remove(player.getUniqueId());
        if(s!=null) release(player,s);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void cross(PlayerChangedWorldEvent e) {
        State s=queue.get(e.getPlayer().getUniqueId());
        if(s!=null) {release(e.getPlayer(),s);s.signal.strikes=0;}
    }
    private void release(Player p,State s) {
        try {s.release(p);s.reason=Reason.FREE;} catch(RuntimeException ex){errors++;}
    }
    void restore() {
        queue.forEach((id,s)-> {
            Player p=Bukkit.getPlayer(id);
            if(p!=null) release(p,s);
            s.signal.strikes=0;
        });
    }
    void tick(long tick,Governor.Band band,boolean adaptive) {
        if (!o.clients() || tick%5!=0 || queue.isEmpty()) return;
        int n=Math.min(queue.size(),o.clientBatch());
        for(int i=0;i<n;i++) {
            // Java 21's live views avoid firstEntry's snapshot. putLast re-links the existing
            // LinkedHashMap node and keeps exactly the previous FIFO order, including on joins.
            State s=queue.sequencedValues().getFirst();
            if(s.next>tick) break;
            UUID id=queue.sequencedKeySet().getFirst();
            Player player=Bukkit.getPlayer(id);
            if(player==null || !player.isOnline()) {queue.remove(id);continue;}
            s.next=tick+60;
            if(queue.size()>1)queue.putLast(id,s);
            try {
                if(!adaptive || (!excluded.isEmpty() && excluded.contains(player.getWorld().getName())) ||
                        player.hasPermission("pulseguard.network.bypass")) {
                    release(player,s);s.signal.strikes=0;continue;
                }
                if(s.conflict)continue;
                Reason r=s.signal.measure(player,band,o);
                int old=s.active?s.last:-1;
                s.apply(player,r,r==Reason.AWAY?o.idleView():o.latencyView());
                if(old!=(s.active?s.last:-1))changes++;
            } catch(RuntimeException ex) {
                errors++;release(player,s);s.conflict=true;
            }
        }
    }
    String summary(){
        int away=0,slow=0,owned=0,c=0;
        for(State s:queue.values()) {
            if(s.reason==Reason.AWAY)away++;
            if(s.reason==Reason.LATENCY)slow++;
            if(s.active)owned++;
            if(s.conflict)c++;
        }
        return o.clients()?"网络  挂机 "+away+"  持续高延迟 "+slow+"  发送距离接管 "+owned+"  调整 "+changes+
                "  让权 "+c+"  异常 "+errors:"玩家发送距离调节已关闭";
    }
}
