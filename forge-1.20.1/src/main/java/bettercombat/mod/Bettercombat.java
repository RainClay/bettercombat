package bettercombat.mod;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Bettercombat.MODID)
public class Bettercombat {
    public static final String MODID = "bettercombat";

    public Bettercombat() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        CombatConfig.register();
        CombatSounds.register(bus);
        Magic.register(bus);
        CombatNetwork.init();
        net.minecraftforge.fml.DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> OptionsScreen::register);
    }
}
