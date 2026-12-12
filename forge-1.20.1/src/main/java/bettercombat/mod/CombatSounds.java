package bettercombat.mod;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class CombatSounds {
    private static final Map<String, RegistryObject<SoundEvent>> sounds = new HashMap<>();
    static void register(IEventBus bus) {
        var registry = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Bettercombat.MODID);
        try (var in = new InputStreamReader(CombatSounds.class.getResourceAsStream("/assets/bettercombat/sounds.json"), StandardCharsets.UTF_8)) {
            for (String path : JsonParser.parseReader(in).getAsJsonObject().keySet()) {
                var id = new ResourceLocation(Bettercombat.MODID, path);
                sounds.put(path, registry.register(path, () -> SoundEvent.createVariableRangeEvent(id)));
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        registry.register(bus);
    }
    static void play(Player player, String path) {
        int count = 1;
        if (path.endsWith("_0")) {
            String prefix = path.substring(0, path.length()-1);
            while (sounds.containsKey(prefix + count)) count++;
            path = prefix + player.getRandom().nextInt(count);
        }
        player.level().playSound(null, player.blockPosition(), sounds.get(path).get(), SoundSource.PLAYERS, 0.8f, 1f);
    }
}
