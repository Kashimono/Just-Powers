package net.aaron.justpowers.client;

import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.power.Power;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;

public final class ClientState {
    public static Power equipped;
    public static int energy;
    public static int maximum;
    private static final int[] cooldowns = new int[6];
    private static final int[] flashes = new int[6];
    private static int duration;
    private static Component timedAbility;

    public static void showDuration(Component ability, int ticks) {
        timedAbility = ability;
        duration = ticks;
    }

    public static Component timer() {
        return duration <= 0 ? null : Component.translatable("hud.justpowers.duration",
                timedAbility, (duration+19)/20);
    }

    public static int remaining(int slot) { return cooldowns[slot]; }
    public static int flash(int slot) { return flashes[slot]; }

    private static void ready(int slot) {
        flashes[slot] = 10;
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5F, 0.22F));
    }

    public static void tick() {
        if (equipped == null) return;
        if (duration>0) duration--;
        for (int i = 0; i < cooldowns.length; i++) {
            if (flashes[i] > 0) flashes[i]--;
            if (cooldowns[i] > 0 && --cooldowns[i] == 0) ready(i);
        }
    }

    public static void update(CompoundTag tag) {
        Power old = equipped;
        equipped = JustPowers.POWERS.find(ResourceLocation.tryParse(tag.getString("equipped"))).orElse(null);
        energy = tag.getInt("energy");
        maximum = tag.getInt("max");
        if (old != equipped || equipped == null) duration = 0;
        var timers = tag.getCompound("cooldowns");
        for (int i = 0; i < cooldowns.length; i++) {
            int left = equipped == null ? 0 : timers.getInt(equipped.skills().manual(i).id().toString());
            if (old != equipped) flashes[i] = 0;
            else if (cooldowns[i] > 0 && left == 0) ready(i);
            cooldowns[i] = left;
        }
    }
}
