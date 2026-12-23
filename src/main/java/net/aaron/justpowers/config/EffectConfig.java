package net.aaron.justpowers.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class EffectConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue REDUCED = BUILDER.define("reducedEffects", false);
    public static final ForgeConfigSpec.DoubleValue INTENSITY = BUILDER.defineInRange("effectIntensity", 1D, 0, 1);
    public static final ForgeConfigSpec.DoubleValue SHAKE = BUILDER.defineInRange("cameraShake", 0.35, 0, 1);
    public static final ForgeConfigSpec.BooleanValue CAMERA = BUILDER.define("cinematicCamera",true);
    public static final ForgeConfigSpec.DoubleValue FLASH = BUILDER.defineInRange("flashIntensity",0.35,0,1);
    public static final ForgeConfigSpec.DoubleValue DOMAIN_MUSIC_VOLUME = BUILDER
            .comment("Shrine soundtrack volume. Independent of vanilla Music. Master Volume still applies.")
            .defineInRange("domainMusicVolume",0.8D,0D,1D);
    public static final ForgeConfigSpec.IntValue OFFSET = BUILDER.comment("Positive values advance song playback relative to server time.")
            .defineInRange("audioOffsetMillis",0,-500,500);
    public static final ForgeConfigSpec.BooleanValue DEBUG = BUILDER.define("domainTimingDebug",false);
    public static final ForgeConfigSpec SPEC = BUILDER.build();
}
