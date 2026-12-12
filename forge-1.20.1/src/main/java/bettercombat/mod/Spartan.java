package bettercombat.mod;

import com.google.gson.JsonParser;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class Spartan {
    private static final Map<String,String> TYPES = new HashMap<>();
    static {
        try (var reader = new InputStreamReader(Spartan.class.getResourceAsStream("/spartan-melee.json"), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e -> TYPES.put(e.getKey(),e.getValue().getAsString()));
        } catch(IOException ex) { throw new UncheckedIOException(ex); }
    }
    static String group(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        return id.getNamespace().equals("spartanweaponry") ? TYPES.getOrDefault(id.getPath(),"other") : "";
    }
    static boolean melee(Item item) { return !motion(item).isEmpty(); }
    static String motion(Item item) {
        return switch(group(item)) {
            case "pikes","spears","lances","cestusae","rapiers","daggers","parrying_daggers" -> "stab";
            case "halberds","warhammers","battle_hammers","flanged_maces","clubs","katanas","battleaxes" -> "chop";
            case "glaives","quarterstaves","greatswords","longswords","sabers","scythes" -> "sweep";
            default -> "";
        };
    }
    static boolean twoHanded(Item item) {
        return switch (group(item)) {
            case "greatswords", "pikes", "glaives", "halberds", "quarterstaves", "longswords", "katanas" -> true;
            default -> false;
        };
    }
    static boolean mainOnly(Item item) {
        return twoHanded(item) || group(item).equals("spears") || group(item).equals("lances");
    }
    static boolean locked(net.minecraft.world.entity.player.Player p) {
        return twoHanded(p.getMainHandItem().getItem()) || mainOnly(p.getOffhandItem().getItem());
    }
    static boolean offhandDisabled(Item item) {
        return twoHanded(item) || mainOnly(item);
    }
    static int reach(Item item) {
        return switch(group(item)) {
            case "pikes" -> 6;
            case "glaives","spears","lances","halberds","quarterstaves","greatswords" -> 5;
            default -> 4;
        };
    }
    static int sweep(Item item) {
        return switch(group(item)) {
            case "greatswords" -> 3;
            case "glaives","quarterstaves","scythes" -> 2;
            case "longswords","sabers" -> 1;
            default -> 0;
        };
    }
}
