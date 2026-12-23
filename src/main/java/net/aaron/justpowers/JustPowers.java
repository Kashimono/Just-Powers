package net.aaron.justpowers;

import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.network.PowerNetwork;
import net.aaron.justpowers.power.PowerRegistry;
import net.aaron.justpowers.power.shrine.ShrinePower;
import net.aaron.justpowers.sound.PowerSounds;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(JustPowers.ID)
public final class JustPowers {
    public static final String ID = "justpowers";

    public static final PowerRegistry POWERS = new PowerRegistry(
            new ShrinePower()
    );

    public JustPowers(FMLJavaModLoadingContext context) {
        context.getModEventBus().addListener(ShrineConfig::load);
        context.registerConfig(ModConfig.Type.SERVER, ShrineConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, EffectConfig.SPEC);
        PowerSounds.EVENTS.register(context.getModEventBus());
        PowerNetwork.register();
    }
}
