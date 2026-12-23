package net.aaron.justpowers.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/** World-specific balance settings, synchronized to clients by Forge. */
public final class ShrineConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.IntValue VERSION = BUILDER.defineInRange("balanceVersion",0,0,Integer.MAX_VALUE);
    public static final int MAX_DOMAIN_RADIUS = 150;
    public static final ForgeConfigSpec.IntValue MAX = BUILDER.defineInRange("energy.maximum", 1000, 1, 1000000);
    public static final ForgeConfigSpec.IntValue START = BUILDER.defineInRange("energy.start", 1000, 0, 1000000);
    public static final ForgeConfigSpec.IntValue REGEN = BUILDER.defineInRange("energy.perSecond", 15, 0, 100000);
    public static final ForgeConfigSpec.IntValue DELAY = BUILDER.defineInRange("energy.delayTicks", 60, 0, 72000);
    public record Move(ForgeConfigSpec.IntValue cost, ForgeConfigSpec.IntValue cooldown,
                       ForgeConfigSpec.DoubleValue damage, ForgeConfigSpec.DoubleValue range) {
        private Move(String name, int cost, int seconds, double damage, double range) {
            this(name,cost,seconds,damage,range,128);
        }

        private Move(String name, int cost, int seconds, double damage, double range, double maxRange) {
            this(BUILDER.defineInRange(name+".energy", cost, 0, 1000000),
                    BUILDER.defineInRange(name+".cooldownTicks", seconds*20, 0, 72000),
                    BUILDER.defineInRange(name+".damage", damage, 0, 10000),
                    BUILDER.defineInRange(name+".range", range, 1, maxRange));
        }
    }

    public static final Move ARC = new Move("arc", 50, 2, 8, 25);
    public static final ForgeConfigSpec.BooleanValue ARC_BREAK = BUILDER.define("arc.terrainDamage",true);
    public static final ForgeConfigSpec.IntValue ARC_HALF_WIDTH = BUILDER.defineInRange("arc.halfWidth",3,1,6);
    public static final ForgeConfigSpec.IntValue ARC_DEPTH = BUILDER.defineInRange("arc.depth",5,1,8);
    public static final ForgeConfigSpec.DoubleValue ARC_HARDNESS = BUILDER.defineInRange("arc.maxHardness",5D,0,50);
    public static final Move EDGE = new Move("edge", 100, 5, 14, 5);
    public static final Move BARRAGE = new Move("barrage", 175, 10, 3, 15);
    public static final Move LANCE = new Move("lance", 250, 15, 30, 64);
    public static final Move FIELD = new Move("field", 300, 25, 4, 10);
    public static final Move CATHEDRAL = new Move("cathedral", 800, 120, 6, MAX_DOMAIN_RADIUS, MAX_DOMAIN_RADIUS);
    public static final ForgeConfigSpec.DoubleValue BONUS = BUILDER.defineInRange("edge.armorBonusCap", 6D, 0, 100);
    public static final ForgeConfigSpec.DoubleValue BLAST = BUILDER.defineInRange("lance.blastRadius", 5D, 1, 32);
    public static final ForgeConfigSpec.IntValue RESTORE = BUILDER.defineInRange("blood.killEnergy", 25, 0, 100000);
    public static final ForgeConfigSpec.DoubleValue MULTIPLIER = BUILDER.defineInRange("blood.multiplier", 1.1, 1, 10);
    public static final ForgeConfigSpec.IntValue LEVEL_TWO_MS = BUILDER.comment("0 leaves the locked level unconfigured.")
            .defineInRange("domain.levelTwoDurationMs", 0, 0, 137691);
    public static final ForgeConfigSpec.DoubleValue WIDTH = BUILDER.defineInRange("domain.width",40D,10,100);
    public static final ForgeConfigSpec.DoubleValue HEIGHT = BUILDER.defineInRange("domain.height",30D,10,100);
    public static final ForgeConfigSpec.DoubleValue DEPTH = BUILDER.defineInRange("domain.depth",24D,8,80);
    public static final ForgeConfigSpec.BooleanValue BREAK = BUILDER.comment("Allow real block damage. Respects build permissions and break events.")
            .define("domain.terrainDamage",true);
    public static final ForgeConfigSpec.IntValue MOB_HIT_INTERVAL = BUILDER
            .comment("Milliseconds between mob hits. Each hit deals cathedral.damage. PvP stays at one hit per second.")
            .defineInRange("domain.mobHitIntervalMs",100,50,1000);
    public static final ForgeConfigSpec.DoubleValue PENETRATION = BUILDER.defineInRange("domain.maxHardness",5D,0,50);
    public static final ForgeConfigSpec.IntValue INTERVAL = BUILDER.defineInRange("domain.destructionIntervalMs",50,50,2000);
    public static final ForgeConfigSpec.IntValue BUDGET = BUILDER.defineInRange("domain.blocksPerBurst",160,1,192);
    public static final ForgeConfigSpec.DoubleValue VISUALS = BUILDER.defineInRange("domain.visualIntensity",1D,0,1);
    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static void load(ModConfigEvent.Loading event) {
        var config=event.getConfig();
        // Forge saves the server file after Loading. Never rewrite a synchronized client copy.
        if (config.getSpec()==SPEC && config.getConfigData() instanceof CommentedFileConfig) upgradeDefaults();
    }

    public static void upgradeDefaults() {
        if (VERSION.get()!=0) return;
        if (CATHEDRAL.range().get()==30D) CATHEDRAL.range().set(CATHEDRAL.range().getDefault());
        if (INTERVAL.get()==100) INTERVAL.set(INTERVAL.getDefault());
        if (BUDGET.get()==36) BUDGET.set(BUDGET.getDefault());
        VERSION.set(1);
    }
}
