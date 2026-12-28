package io.pulseguard;

import java.time.Duration;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import static org.junit.jupiter.api.Assertions.*;

class ClientBudgetRotationTest {
    private ServerMock server;
    private WorldMock world;
    private final List<String> visits=new ArrayList<>();

    @BeforeEach void setup(){
        server=MockBukkit.mock();
        world=new WorldMock(){
            @Override public int getViewDistance(){return 10;}
            @Override public int getSendViewDistance(){return -1;}
        };
        world.setName("rotation");server.addWorld(world);
    }
    @AfterEach void teardown(){MockBukkit.unmock();}

    private final class Client extends PlayerMock {
        int pingReads,idleReads,viewReads,idle,ping,send=-1,client=16;
        boolean flying;
        Client(String name){
            super(ClientBudgetRotationTest.this.server,name);
            ClientBudgetRotationTest.this.server.addPlayer(this);
            setLocation(new Location(ClientBudgetRotationTest.this.world,0,80,0));
            idleReads=pingReads=viewReads=0;
        }
        @Override public Duration getIdleDuration(){
            visits.add(getName());idleReads++;return Duration.ofSeconds(idle);
        }
        @Override public int getPing(){pingReads++;return ping;}
        @Override public int getClientViewDistance(){viewReads++;return client;}
        @Override public int getSendViewDistance(){return send;}
        @Override public void setSendViewDistance(int value){send=value;}
        @Override public boolean isGliding(){return false;}
        @Override public boolean isInsideVehicle(){return false;}
        @Override public boolean isFlying(){return flying;}
    }

    @Test void liveFifoPreservesNodeIdentityAcrossRotationsAndCooldown()throws Exception{
        var cfg=new YamlConfiguration();cfg.set("network.batch",2);
        var clients=new ClientBudget(Options.read(cfg),Set.of());
        Client a=new Client("One"),b=new Client("Two"),c=new Client("Three");
        clients.load(List.of(a,b,c));
        var field=ClientBudget.class.getDeclaredField("queue");field.setAccessible(true);
        var queue=(LinkedHashMap<?,?>)field.get(clients);
        var original=queue.entrySet().toArray();
        visits.clear();
        for(int round=0;round<100;round++){
            int tick=round*60;
            clients.tick(tick,Governor.Band.NORMAL,true);
            assertEquals(List.of("One","Two"),visits);
            assertEquals(List.of(c.getUniqueId(),a.getUniqueId(),b.getUniqueId()),List.copyOf(queue.keySet()));
            clients.tick(tick+5,Governor.Band.NORMAL,true);
            clients.tick(tick+55,Governor.Band.NORMAL,true);
            assertEquals(List.of("One","Two","Three"),visits);
            visits.clear();
            var current=queue.entrySet().toArray();
            for(int i=0;i<3;i++)assertSame(original[i],current[i]);
        }
        assertEquals(0,a.pingReads+b.pingReads+c.pingReads);
        assertEquals(300,a.idleReads+b.idleReads+c.idleReads);
    }

    @Test void lazyInputsPreserveStrikesAndDistanceRestoration(){
        Client a=new Client("Latency");
        var o=Options.read(new YamlConfiguration());
        var signal=new ClientBudget.Signal();
        a.ping=350;
        for(int j=0;j<3;j++)assertSame(j==2?ClientBudget.Reason.LATENCY:ClientBudget.Reason.FREE,
            signal.measure(a,Governor.Band.BUSY,o));
        assertEquals(3,a.pingReads);
        a.idle=400;
        assertSame(ClientBudget.Reason.AWAY,signal.measure(a,Governor.Band.CRITICAL,o));
        assertEquals(3,a.pingReads);
        assertEquals(3,signal.strikes);
        var state=new ClientBudget.State();
        for(int expected:new int[]{8,6,4,4}){
            state.apply(a,ClientBudget.Reason.AWAY,4);
            assertEquals(expected,a.send);
        }
        assertEquals(4,a.viewReads);
        a.client=3;state.apply(a,ClientBudget.Reason.AWAY,4);
        assertEquals(-1,a.send);assertEquals(5,a.viewReads);
        a.flying=true;
        assertSame(ClientBudget.Reason.FREE,signal.measure(a,Governor.Band.CRITICAL,o));
        assertEquals(0,signal.strikes);
        assertEquals(4,a.idleReads);
        assertEquals(3,a.pingReads);
    }

    @Test void lazyDecisionMatchesEagerSignalOnChangingInputs(){
        Client a=new Client("Compare");
        var o=Options.read(new YamlConfiguration());
        var eager=new ClientBudget.Signal();var lazy=new ClientBudget.Signal();
        Random random=new Random(19823);
        int pings=0,idles=0;
        for(int i=0;i<4096;i++){
            a.idle=random.nextInt(480);a.flying=random.nextInt(5)==0;a.ping=random.nextInt(400);
            var band=Governor.Band.values()[random.nextInt(3)];
            assertEquals(eager.measure(a.idle,a.ping,a.flying,band,o),lazy.measure(a,band,o));
            assertEquals(eager.strikes,lazy.strikes);
            if(!a.flying){
                idles++;
                if(a.idle<o.idleSeconds()&&band!=Governor.Band.NORMAL)pings++;
            }
        }
        assertEquals(idles,a.idleReads);assertEquals(pings,a.pingReads);
        System.out.println("ClientBudget cases=4096 idle="+idles+" ping="+pings);
    }
}
