package bettercombat.mod;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

final class CombatConfig {
    private static final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
    static final ForgeConfigSpec.BooleanValue ENABLED = builder.define("combatActions", true);
    static final ForgeConfigSpec.BooleanValue ANIMATIONS = builder.define("animations", true);
    static final ForgeConfigSpec.DoubleValue DAMAGE = builder.defineInRange("offhandMultiplier", 0.75, 0.0, 3.0);
    static final ForgeConfigSpec.IntValue PARRY = builder.defineInRange("parryTicks", 6, 1, 40);
    static final ForgeConfigSpec SPEC = builder.build();
    static void register() { ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC); }
    static boolean enabled() { return ENABLED.get(); }
    static boolean animations() { return ANIMATIONS.get(); }
    static float offhandMultiplier() { return DAMAGE.get().floatValue(); }
    static int parryTicks() { return PARRY.get(); }
}
