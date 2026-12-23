package net.aaron.justpowers.skill;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Reserves a slot while its gameplay is still in development. */
public final class PlaceholderSkill extends Skill {
    public PlaceholderSkill(ResourceLocation id, ResourceLocation icon) {
        super(id, icon, 0, 0);
    }

    @Override
    public boolean activate(ServerPlayer player) {
        return false;
    }
}
