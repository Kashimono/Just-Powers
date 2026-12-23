package net.aaron.justpowers.client.shrine;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.ClientState;
import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.network.Effect;
import net.aaron.justpowers.power.shrine.ShrinePower;
import net.aaron.justpowers.sound.PowerSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT)
public final class ShrineEffects {
    static final List<Cue> ACTIVE = new ArrayList<>();
    private static final RandomSource RNG = RandomSource.create();
    private static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.96F,0.04F,0.1F),0.92F);
    private static final Minecraft MC = Minecraft.getInstance();
    private static float shake;
    private static int particles;
    private static int impacts;

    public static final class Cue {
        public final Effect effect;
        public final String name;
        public final int motionTicks;
        public int age;
        final float angle = RNG.nextFloat()*3.14F;

        Cue(Effect effect, String name) {
            this.effect = effect;
            this.name = name;
            motionTicks = switch (name) {
                case "arc", "edge", "lance", "release", "barrage" -> effect.ticks();
                case "field" -> 12;
                case "cathedral" -> 40;
                default -> 0;
            };
        }
    }

    public static Cue pose(UUID player) {
        for (int i=ACTIVE.size()-1; i>=0; i--) {
            Cue c = ACTIVE.get(i);
            if (c.age < c.motionTicks && c.effect.owner().equals(player)) return c;
        }
        return null;
    }

    public static void receive(Effect effect) {
        if (effect.ticks()==0) {
            ACTIVE.removeIf(c -> c.effect.owner().equals(effect.owner()));
            if (MC.player!=null && MC.player.getUUID().equals(effect.owner())) {
                ClientState.showDuration(null,0);
                shake = 0;
            }
            return;
        }
        if (MC.level==null || MC.player==null || !effect.id().getNamespace().equals(JustPowers.ID)
                || !effect.id().getPath().startsWith("shrine/")) return;
        String name = effect.id().getPath().substring("shrine/".length());
        Cue cue = new Cue(effect,name);
        if (ACTIVE.size()>=384) {
            if (cue.motionTicks==0) return;
            ACTIVE.remove(0);
        }
        ACTIVE.add(cue);
        Vec3 at = effect.origin();
        switch (name) {
            case "arc", "edge", "barrage" -> play(at,SoundEvents.PLAYER_ATTACK_SWEEP,0.95F,0.85F);
            case "impact" -> {
                if (impacts++ < 3) play(at,SoundEvents.TRIDENT_HIT,0.3F,1.45F);
            }
            case "slice" -> play(at,SoundEvents.PLAYER_ATTACK_SWEEP,0.55F,1.25F+RNG.nextFloat()*0.5F);
            case "lance" -> play(at,SoundEvents.RESPAWN_ANCHOR_CHARGE,0.9F,0.86F);
            case "release" -> play(at,SoundEvents.BLAZE_SHOOT,1.1F,0.7F);
            case "blast" -> {
                play(at,SoundEvents.GENERIC_EXPLODE,1.4F,0.84F);
                play(at,SoundEvents.FIRECHARGE_USE,0.9F,0.65F);
                shake(at,1.5F);
            }
            case "field" -> {
                play(at,SoundEvents.TRIDENT_THROW,1F,0.52F);
                shake(at,0.7F);
            }
            case "cathedral" -> {
                play(at,PowerSounds.CATHEDRAL.get(),2F,1);
                play(at,SoundEvents.WARDEN_SONIC_CHARGE,0.7F,0.72F);
                shake(at,1.1F);
                if (effect.owner().equals(MC.player.getUUID()) && ClientState.equipped instanceof ShrinePower) {
                    MC.gui.setTimes(5,24,10);
                    MC.gui.setTitle(ClientState.equipped.skills().ultimate().displayName().copy().withStyle(
                            style -> style.withColor(0xff6b6e)));
                }
            }
        }
    }

    private static void shake(Vec3 at,float amount) {
        shake = Math.max(shake,amount*(float)Math.max(0,1-at.distanceTo(MC.player.position())/36));
    }

    private static void play(Vec3 at, SoundEvent sound, float volume, float pitch) {
        MC.level.playLocalSound(at.x,at.y,at.z,sound,SoundSource.PLAYERS,volume,pitch,false);
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (shake<0.01F || MC.player==null || MC.isPaused()) return;
        float scale = shake*EffectConfig.SHAKE.get().floatValue()*EffectConfig.INTENSITY.get().floatValue();
        double phase = (MC.player.tickCount+event.getPartialTick())*2.4;
        event.setRoll(event.getRoll()+scale*(float)Math.sin(phase));
        event.setPitch(event.getPitch()+scale*(float)Math.cos(phase*1.3));
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) clear();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    private static void clear() {
        ACTIVE.clear();
        ClientState.showDuration(null,0);
        shake = 0;
    }

    @SubscribeEvent
    public static void distortion(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || MC.player==null || EffectConfig.REDUCED.get() || ACTIVE.isEmpty()) return;
        for (Cue c : ACTIVE) {
            if (c.name.equals("cathedral") && MC.player.position().distanceTo(c.effect.origin())<c.effect.radius()) {
                double age = c.age + event.getPartialTick();
                double envelope = Math.min(1, Math.min(age/30,(c.effect.ticks()-age)/20));
                double pulse = Math.sin(age*0.14) * envelope * EffectConfig.INTENSITY.get() * EffectConfig.SHAKE.get();
                event.setFOV(event.getFOV()*(1+0.025*pulse));
                break;
            }
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || MC.isPaused() || MC.level==null || MC.player==null) return;
        shake *= 0.78F;
        particles = 0;
        impacts = 0;
        for (Cue c : ACTIVE) {
            if (c.name.equals("cathedral")) {
                if (c.age==40) {
                    if (MC.player.getUUID().equals(c.effect.owner()) && ClientState.equipped instanceof ShrinePower)
                        ClientState.showDuration(ClientState.equipped.skills().ultimate().displayName(),c.effect.ticks()-40);
                    play(c.effect.origin(),SoundEvents.WARDEN_SONIC_BOOM,1.4F,0.64F);
                    shake(c.effect.origin(),1.8F);
                } else if (c.age>=40 && c.age%70==0 && c.age<300)
                    play(c.effect.origin(),SoundEvents.BEACON_AMBIENT,1.7F,0.6F);
            }
            emit(c);
            c.age++;
        }
        ACTIVE.removeIf(c -> c.age>=c.effect.ticks());
    }

    private static void emit(Cue c) {
        Effect e = c.effect;
        Vec3 center = e.origin();
        if (center.distanceToSqr(MC.player.position())>72*72) return;
        switch (c.name) {
            case "wave", "bolt" -> {
                if (c.age!=0) return;
                for (int i=0;i<7;i++)
                    particle(c.name.equals("bolt") ? ParticleTypes.FLAME : CRIMSON,center.add(e.direction().scale(i/7D)),0.02);
            }
            case "impact", "blast" -> {
                if (c.age!=0) return;
                boolean fire = c.name.equals("blast");
                for (int i=0;i<(fire?46:9);i++)
                    particle(fire ? ParticleTypes.FLAME : i%2==0 ? ParticleTypes.CRIT : CRIMSON,center,fire?0.55:0.25);
            }
            case "lance", "cathedral", "field" -> {
                boolean charge = c.age<c.motionTicks;
                var owner = MC.level.getPlayerByUUID(e.owner());
                if (charge && owner!=null) {
                    Vec3 point = owner.position().add(0,1,0);
                    for (int i=0;i<4;i++) {
                        double a=c.age*0.33+i*Math.PI/2;
                        particle(i==0 ? ParticleTypes.END_ROD : CRIMSON,
                                point.add(Math.cos(a)*0.83,Math.sin(a*2)*0.6,Math.sin(a)*0.83),0.03);
                    }
                }
                if (c.name.equals("lance")) return;
                for (int i=0; i<6; i++) {
                    double a = RNG.nextDouble()*Math.PI*2;
                    double r = RNG.nextDouble()*e.radius();
                    Vec3 point = center.add(r*Math.cos(a),0.18+RNG.nextDouble()*1.1,r*Math.sin(a));
                    particle(i%2==0 ? CRIMSON : c.name.equals("field") ? ParticleTypes.ASH : ParticleTypes.SQUID_INK,point,0.06);
                }
            }
        }
    }

    private static void particle(ParticleOptions type, Vec3 pos, double speed) {
        int cap = EffectConfig.REDUCED.get() ? 18 : 96;
        if (particles>=cap || MC.gameRenderer.getMainCamera().getPosition().distanceToSqr(pos)<2.25
                || RNG.nextDouble()>=EffectConfig.INTENSITY.get()*(EffectConfig.REDUCED.get()?0.35:1)
                || MC.player.distanceToSqr(pos)>64*64) return;
        particles++;
        MC.level.addParticle(type,pos.x,pos.y,pos.z,
                (RNG.nextDouble()-0.5)*speed,RNG.nextDouble()*speed,(RNG.nextDouble()-0.5)*speed);
    }
}
