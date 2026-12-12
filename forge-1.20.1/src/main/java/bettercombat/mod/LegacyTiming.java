package bettercombat.mod;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;

final class LegacyTiming {
    private record Swing(WeakReference<LocalPlayer> owner, Item item, int begin, int ticks, int cooldown, String type) {}
    private static final Swing[] swings = new Swing[InteractionHand.values().length];

    static void start(LocalPlayer p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        String type = select(stack.getItem());
        int cooldown = SwingRules.cooldown(p, hand);
        int ticks = SwingRules.duration(p, hand);
        swings[hand.ordinal()] = new Swing(new WeakReference<>(p), stack.getItem(), p.tickCount, ticks, Math.max(8, cooldown), type);
    }

    static float equip(LocalPlayer p, InteractionHand hand, float partial) {
        Swing s = swings[hand.ordinal()];
        if (s == null || s.owner.get() != p || p.getItemInHand(hand).getItem() != s.item) return 0;
        int elapsed = p.tickCount - s.begin - s.ticks;
        if (elapsed < 0 || s.type.equals("stab") || s.type.equals("shield")) return 0;
        return Mth.clamp(-1f + (elapsed + partial) * 2f / s.cooldown, -1f, 0f);
    }

    static float energy(LocalPlayer p, InteractionHand hand, float partial) {
        Swing s = swings[hand.ordinal()];
        if (s == null) return 0;
        int age = p.tickCount - s.begin;
        if (s.owner.get() != p || age < 0 || age >= s.ticks + (s.cooldown + 1) / 2 || p.getItemInHand(hand).getItem() != s.item) {
            swings[hand.ordinal()] = null;
            return 0;
        }
        if (age >= s.ticks) return 0;
        float offset = hand == InteractionHand.OFF_HAND ? 0.5f : 0f;
        return Mth.clamp((age + partial - offset) / s.ticks, 0f, 1f);
    }

    static int duration(InteractionHand hand) {
        Swing s = swings[hand.ordinal()];
        return s == null ? 0 : s.ticks;
    }

    static String type(InteractionHand hand) {
        Swing s = swings[hand.ordinal()];
        return s == null ? "chop" : s.type;
    }

    private static String select(Item item) {
        if (item instanceof ShieldItem) return "shield";
        String motion = Spartan.motion(item);
        if (motion.equals("sweep")) return ThreadLocalRandom.current().nextBoolean() ? "sweep2" : "sweep1";
        if (!motion.isEmpty()) return motion;
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (item instanceof TridentItem || matches(id, "pike_", "spear_", "lance_", "caestus", "rapier_")) return "stab";
        if (matches(id, "halberd_", "hammer_", "mace_", "club_", "katana_", "battleaxe_", "_shovel", "_pickaxe", "_axe", "_hoe")) return "chop";
        if (item instanceof SwordItem || matches(id, "glaive_", "staff", "greatsword_", "longsword_", "saber_", "_sword"))
            return ThreadLocalRandom.current().nextBoolean() ? "sweep2" : "sweep1";
        return "chop";
    }

    private static boolean matches(String id, String... keys) {
        for (String key : keys) if (id.contains(key)) return true;
        return false;
    }

}
