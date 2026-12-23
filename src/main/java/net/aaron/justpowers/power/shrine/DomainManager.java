package net.aaron.justpowers.power.shrine;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.data.PowerData;
import net.aaron.justpowers.network.DomainSync;
import net.aaron.justpowers.network.PowerNetwork;
import net.aaron.justpowers.skill.LevelProfile;
import net.aaron.justpowers.skill.Targets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** One authority for damage and terrain. No client timestamp can authorize a strike. */
@Mod.EventBusSubscriber(modid=JustPowers.ID)
public final class DomainManager {
    private static final Map<UUID,DomainManager> LIVE = new HashMap<>();
    private static final int MAX_IMPACT_CUES = 24;
    private static final int PLAYER_HIT_INTERVAL_MS = 1000;
    private static final Pulse BEFORE_FIRST = new Pulse(-1,-1);
    private final UUID session = UUID.randomUUID();
    private final Set<UUID> viewers = new HashSet<>();
    private final ServerPlayer caster;
    private final ServerLevel world;
    private final Vec3 center;
    private final float yaw;
    private final int radius;
    private final LevelProfile profile;
    private final DomainTerrain terrain;
    private final long sent = System.nanoTime();
    private long start = sent;
    private long firstHit = -1, nextSync, nextBreak;
    private Pulse lastPulse = BEFORE_FIRST;
    private boolean acknowledged;

    /** Both schedules use the same clock and share one entity query when they coincide. */
    public record Pulse(int mobs, int players) {
        public static Pulse at(long age, LevelProfile profile) {
            return new Pulse(DomainTime.damagePulse(age,profile.durationNanos(),profile.mobHitIntervalMillis()),
                    DomainTime.damagePulse(age,profile.durationNanos(),PLAYER_HIT_INTERVAL_MS));
        }

        public boolean hits(Class<? extends LivingEntity> type, Pulse previous) {
            return (mobs>=0 && mobs!=previous.mobs && Mob.class.isAssignableFrom(type))
                    || (players>=0 && players!=previous.players && Player.class.isAssignableFrom(type));
        }
    }

    private DomainManager(ServerPlayer player, LevelProfile profile, int radius) {
        caster = player;
        world = player.serverLevel();
        center = player.position();
        yaw = player.getYRot();
        this.profile = profile;
        this.radius = radius;
        terrain = new DomainTerrain(center,radius);
    }

    static boolean start(ServerPlayer p, LevelProfile profile, int radius) {
        if (radius<1 || radius>profile.radius() || profile.durationNanos()==0 || LIVE.containsKey(p.getUUID()))
            return false;
        DomainManager domain = new DomainManager(p,profile,radius);
        LIVE.put(p.getUUID(),domain);
        domain.broadcast(0,true);
        domain.nextSync = 500_000_000L;
        return true;
    }

    /** A single playback acknowledgement measures round trip and decoder start time.
     * Only a bounded delay is allowed, never a reduction of the ten-second safety window. */
    public static void acknowledge(ServerPlayer player, UUID session, int setupMillis, int outputMillis) {
        DomainManager d = LIVE.get(player.getUUID());
        if (d==null || !d.session.equals(session) || d.acknowledged) return;
        long roundTrip = System.nanoTime()-d.sent;
        if (roundTrip<0 || roundTrip>DomainTime.SECOND) return;
        d.acknowledged = true;
        d.start = d.sent + DomainTime.startDelay(roundTrip,setupMillis,outputMillis);
    }

    public static boolean casting(ServerPlayer p) {
        DomainManager d = LIVE.get(p.getUUID());
        return d!=null && System.nanoTime()-d.start<DomainTime.FIRST;
    }

    private void send(ServerPlayer viewer, long elapsed, boolean stop) {
        var msg = new DomainSync(session,caster.getUUID(),world.dimension().location(),center,yaw,radius,
                profile.level(),stop ? 0 : profile.durationNanos(),elapsed,firstHit,
                Math.max(0,Math.min(500,viewer.latency/2)),profile.intensity());
        PowerNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),msg);
    }

    private void broadcast(long age, boolean update) {
        for (ServerPlayer p : world.players()) {
            if (p!=caster && p.distanceToSqr(center)>(radius+96D)*(radius+96D)) {
                if (viewers.remove(p.getUUID())) send(p,age,true);
                continue;
            }
            if (viewers.add(p.getUUID()) || update) send(p,age,false);
        }
    }

    private void tick() {
        long age = Math.max(0,System.nanoTime()-start);
        long end = profile.durationNanos();
        if (age>=end || caster.isRemoved() || !caster.isAlive() || caster.isSpectator()
                || caster.serverLevel()!=world || !(PowerData.of(caster).power() instanceof ShrinePower)) {
            cancel(caster);
            return;
        }
        boolean first = false;
        if (DomainTime.destructive(age,end)) {
            Pulse pulse = Pulse.at(age,profile);
            if (!pulse.equals(lastPulse)) {
                if (firstHit<0) {
                    first = true;
                    firstHit = age;
                }
                Pulse previous = lastPulse;
                lastPulse = pulse;
                // One query for both schedules. Limit extra visual packets, never the number of victims.
                int cues = MAX_IMPACT_CUES;
                for (var target : Targets.inside(caster,center,radius,t -> pulse.hits(t.getClass(),previous))) {
                    if (LIVE.get(caster.getUUID())!=this || System.nanoTime()-start>=end) return;
                    if (ShrineCombat.domainHit(caster,target,profile.damage(),cues>0)) cues--;
                }
            }
            if (age>=nextBreak && LIVE.get(caster.getUUID())==this) {
                boolean heavy = DomainTime.heavy(age,end);
                // Anchor bursts to the timeline. Small tick jitter should not halve the cut rate.
                long interval=profile.intervalMillis()*1_000_000L;
                nextBreak=DomainTime.FIRST+((age-DomainTime.FIRST)/interval+1)*interval;
                terrain.cut(world,caster,profile.penetration(),heavy,start+end);
            }
        }
        boolean update = age>=nextSync || first;
        if (update) nextSync = age+1_000_000_000L;
        if (LIVE.get(caster.getUUID())==this) broadcast(Math.max(0,System.nanoTime()-start),update);
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase==TickEvent.Phase.END && !LIVE.isEmpty())
            for (var d : List.copyOf(LIVE.values())) if (LIVE.get(d.caster.getUUID())==d) d.tick();
    }

    public static void cancel(ServerPlayer player) {
        var d = LIVE.remove(player.getUUID());
        if (d==null) return;
        for (var p : d.world.players()) if (d.viewers.contains(p.getUUID())) d.send(p,0,true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) cancel(p);
    }

    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e) { remove(e); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) { remove(e); }
    private static void remove(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            cancel(p);
            for (var d : LIVE.values()) d.viewers.remove(p.getUUID());
        }
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) { LIVE.clear(); }
}
