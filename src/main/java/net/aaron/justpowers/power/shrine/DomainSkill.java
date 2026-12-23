package net.aaron.justpowers.power.shrine;

import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.skill.LevelProfile;
import net.aaron.justpowers.skill.Skill;
import net.minecraft.server.level.ServerPlayer;

public final class DomainSkill extends Skill {
    static final int CURRENT_LEVEL = 1;

    DomainSkill() {
        // Keep the old ID for saved cooldowns, including upgrades of existing worlds.
        super(ShrinePower.id("cathedral"),ShrinePower.icon("cathedral"),
                ShrineConfig.CATHEDRAL.cost()::get,ShrineConfig.CATHEDRAL.cooldown()::get);
    }

    @Override public int radiusLimit() {
        return Math.max(1,ShrineConfig.CATHEDRAL.range().get().intValue());
    }

    @Override public int defaultRadius() { return Math.min(30,radiusLimit()); }
    @Override public boolean damagesTerrain() { return ShrineConfig.BREAK.get(); }

    public LevelProfile profile(int level) {
        return new LevelProfile(level,ShrineConfig.CATHEDRAL.damage().get(),energyCost(),cooldownTicks(),
                radiusLimit(),DomainTime.duration(level,ShrineConfig.LEVEL_TWO_MS.get()),
                ShrineConfig.PENETRATION.get(),ShrineConfig.INTERVAL.get(),ShrineConfig.MOB_HIT_INTERVAL.get(),
                ShrineConfig.VISUALS.get().floatValue());
    }

    @Override public boolean activate(ServerPlayer player) {
        return activate(player,defaultRadius());
    }

    @Override public boolean activate(ServerPlayer player, int radius) {
        return DomainManager.start(player,profile(CURRENT_LEVEL),radius);
    }
}
