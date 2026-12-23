package net.aaron.justpowers.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific balance settings, synchronized to clients by Forge. */
public final class ShrineConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.IntValue MAX = BUILDER.defineInRange("energy.maximum", 1000, 1, 1000000);
    public static final ForgeConfigSpec.IntValue START = BUILDER.defineInRange("energy.start", 1000, 0, 1000000);
    public static final ForgeConfigSpec.IntValue REGEN = BUILDER.defineInRange("energy.perSecond", 15, 0, 100000);
    public static final ForgeConfigSpec.IntValue DELAY = BUILDER.defineInRange("energy.delayTicks", 60, 0, 72000);
    public record Move(ForgeConfigSpec.IntValue cost, ForgeConfigSpec.IntValue cooldown,
                       ForgeConfigSpec.DoubleValue damage, ForgeConfigSpec.DoubleValue range) {
        private Move(String name, int cost, int seconds, double damage, double range) {
            this(BUILDER.defineInRange(name+".energy", cost, 0, 1000000),
                    BUILDER.defineInRange(name+".cooldownTicks", seconds*20, 0, 72000),
                    BUILDER.defineInRange(name+".damage", damage, 0, 10000),
                    BUILDER.defineInRange(name+".range", range, 1, 128));
        }
    }

    public static final Move ARC = new Move("arc", 50, 2, 8, 25);
    public static final Move EDGE = new Move("edge", 100, 5, 14, 5);
    public static final Move BARRAGE = new Move("barrage", 175, 10, 3, 15);
    public static final Move LANCE = new Move("lance", 250, 15, 30, 64);
    public static final Move FIELD = new Move("field", 300, 25, 4, 10);
    public static final Move CATHEDRAL = new Move("cathedral", 800, 120, 6, 30);
    public static final ForgeConfigSpec.DoubleValue BONUS = BUILDER.defineInRange("edge.armorBonusCap", 6D, 0, 100);
    public static final ForgeConfigSpec.DoubleValue BLAST = BUILDER.defineInRange("lance.blastRadius", 5D, 1, 32);
    public static final ForgeConfigSpec.IntValue RESTORE = BUILDER.defineInRange("blood.killEnergy", 25, 0, 100000);
    public static final ForgeConfigSpec.DoubleValue MULTIPLIER = BUILDER.defineInRange("blood.multiplier", 1.1, 1, 10);
    public static final ForgeConfigSpec SPEC = BUILDER.build();
}
