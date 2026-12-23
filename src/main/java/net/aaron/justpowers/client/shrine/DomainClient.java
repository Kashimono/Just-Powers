package net.aaron.justpowers.client.shrine;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.sound.DomainMusic;
import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.network.DomainSync;
import net.aaron.justpowers.network.PowerNetwork;
import net.aaron.justpowers.sound.PowerSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import static net.aaron.justpowers.power.shrine.DomainTime.*;

/** A local presentation clock per activation. The server is the sole source of gameplay pulses. */
@Mod.EventBusSubscriber(modid=JustPowers.ID,value=Dist.CLIENT)
public final class DomainClient {
    private static final Map<UUID,Scene> SCENES = new HashMap<>();
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.82F,0.01F,0.035F),1.4F);
    private static Scene foreground;
    private static float atmosphere;
    private static long lastFrame;
    private static final Minecraft MC = Minecraft.getInstance();

    static final class Scene {
        DomainSync state;
        long start, lastPacket, lastAge, slashCursor=-1, slashAge=-1;
        long lastRumble;
        long slashFrame=-1;
        long lastAttempt;
        boolean impact, finish, bell, ack;
        final boolean local, presentAtStart;
        final Vec3 forward;
        final Vec3 structure;
        Scene(DomainSync msg, long now) {
            state=msg;
            local=msg.caster().equals(MC.player.getUUID());
            presentAtStart=msg.elapsed()<FIRST;
            forward=Vec3.directionFromRotation(0,msg.yaw());
            structure=msg.center().subtract(forward.scale(8+net.aaron.justpowers.config.ShrineConfig.DEPTH.get()*0.5));
            lastPacket=now;
            start=now-msg.elapsed()-(msg.elapsed()>0 ? msg.transitMillis()*1_000_000L : 0);
            impact=msg.elapsed()>FIRST+500_000_000L;
            bell=msg.elapsed()>6*SECOND;
            finish=msg.elapsed()>msg.duration()-SECOND;
        }

        // A delayed sync must never restart the cinematic after control has returned.
        long age() { return lastAge=Math.max(lastAge,System.nanoTime()-start); }

        void firstDraw(long elapsed) {
            if (this==foreground && presentAtStart && slashAge<0) {
                slashAge=elapsed;
                slashCursor=DomainMusic.timestamp();
            }
        }

        long nextSlashFrame(long elapsed) {
            // At high FPS a cut lasts at most four frames. Skip stale frames after a stall.
            slashFrame=Math.max(slashFrame+1,(elapsed-FIRST)*60/SECOND);
            return slashFrame;
        }
        double seconds() { return age()/(double)SECOND; }
        double length() { return state.duration()/(double)SECOND; }

        float influence() {
            if (MC.player==null) return 0;
            double distance=MC.player.position().distanceTo(state.center());
            double radius=state.radius();
            return 1-ramp(distance,Math.max(0,radius-3),radius+3);
        }

        void synchronize(DomainSync msg, long now) {
            state=msg;
            lastPacket=now;
            long expected=now-msg.elapsed()-msg.transitMillis()*1_000_000L;
            long error=expected-start;
            // Filter network jitter while still recovering from pauses and long frames.
            if (Math.abs(error)>120_000_000L) start=expected;
            else if (Math.abs(error)>6_000_000L) start+=error/4;
        }
    }

    public static void receive(DomainSync msg) {
        if (MC.player==null || MC.level==null) return;
        if (msg.duration()==0) {
            Scene removed=SCENES.remove(msg.session());
            if (removed!=null && foreground==removed) release();
            return;
        }
        if (!MC.level.dimension().location().equals(msg.dimension())) return;
        long now=System.nanoTime();
        var scene=SCENES.get(msg.session());
        if (scene==null) {
            scene=new Scene(msg,now);
            SCENES.put(msg.session(),scene);
        } else scene.synchronize(msg,now);
        update(now);
    }

    static Scene current() { return foreground; }
    static Collection<Scene> scenes() { return SCENES.values(); }
    static float atmosphere() { return atmosphere; }

    public static boolean casting() {
        return foreground!=null && foreground.local && foreground.age()<FIRST;
    }

    public static float pose(UUID player) {
        for (var scene : SCENES.values()) {
            double t=scene.seconds();
            if (scene.state.caster().equals(player) && t>=2 && t<10) return (float)((t-2)/8);
        }
        return -1;
    }

    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase==TickEvent.Phase.START && MC.level!=null && MC.player!=null) update(System.nanoTime());
    }

    private static void update(long now) {
        double dt=Math.min(0.2,Math.max(0,(now-lastFrame)/(double)SECOND));
        lastFrame=now;
        SCENES.values().removeIf(s -> s.age()>=s.state.duration() || now-s.lastPacket>5*SECOND
                || (s.local && !MC.player.isAlive()));
        Scene selected=null;
        float best=0;
        for (Scene s : SCENES.values()) {
            float score=s.local ? 3 : s.influence()+(s==foreground && s.influence()>0 ? 0.05F : 0);
            if (score>best) { selected=s; best=score; }
        }
        if (foreground!=selected) {
            release();
            foreground=selected;
            if (selected!=null) {
                selected.lastAttempt=0;
                if (selected.age()>FIRST+500_000_000L) selected.impact=true;
            }
        }
        float target=0;
        if (selected!=null) {
            Scene s=selected;
            long elapsed=s.age(), duration=s.state.duration();
            double t=elapsed/(double)SECOND;
            float reach=s.influence();
            target=reach*s.state.intensity()*EffectConfig.INTENSITY.get().floatValue()
                    *(0.78F*ramp(t,0,7)+0.22F*ramp(t,9.9,10));
            if (!s.ack || (!DomainMusic.valid() && (s.lastAttempt==0 || now-s.lastAttempt>2*SECOND))) {
                s.lastAttempt=now;
                long before=System.nanoTime();
                DomainMusic.start(s.state.session(),s.state.level(),duration,elapsed<100_000_000L ? 0 : elapsed);
                long setup=System.nanoTime()-before;
                int output=DomainMusic.startupMillis();
                if (!s.ack && s.state.elapsed()==0 && elapsed<100_000_000L) {
                    s.start=before+setup+output*1_000_000L;
                    if (s.local) PowerNetwork.CHANNEL.sendToServer(new PowerNetwork.AudioStarted(
                            s.state.session(),(int)(setup/1_000_000L),output));
                }
                s.ack=true;
            }
            if (DomainMusic.valid()) DomainMusic.follow(elapsed,duration,s.local ? 1 : reach);
            DomainCamera.update(s);
            if (!s.impact && elapsed>=FIRST) {
                s.impact=true;
                sound(MC.player.position(),SoundEvents.WARDEN_SONIC_BOOM,1.5F,0.57F);
                sound(MC.player.position(),SoundEvents.GENERIC_EXPLODE,0.9F,0.68F);
            }
            if (!s.finish && elapsed>=duration-2*SECOND) {
                s.finish=true;
                sound(MC.player.position(),SoundEvents.WARDEN_SONIC_BOOM,1.2F,0.69F);
            }
        }
        atmosphere+=(target-atmosphere)*(float)(1-Math.exp(-dt*(target>atmosphere?17:4)));
        if (atmosphere<0.001F) atmosphere=0;
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || MC.level==null || MC.player==null || foreground==null) return;
        Scene s=foreground;
        long age=s.age();
        if (age>=s.state.duration()) return;
        double t=age/(double)SECOND;
        DomainMusic.duck(t<9.5 ? 0.41F : t<10 ? 0.075F : 0.87F);
        var rng=MC.level.random;
        if (t>=5 && !s.bell) {
            s.bell=true;
            sound(s.state.center(),PowerSounds.CATHEDRAL.get(),2.3F,0.86F);
        }
        if (t<9.5 || t>=10) {
            if (age-s.lastRumble>3200_000_000L || s.lastRumble==0) {
                s.lastRumble=age;
                sound(MC.player.position(),SoundEvents.RESPAWN_ANCHOR_AMBIENT,0.74F,0.51F);
            }
        }
        int count=(int)((EffectConfig.REDUCED.get()?5:24)*EffectConfig.INTENSITY.get()*s.state.intensity());
        if (t>=9.5 && t<10) count/=4;
        for (int i=0;i<count;i++) {
            double a=rng.nextDouble()*Math.PI*2;
            boolean emerging=t>=5 && t<=8, ending=t>=s.length()-2;
            boolean shrine=(emerging || ending || t>8) && i%3==0;
            Vec3 center=shrine ? s.structure : s.state.center();
            double r=rng.nextDouble()*(shrine ? 16 : t<5 ? 1.8 : s.state.radius());
            Vec3 at=center.add(r*Math.sin(a),rng.nextDouble()*(shrine ? (ending ? 24 : 5) : 2.5),r*Math.cos(a));
            if (MC.gameRenderer.getMainCamera().getPosition().distanceToSqr(at)<2) continue;
            MC.level.addParticle(shrine && emerging ? ParticleTypes.CAMPFIRE_COSY_SMOKE :
                    i%4==0 ? RED : i%4==1 ? ParticleTypes.ASH : i%4==2 ? ParticleTypes.SMOKE : ParticleTypes.SMALL_FLAME,
                    at.x,at.y,at.z,0,ending ? 0.32 : 0.08,0);
        }
    }

    private static void sound(Vec3 point,net.minecraft.sounds.SoundEvent sound,float volume,float pitch) {
        MC.level.playLocalSound(point.x,point.y,point.z,sound,SoundSource.PLAYERS,volume,pitch,false);
    }

    private static void release() {
        DomainCamera.restore();
        DomainMusic.stop();
        foreground=null;
    }

    private static void clear() {
        release();
        SCENES.clear();
        atmosphere=0;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) clear();
    }
}
