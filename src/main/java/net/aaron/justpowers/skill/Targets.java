package net.aaron.justpowers.skill;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Targets {
    public static boolean valid(ServerPlayer owner, LivingEntity target) {
        if (target == owner || !target.isAlive() || target.isSpectator() || target.isInvulnerable()
                || target.isRemoved() || target.level() != owner.level()) return false;
        if (target instanceof Player player) return !player.isCreative() && owner.canHarmPlayer(player);
        if (target.isAlliedTo(owner) || owner.isAlliedTo(target)) return false;
        return target instanceof Enemy || (target instanceof Mob mob && mob.getTarget() == owner);
    }

    public static List<LivingEntity> inside(ServerPlayer player, Vec3 center, double radius) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(center,center).inflate(radius), target -> valid(player,target)
                        && target.getBoundingBox().distanceToSqr(center) <= radius*radius);
    }

    public static HitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
    }

    public static boolean clear(ServerPlayer player, Vec3 from, Vec3 to) {
        return clip(player, from, to).getType() == HitResult.Type.MISS;
    }

    public static boolean inCone(Vec3 aim, Vec3 offset, double cosine) {
        return aim.dot(offset.normalize()) >= cosine;
    }
}
