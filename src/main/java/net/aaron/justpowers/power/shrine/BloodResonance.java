package net.aaron.justpowers.power.shrine;

import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.data.PowerData;
import net.aaron.justpowers.power.Power;
import net.aaron.justpowers.skill.Skill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JustPowers.ID)
public final class BloodResonance extends Skill {
    BloodResonance() {
        super(ShrinePower.id("blood"), ShrinePower.icon("blood"), 0, 0);
    }

    static float damage(ServerPlayer player, double base) {
        return (float)(base * (player.getHealth() < player.getMaxHealth()*0.3F
                ? ShrineConfig.MULTIPLIER.get() : 1.0));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void kill(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!(victim instanceof Enemy) || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || victim.isAlliedTo(player) || player.isAlliedTo(victim) || !player.isAlive()
                || player.isSpectator() || victim.getPersistentData().getBoolean("justpowers:rewarded")) return;
        Power power = PowerData.of(player).power();
        if (!(power instanceof ShrinePower)) return;
        victim.getPersistentData().putBoolean("justpowers:rewarded", true);
        for (Skill passive : power.skills().passives()) {
            if (passive instanceof BloodResonance) {
                passive.activate(player);
                break;
            }
        }
    }

    @Override
    public boolean activate(ServerPlayer player) {
        PowerData data = PowerData.of(player);
        if (!(data.power() instanceof ShrinePower)) return false;
        data.reward(ShrineConfig.RESTORE.get());
        return true;
    }
}
