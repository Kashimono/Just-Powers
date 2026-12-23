package net.aaron.justpowers.power;

import java.util.Objects;
import net.aaron.justpowers.skill.SkillSet;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Shared definition. Equipped powers, energy and cooldowns belong to individual players. */
public abstract class Power {
    private final ResourceLocation id;
    private final ResourceLocation icon;
    private final int accentColor;
    private final SkillSet skills;
    private final String translationKey;

    protected Power(ResourceLocation id, ResourceLocation icon, int accentColor, SkillSet skills) {
        this.id = Objects.requireNonNull(id, "id");
        this.icon = Objects.requireNonNull(icon, "icon");
        if ((accentColor & 0xFF000000) != 0) {
            throw new IllegalArgumentException("Expected a 24-bit RGB accent color for " + id);
        }
        this.accentColor = accentColor;
        this.skills = Objects.requireNonNull(skills, "skills");
        this.translationKey = Util.makeDescriptionId("power", id);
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

    public final Component energyName() {
        return Component.translatable(translationKey + ".energy");
    }

    public final ResourceLocation icon() {
        return icon;
    }

    /** Packed 0xRRGGBB. */
    public final int accentColor() {
        return accentColor;
    }

    public final SkillSet skills() {
        return skills;
    }

    public int maximumEnergy() { return 1000; }
    public int startingEnergy() { return maximumEnergy(); }
    public int regenPerSecond() { return 15; }
    public int regenDelayTicks() { return 60; }

    /** Per-power restrictions and cleanup for casts that outlive a single tick. */
    public boolean canCast(ServerPlayer player) { return true; }
    public void onUnequip(ServerPlayer player) {}
}
