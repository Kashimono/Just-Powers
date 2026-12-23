package net.aaron.justpowers.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class EffectConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue REDUCED = BUILDER.define("reducedEffects", false);
    public static final ForgeConfigSpec.DoubleValue INTENSITY = BUILDER.defineInRange("effectIntensity", 1D, 0, 1);
    public static final ForgeConfigSpec.DoubleValue SHAKE = BUILDER.defineInRange("cameraShake", 0.35, 0, 1);
    public static final ForgeConfigSpec SPEC = BUILDER.build();
}
