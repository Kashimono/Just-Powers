package net.aaron.justpowers.power.shrine;

import static net.aaron.justpowers.config.ShrineConfig.*;
import static net.aaron.justpowers.power.shrine.ShrinePower.id;

import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.sound.PowerSounds;
import net.aaron.justpowers.power.shrine.DismantleCut.Angle;
import net.aaron.justpowers.config.ShrineConfig.Move;
import net.aaron.justpowers.network.Effect;
import net.aaron.justpowers.skill.CastTimeline;
import net.aaron.justpowers.skill.Targets;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class ShrineCombat {
    private static final ResourceKey<DamageType> RAPID = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(JustPowers.ID, "barrage"));
    private static final ResourceKey<DamageType> DOMAIN = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(JustPowers.ID, "malevolent_shrine"));

    private static void cue(ServerPlayer p, String name, Vec3 at, Vec3 dir, double size, int ticks) {
        Effect.emit(p, id(name), at, dir, size, ticks);
    }

    private static boolean hit(ServerPlayer p, LivingEntity target, double base, boolean rapid) {
        if (!damage(p,target,base,rapid)) return false;
        cue(p,"impact",target.getBoundingBox().getCenter(),p.getLookAngle(),1,5);
        return true;
    }

    private static boolean damage(ServerPlayer p, LivingEntity target, double base, boolean rapid) {
        if (!Targets.valid(p,target) || base <= 0) return false;
        return applyDamage(p,target,base,rapid ? RAPID : null);
    }

    private static boolean applyDamage(ServerPlayer p, LivingEntity target, double base, ResourceKey<DamageType> type) {
        DamageSource source = type==null ? p.damageSources().playerAttack(p) :
                new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type),p);
        return !target.isInvulnerableTo(source) && target.hurt(source, BloodResonance.damage(p,base));
    }

    static boolean dismantle(ServerPlayer p) {
        Vec3 from=p.getEyePosition(), dir=p.getLookAngle();
        BlockHitResult wall=Targets.clip(p,from,from.add(dir.scale(ARC.range().get())));
        Vec3 end=wall.getLocation();
        boolean landed=wall.getType()==HitResult.Type.BLOCK;
        var random=p.getRandom();
        Angle angle=switch (random.nextInt(3)) {
            case 0 -> Angle.HORIZONTAL;
            case 1 -> Angle.VERTICAL;
            default -> random.nextBoolean() ? Angle.RISING : Angle.FALLING;
        };
        var cut=DismantleCut.onFace(wall.getBlockPos(),wall.getDirection(),p.getDirection(),
                angle,ARC_HALF_WIDTH.get(),ARC_DEPTH.get());
        var level=p.serverLevel();
        level.playSound(null,from.x,from.y,from.z,PowerSounds.DISMANTLE.get(),SoundSource.PLAYERS,0.82F,1F);
        Vec3 contact=landed ? end.add(Vec3.atLowerCornerOf(wall.getDirection().getNormal()).scale(0.04)) : end;
        cue(p,"arc",contact,cut.axis(),cut.span(),5);
        // Resolve the line before carving so targets behind the original wall stay shielded.
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(from,end).inflate(1),t -> Targets.valid(p,t))) {
            AABB box=target.getBoundingBox().inflate(0.8,0.25,0.8);
            Vec3 center=target.getBoundingBox().getCenter();
            if ((box.contains(from) || box.clip(from,end).isPresent()) && Targets.clear(p,from,center)
                    && damage(p,target,ARC.damage().get(),false))
                cue(p,"dismantle_hit",center,cut.axis(),1.35,3);
        }
        if (landed && p.isAlive() && p.serverLevel()==level) {
            cue(p,"dismantle_impact",contact,cut.axis(),cut.span(),3);
            cut.apply(p);
        }
        return true;
    }

    static boolean edge(ServerPlayer p) {
        Vec3 from = p.getEyePosition(), dir = p.getLookAngle();
        Vec3 end = Targets.clip(p,from,from.add(dir.scale(EDGE.range().get()))).getLocation();
        var contact = ProjectileUtil.getEntityHitResult(p.level(), p, from, end,
                new AABB(from,end).inflate(1),t -> t instanceof LivingEntity living && Targets.valid(p,living),0.45F);
        if (contact == null || !(contact.getEntity() instanceof LivingEntity target)
                || !p.hasLineOfSight(target)) {
            p.displayClientMessage(Component.translatable("message.justpowers.target"),true);
            return false;
        }
        double bonus = Math.min(BONUS.get(),target.getArmorValue()*0.35);
        if (!hit(p,target,EDGE.damage().get()+bonus,false)) return false;
        target.knockback(0.35, -dir.x, -dir.z);
        cue(p,"edge",target.getBoundingBox().getCenter(),dir,1.7,10);
        return true;
    }

    static boolean barrage(ServerPlayer p) {
        Vec3 dir = p.getLookAngle();
        boolean started = CastTimeline.start(p,id("barrage"),22,age -> {
            if ((age-1)%3 != 0) return true;
            Vec3 from = p.getEyePosition();
            cue(p,"slice",from,dir,BARRAGE.range().get(),5);
            for (LivingEntity t : Targets.inside(p,from,BARRAGE.range().get())) {
                if (Targets.inCone(dir,t.getBoundingBox().getCenter().subtract(from),0.8) && p.hasLineOfSight(t))
                    hit(p,t,BARRAGE.damage().get(),true);
            }
            return true;
        });
        if (started) cue(p,"barrage",p.getEyePosition(),dir,1,23);
        return started;
    }

    static boolean lance(ServerPlayer p) {
        boolean started = CastTimeline.start(p,id("lance"),30,age -> {
            if (age == 30) fire(p);
            return true;
        });
        if (started) cue(p,"lance",p.getEyePosition(),p.getLookAngle(),1,30);
        return started;
    }

    private static void fire(ServerPlayer p) {
        Vec3 from = p.getEyePosition(), dir = p.getLookAngle();
        double range = LANCE.range().get();
        cue(p,"release",from,dir,1,8);
        CastTimeline.start(p,id("bolt"),(int)Math.ceil(range/2),age -> {
            Vec3 a = from.add(dir.scale((age-1)*2));
            HitResult wall = Targets.clip(p,a,from.add(dir.scale(Math.min(range,age*2))));
            var entity = ProjectileUtil.getEntityHitResult(p.level(),p,a,wall.getLocation(),
                    new AABB(a,wall.getLocation()).inflate(1),t -> t instanceof LivingEntity l && Targets.valid(p,l));
            Vec3 end = entity == null ? wall.getLocation() : entity.getLocation();
            cue(p,"bolt",a,end.subtract(a),0.5,5);
            if (entity != null || wall.getType() != HitResult.Type.MISS || age*2 >= range) {
                explode(p,end.subtract(dir.scale(0.04)),entity == null ? null : (LivingEntity)entity.getEntity());
                return false;
            }
            return true;
        });
    }

    private static void explode(ServerPlayer p, Vec3 at, LivingEntity direct) {
        double radius = BLAST.get();
        cue(p,"blast",at,Vec3.ZERO,radius,15);
        // A single damage pass, no Level.explode, fire blocks or terrain edits.
        for (LivingEntity t : Targets.inside(p,at,radius)) {
            if (t != direct && !Targets.clear(p,at,t.getBoundingBox().getCenter())) continue;
            double distance = Math.sqrt(t.getBoundingBox().distanceToSqr(at));
            double factor = t == direct ? 1 : Math.max(0,1-distance/radius);
            if (hit(p,t,LANCE.damage().get()*factor,false) && !t.fireImmune()) t.setSecondsOnFire(4);
        }
    }

    static boolean field(ServerPlayer p) {
        return area(p,FIELD,"field",0,100);
    }

    static boolean domainHit(ServerPlayer p, LivingEntity target, double damage, boolean showImpact) {
        if (damage<=0 || !Targets.canHarm(p,target)) return false;
        if (!applyDamage(p,target,damage,target instanceof Mob ? DOMAIN : null)) return false;
        if (showImpact) cue(p,"domain_hit",target.getBoundingBox().getCenter(),p.getLookAngle(),1,3);
        return true;
    }

    private static boolean area(ServerPlayer p, Move move, String name, int windup, int duration) {
        Vec3 center = p.position();
        double radius = move.range().get();
        boolean started = CastTimeline.start(p,id(name),windup+duration,age -> {
            if (age > windup && (age-windup-1)%20 == 0) {
                for (LivingEntity t : Targets.inside(p,center,radius)) {
                    if (Targets.clear(p,center.add(0,1,0),t.getBoundingBox().getCenter()))
                        hit(p,t,move.damage().get(),false);
                }
            }
            return true;
        });
        if (started) cue(p,name,center,Vec3.directionFromRotation(0,p.getYRot()),radius,windup+duration);
        return started;
    }
}
