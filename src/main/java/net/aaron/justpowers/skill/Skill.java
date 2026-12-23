package net.aaron.justpowers.skill;

import java.util.Objects;
import java.util.function.IntSupplier;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Stateless skill definition shared by all players using its power. */
public abstract class Skill {
    private final ResourceLocation id;
    private final ResourceLocation icon;
    private final IntSupplier energyCost;
    private final IntSupplier cooldownTicks;
    private final String translationKey;

    protected Skill(ResourceLocation id, ResourceLocation icon, int energyCost, int cooldownTicks) {
        this(id, icon, () -> energyCost, () -> cooldownTicks);
        if (energyCost < 0 || cooldownTicks < 0) {
            throw new IllegalArgumentException("Negative energy cost or cooldown for " + id);
        }
    }

    /** Suppliers defer balance lookups until the world's server config has loaded. */
    protected Skill(ResourceLocation id, ResourceLocation icon, IntSupplier energyCost, IntSupplier cooldownTicks) {
        this.id = Objects.requireNonNull(id, "id");
        this.icon = Objects.requireNonNull(icon, "icon");
        this.energyCost = Objects.requireNonNull(energyCost);
        this.cooldownTicks = Objects.requireNonNull(cooldownTicks);
        this.translationKey = Util.makeDescriptionId("skill", id);
    }

    public final ResourceLocation id() {
        return id;
    }

    public final Component displayName() {
        return Component.translatable(translationKey);
    }

    public final Component description() {
        return Component.translatable(translationKey + ".description");
    }

    public final ResourceLocation icon() {
        return icon;
    }

    public final int energyCost() {
        return Math.max(0, energyCost.getAsInt());
    }

    public final int cooldownTicks() {
        return Math.max(0, cooldownTicks.getAsInt());
    }

    public int radiusLimit() { return 0; }
    public int defaultRadius() { return radiusLimit(); }
    public boolean damagesTerrain() { return false; }

    public boolean activate(ServerPlayer player, int radius) {
        return radius == 0 && activate(player);
    }

    /**
     * Called on the server thread after validating the player's power, energy and cooldown.
     * Only a successful activation should spend energy or start a cooldown.
     */
    public abstract boolean activate(ServerPlayer player);
}
