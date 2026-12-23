package net.aaron.justpowers.skill;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Slot membership determines the role of a skill. Active slots follow list order. */
public record SkillSet(List<Skill> active, Skill ultimate, List<Skill> passives) {
    public static final int ACTIVE_COUNT = 5;

    public Skill manual(int index) {
        return index == ACTIVE_COUNT ? ultimate : active.get(index);
    }

    public SkillSet {
        active = List.copyOf(active);
        Objects.requireNonNull(ultimate, "ultimate");
        passives = List.copyOf(passives);
        if (active.size() != ACTIVE_COUNT) {
            throw new IllegalArgumentException("Expected " + ACTIVE_COUNT + " active skills, got " + active.size());
        }

        Set<ResourceLocation> ids = new HashSet<>();
        ids.add(ultimate.id());
        for (List<Skill> group : List.of(active, passives)) {
            for (Skill skill : group) {
                if (!ids.add(skill.id())) {
                    throw new IllegalArgumentException("Duplicate skill ID " + skill.id());
                }
            }
        }
    }

    /** Only server-side triggers should invoke passives, never a manual skill request. */
    public Optional<Skill> findManual(ResourceLocation id) {
        if (ultimate.id().equals(id)) {
            return Optional.of(ultimate);
        }
        return active.stream().filter(skill -> skill.id().equals(id)).findFirst();
    }
}
