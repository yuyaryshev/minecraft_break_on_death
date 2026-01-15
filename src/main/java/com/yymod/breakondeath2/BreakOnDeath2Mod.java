package com.yymod.breakondeath2;

import com.mojang.logging.LogUtils;
import com.yymod.breakondeath2.config.BreakOnDeath2Config;
import com.yymod.breakondeath2.gamerule.BreakOnDeath2Gamerules;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(BreakOnDeath2Mod.MOD_ID)
public class BreakOnDeath2Mod {

    public static final String MOD_ID = "break_on_death2";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BreakOnDeath2Mod() {
        BreakOnDeath2Gamerules.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BreakOnDeath2Config.SPEC, "break_on_death2-common.toml");
    }
}
