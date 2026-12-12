package bettercombat.mod;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.ForgeHooks;

final class OffhandDamage {
    private OffhandDamage() {}

    // Keep effect and equipment modifiers, replacing only the two held slots.
    private static double damage(ServerPlayer p, ItemStack off) {
        var key = Attributes.ATTACK_DAMAGE;
        var attr = new AttributeInstance(key, ignored -> {});
        attr.replaceFrom(p.getAttribute(key));
        for (var slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND})
            for (var m : p.getItemBySlot(slot).getAttributeModifiers(slot).get(key)) attr.removeModifier(m);
        for (var m : off.getAttributeModifiers(EquipmentSlot.MAINHAND).get(key))
            if (!attr.hasModifier(m)) attr.addTransientModifier(m);
        return attr.getValue() * CombatConfig.offhandMultiplier();
    }

    static void hit(ServerPlayer p, LivingEntity t, ItemStack off) {
        boolean sword = off.getItem() instanceof SwordItem;
        boolean axe = off.getItem() instanceof AxeItem;
        float bonus = EnchantmentHelper.getDamageBonus(off, t.getMobType());
        float amount = (float)damage(p, off) + bonus;
        if (amount <= 0 || !Float.isFinite(amount)) return;
        double chance = (sword ? .10 : axe ? .25 : .05) + p.getLuck() * .1;
        if (p.fallDistance > 0 && !p.onGround() && !p.onClimbable() && !p.isInWater() && !p.hasEffect(MobEffects.BLINDNESS)) chance += .1;
        boolean roll = p.getRandom().nextFloat() < chance;
        // Magic.critical supplies Precision and Brutality through this single event.
        var critical = ForgeHooks.getCriticalHit(p, t, roll, roll ? 1.5f : 1f);
        if (critical != null) amount *= critical.getDamageModifier();
        double push = .5 * ((sword ? .2 : axe ? .8 : 1) + off.getEnchantmentLevel(Enchantments.KNOCKBACK) + (p.isSprinting() ? .4 : 0));
        int fire = off.getEnchantmentLevel(Enchantments.FIRE_ASPECT);
        int sweep = off.getEnchantmentLevel(Enchantments.SWEEPING_EDGE) + (Spartan.melee(off.getItem()) ? Spartan.sweep(off.getItem()) : sword ? 1 : 0);
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        String sound = t.getArmorValue() > 0 ? (sword ? "armor_blade" : "armor_metal") : axe ? "metal_axe" : sword ? "metal_blade" : "stab";
        if (!t.hurt(p.damageSources().playerAttack(p), amount)) return;
        p.setLastHurtMob(t);
        if (fire > 0) t.setSecondsOnFire(fire * 4);
        t.knockback(push, Mth.sin(yaw), -Mth.cos(yaw));
        if (critical != null) p.crit(t);
        if (bonus > 0) p.magicCrit(t);
        if (sweep > 0) sweep(p, t, amount, push, yaw, sweep - 1);
        EnchantmentHelper.doPostHurtEffects(t, p);
        off.getAllEnchantments().forEach((ench, level) -> ench.doPostAttack(p, t, level));
        if (p.getOffhandItem() == off)
            off.hurtAndBreak(axe || off.getItem() instanceof TridentItem ? 2 : 1, p,
                    user -> user.broadcastBreakEvent(InteractionHand.OFF_HAND));
        CombatSounds.play(p, "player.impact_" + sound + "_0");
        p.causeFoodExhaustion(.1f);
    }

    private static void sweep(ServerPlayer p, LivingEntity t, float amount, double push, float yaw, int level) {
        double radius = 1 + p.getBbWidth() + level * .25;
        float splash = Math.min(amount, Math.max(1, amount * level * .25f));
        double force = push * Mth.clamp((4 + level) / 8d, .5, 1);
        double reach = SwingRules.reach(p, InteractionHand.OFF_HAND);
        var area = t.getBoundingBox().inflate(radius * Math.sqrt(2), 1, radius * Math.sqrt(2));
        for (LivingEntity other : p.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (other == p || other == t || !other.isAlive() || other.isSpectator() || !other.isAttackable()
                    || !other.isPickable() || p.isAlliedTo(other) || !p.canAttack(other) || !p.hasLineOfSight(other)
                    || other.distanceToSqr(t) > radius * radius || other.getBoundingBox().distanceToSqr(p.getEyePosition()) > reach * reach
                    || (other instanceof Player victim && !p.canHarmPlayer(victim))) continue;
            if (other.hurt(p.damageSources().playerAttack(p), splash))
                other.knockback(force, Mth.sin(yaw), -Mth.cos(yaw));
        }
        p.sweepAttack();
    }
}
