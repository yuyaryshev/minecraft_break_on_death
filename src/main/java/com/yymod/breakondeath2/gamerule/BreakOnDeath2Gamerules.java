package com.yymod.breakondeath2.gamerule;

import net.minecraft.world.level.GameRules;

public class BreakOnDeath2Gamerules {

    public static final GameRules.Key<GameRules.BooleanValue> BREAK_ON_DEATH =
            GameRules.register("breakOnDeath", GameRules.Category.PLAYER, GameRules.BooleanValue.create(true));

    private BreakOnDeath2Gamerules() {
    }

    public static void init() {
        // Class-load the gamerules.
    }
}
