package net.aaron.justpowers.power.shrine;

import java.util.List;
import java.util.function.Predicate;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.power.Power;
import net.aaron.justpowers.skill.Skill;
import net.aaron.justpowers.skill.SkillSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class ShrinePower extends Power {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(JustPowers.ID, "shrine");

    public ShrinePower() {
        super(ID, icon("shrine"), 0xB42D3A, new SkillSet(
                List.of(
                        move("arc", ShrineConfig.ARC, ShrineCombat::dismantle),
                        move("edge", ShrineConfig.EDGE, ShrineCombat::edge),
                        move("barrage", ShrineConfig.BARRAGE, ShrineCombat::barrage),
                        move("lance", ShrineConfig.LANCE, ShrineCombat::lance),
                        move("field", ShrineConfig.FIELD, ShrineCombat::field)
                ),
                new DomainSkill(),
                List.of(new BloodResonance())
        ));
    }

    private static Skill move(String name, ShrineConfig.Move stats, Predicate<ServerPlayer> cast) {
        return new Skill(id(name), icon(name), stats.cost()::get, stats.cooldown()::get) {
            @Override public boolean damagesTerrain() {
                return stats==ShrineConfig.ARC && ShrineConfig.ARC_BREAK.get();
            }
            @Override public boolean activate(ServerPlayer player) { return cast.test(player); }
        };
    }

    static ResourceLocation id(String name) { return ID.withSuffix("/" + name); }
    static ResourceLocation icon(String name) {
        return ResourceLocation.fromNamespaceAndPath(JustPowers.ID, "textures/gui/" + name + ".png");
    }

    @Override public int maximumEnergy() { return ShrineConfig.MAX.get(); }
    @Override public int startingEnergy() { return ShrineConfig.START.get(); }
    @Override public int regenPerSecond() { return ShrineConfig.REGEN.get(); }
    @Override public int regenDelayTicks() { return ShrineConfig.DELAY.get(); }
    @Override public boolean canCast(ServerPlayer player) { return !DomainManager.casting(player); }
    @Override public void onUnequip(ServerPlayer player) { DomainManager.cancel(player); }
}
