package net.aaron.justpowers.power;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Built once from common content, with the same registration order on both sides. */
public final class PowerRegistry {
    private final Map<ResourceLocation, Power> byId;

    public PowerRegistry(Power... powers) {
        Map<ResourceLocation, Power> entries = new LinkedHashMap<>();
        for (Power power : powers) {
            if (entries.putIfAbsent(power.id(), power) != null) {
                throw new IllegalArgumentException("Duplicate power ID " + power.id());
            }
        }
        byId = Collections.unmodifiableMap(entries);
    }

    public Optional<Power> find(ResourceLocation id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** A read-only view in registration order for menus and other consumers. */
    public Collection<Power> all() {
        return byId.values();
    }
}
