package com.yymod.breakondeath2.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class BreakOnDeath2Config {

    public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.IntValue MIN_DURABILITY;
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOGGING;
    public static final ForgeConfigSpec SPEC;

    static {
        BUILDER.push("general");
        MIN_DURABILITY = BUILDER
                .comment("Minimum Damage value applied to corpse items (higher damage means lower durability).")
                .defineInRange("minDurability", 50, 0, 1_000_000);
        DEBUG_LOGGING = BUILDER
                .comment("Enable verbose logging for corpse processing.")
                .define("debugLogging", false);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    private BreakOnDeath2Config() {
    }
}
