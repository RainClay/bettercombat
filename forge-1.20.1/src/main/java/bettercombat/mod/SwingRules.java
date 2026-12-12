package bettercombat.mod;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

/** Shared, side-independent defaults from BetterCombatHand and ConfigurationHandler. */
public final class SwingRules {
    private SwingRules() {}

    private static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private static boolean matches(String id, String... parts) {
        for (String part : parts) if (id.contains(part)) return true;
        return false;
    }

    private static double fatigue(ItemStack stack) {
        if (java.util.Set.of("warhammers","katanas","longswords","battleaxes").contains(Spartan.group(stack.getItem()))) return .3;
        return matches(path(stack), "warhammer_", "katana_", "longsword_", "battleaxe_") ? .3 : 0;
    }

    private static int shieldCooldown(String id) {
        if (id.startsWith("shield_basic_") || id.startsWith("shield_tower_")) {
            boolean tower = id.startsWith("shield_tower_");
            return switch (id.substring(13)) {
                case "diamond" -> tower ? 35 : 25;
                case "gold" -> tower ? 20 : 10;
                case "iron", "silver" -> tower ? 30 : 20;
                case "obsidian" -> tower ? 60 : 50;
                case "wood", "stone" -> tower ? 50 : 40;
                default -> 30;
            };
        }
        return 30;
    }

    public static int cooldown(Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        String id = path(stack);
        if (stack.getItem() instanceof ShieldItem) return shieldCooldown(id);
        ItemStack other = hand == InteractionHand.MAIN_HAND ? p.getOffhandItem() : p.getMainHandItem();
        var key = Attributes.ATTACK_SPEED;
        // Preserve effects and armor, then evaluate the chosen stack in the main slot.
        var speed = new AttributeInstance(key, ignored -> {});
        var source = p.getAttribute(key);
        if (source != null) speed.replaceFrom(source);
        for (var slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND})
            for (var mod : p.getItemBySlot(slot).getAttributeModifiers(slot).get(key))
                speed.removeModifier(mod.getId());
        for (var mod : stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(key))
            if (!speed.hasModifier(mod)) speed.addTransientModifier(mod);
        for (var mod : other.getAttributeModifiers(EquipmentSlot.OFFHAND).get(key))
            if (!speed.hasModifier(mod)) speed.addTransientModifier(mod);
        double rate = speed.getValue();
        if (id.contains("golden_sword")) rate += .2;
        else if (id.contains("wooden_sword")) rate += .1;
        if (!stack.isEmpty() && !other.isEmpty()) rate /= 1 + fatigue(stack) + fatigue(other) / 2;
        return Math.max(8, (int)(20 / Mth.clamp(rate, .1, 20) + .5));
    }

    public static int duration(Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (stack.getItem() instanceof ShieldItem) return 10;
        boolean stab = Spartan.motion(stack.getItem()).equals("stab") || stack.getItem() instanceof TridentItem || matches(path(stack), "pike_", "spear_", "lance_", "caestus", "rapier_");
        return Math.min(cooldown(p, hand), stab ? 13 : 14) - (stab ? 1 : 2);
    }

    /** Convert the legacy countdown damage timestamp to ticks elapsed since start. */
    public static int impact(Player p, InteractionHand hand, String type) {
        if ("shield".equals(type)) return 10 - 7;
        int ticks = duration(p, hand);
        return ticks - Math.round(ticks * ("sweep2".equals(type) ? .5f : .8f)) + 1;
    }

    public static double reach(Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        String id = path(stack);
        if (Spartan.melee(stack.getItem())) return Spartan.reach(stack.getItem());
        if (id.contains("pike_")) return 6;
        if (matches(id, "glaive_", "spear_", "lance_", "halberd_", "staff", "greatsword_")) return 5;
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof DiggerItem || item instanceof TridentItem || item instanceof ShieldItem
                || matches(id,"hammer_","mace_","club_","caestus","katana_","longsword_","saber_","rapier_","battleaxe_","_sword","_pickaxe","_axe","_hoe","_shovel")) return 4;
        return 3.5;
    }
}
