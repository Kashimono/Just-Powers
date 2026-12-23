package net.aaron.justpowers.skill;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.data.PowerData;
import net.aaron.justpowers.network.Effect;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-thread tasks for moving hitboxes, channels and persistent areas. */
@Mod.EventBusSubscriber(modid = JustPowers.ID)
public final class CastTimeline {
    private record Cast(ServerPlayer player, ServerLevel world, ResourceLocation power,
                        ResourceLocation skill, long start, int duration, IntPredicate step) {}
    private static final List<Cast> ACTIVE = new ArrayList<>();

    public static boolean start(ServerPlayer player, ResourceLocation skill, int duration, IntPredicate step) {
        if (ACTIVE.stream().anyMatch(c -> c.player == player && c.skill.equals(skill))) return false;
        var world = player.serverLevel();
        ACTIVE.add(new Cast(player, world, PowerData.of(player).power().id(), skill,
                world.getGameTime(), duration, step));
        return true;
    }

    public static void cancel(ServerPlayer player) {
        if (ACTIVE.removeIf(c -> c.player == player)) Effect.clear(player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) return;
        // Damage callbacks can cancel other casts mid-iteration.
        for (Cast c : List.copyOf(ACTIVE)) {
            if (!ACTIVE.contains(c)) continue;
            var power = PowerData.of(c.player).power();
            if (!c.player.isAlive() || c.player.isRemoved() || c.player.isSpectator()
                    || c.player.serverLevel() != c.world || power == null || !power.id().equals(c.power)) {
                cancel(c.player);
                continue;
            }
            int age = (int)(c.world.getGameTime() - c.start);
            if (age > 0 && (!c.step.test(age) || age >= c.duration)) ACTIVE.remove(c);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) cancel(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { ACTIVE.clear(); }
}
