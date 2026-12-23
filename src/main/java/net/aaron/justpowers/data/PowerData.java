package net.aaron.justpowers.data;

import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.power.Power;
import net.aaron.justpowers.skill.Skill;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/** A server-thread view of the player's Forge-persisted NBT. Forge copies this on respawn. */
public final class PowerData {
    private final CompoundTag root;

    public static PowerData of(ServerPlayer player) {
        return new PowerData(child(player.getPersistentData(), Player.PERSISTED_NBT_TAG));
    }

    public PowerData(CompoundTag persisted) {
        root = child(persisted, JustPowers.ID);
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        if (!parent.contains(key, Tag.TAG_COMPOUND)) parent.put(key, new CompoundTag());
        return parent.getCompound(key);
    }

    public Power power() {
        if (!root.contains("equipped", Tag.TAG_STRING)) return null;
        return JustPowers.POWERS.find(ResourceLocation.tryParse(root.getString("equipped"))).orElse(null);
    }

    // Retain each power's pool and deadlines across switches to prevent free refills.
    private CompoundTag pool() {
        return child(root, root.getString("equipped"));
    }

    public void equip(Power power) {
        if (power == null) {
            root.remove("equipped");
            return;
        }
        root.putString("equipped", power.id().toString());
        int max = power.maximumEnergy();
        pool().putInt("max", max);
        setEnergy(pool().contains("energy") ? energy() : power.startingEnergy());
    }

    public int energy() { return pool().getInt("energy"); }
    public int maximum() { return pool().getInt("max"); }

    public void setEnergy(int amount) {
        pool().putInt("energy", Math.max(0, Math.min(maximum(), amount)));
    }

    /** Settle kill rewards after the triggering cast commits, even if the pool was full. */
    public void reward(int amount) {
        CompoundTag pool = pool();
        pool.putInt("reward", Math.min(maximum(), pool.getInt("reward") + Math.max(0, amount)));
    }

    private boolean canAfford(ServerPlayer player, Skill skill) {
        if (energy() >= skill.energyCost()) return true;
        player.displayClientMessage(Component.translatable("message.justpowers.low", power().energyName()), true);
        player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), player.getSoundSource(), 0.6F, 0.65F);
        return false;
    }

    private void spend(int cost, long now) {
        setEnergy(energy() - cost);
        pool().putLong("regenAt", now + power().regenDelayTicks());
        pool().putInt("fraction", 0);
    }

    /** Accumulate twentieths of one energy unit without floating-point drift. */
    public boolean tick(long now) {
        Power power = power();
        if (power == null) return false;
        boolean changed = maximum() != power.maximumEnergy();
        if (changed) equip(power);
        CompoundTag pool = pool();
        if (pool.contains("reward")) {
            setEnergy(energy() + pool.getInt("reward"));
            pool.remove("reward");
            changed = true;
        }
        if (now % 40 == 0 && pool.contains("cooldowns")) {
            CompoundTag deadlines = pool.getCompound("cooldowns");
            // Send the final zero as well, and discard expired deadlines.
            deadlines.getAllKeys().removeIf(id -> deadlines.getLong(id) <= now);
            if (deadlines.isEmpty()) pool.remove("cooldowns");
            changed = true;
        }
        if (energy() >= maximum() || now <= pool.getLong("regenAt")) return changed;
        int fraction = pool.getInt("fraction") + power.regenPerSecond();
        pool.putInt("fraction", fraction % 20);
        if (fraction >= 20) setEnergy(energy() + fraction / 20);
        return changed || energy() == maximum() || (now % 4 == 0 && power.regenPerSecond() > 0);
    }

    public void resetCooldowns() {
        pool().remove("cooldowns");
    }

    public void commit(Skill skill, long now) {
        spend(skill.energyCost(), now);
        child(pool(), "cooldowns").putLong(skill.id().toString(), now + skill.cooldownTicks());
    }

    public boolean activate(ServerPlayer player, ResourceLocation skillId, int radius) {
        Power power = power();
        if (power == null || !power.canCast(player)) return false;
        Skill skill = power.skills().findManual(skillId).orElse(null);
        long now = player.serverLevel().getGameTime();
        if (skill == null || remaining(skillId, now) > 0 || !canAfford(player, skill)) return false;
        if (!skill.activate(player,radius)) return false;
        commit(skill, now);
        return true;
    }

    public long remaining(ResourceLocation id, long now) {
        return Math.max(0L, pool().getCompound("cooldowns").getLong(id.toString()) - now);
    }

    public CompoundTag snapshot(long now) {
        CompoundTag result = new CompoundTag();
        Power power = power();
        if (power != null) {
            result.putString("equipped", power.id().toString());
            result.putInt("energy", energy());
            result.putInt("max", maximum());
            CompoundTag cooldowns = new CompoundTag();
            for (String id : pool().getCompound("cooldowns").getAllKeys()) {
                long left = pool().getCompound("cooldowns").getLong(id) - now;
                if (left > 0) cooldowns.putLong(id, left);
            }
            result.put("cooldowns", cooldowns);
        }
        return result;
    }
}
