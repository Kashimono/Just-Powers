package net.aaron.justpowers.sound;

import net.aaron.justpowers.JustPowers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class PowerSounds {
    public static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, JustPowers.ID);
    public static final RegistryObject<SoundEvent> CATHEDRAL = EVENTS.register("cathedral",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(JustPowers.ID,"cathedral")));
}
