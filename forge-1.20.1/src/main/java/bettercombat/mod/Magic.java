package bettercombat.mod;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.registries.*;

import static net.minecraft.world.entity.EquipmentSlot.*;
import static net.minecraft.world.item.enchantment.Enchantment.Rarity.*;
import static net.minecraft.world.item.enchantment.EnchantmentCategory.*;

public final class Magic {
    private static final DeferredRegister<Enchantment> ENCHANTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, "bettercombat");
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, "bettercombat");
    public static final RegistryObject<Enchantment> GOURMAND = ENCHANTS.register("gourmand", () ->
        new Spell(RARE, ARMOR_CHEST, 1, 15, 0, CHEST));
    public static final RegistryObject<Enchantment> LIGHTNING = ENCHANTS.register("lightning", () ->
        new Spell(VERY_RARE, BOW, 5, 20, 2, MAINHAND, OFFHAND));
    public static final RegistryObject<Enchantment> WEBBING = ENCHANTS.register("webbing", () ->
        new Spell(VERY_RARE, BOW, 1, 25, 0, MAINHAND, OFFHAND));
    public static final RegistryObject<Enchantment> REVITALIZE = ENCHANTS.register("revitalize", Magic::wearable);
    public static final RegistryObject<Enchantment> SORCERY = ENCHANTS.register("sorcery", Magic::wearable);
    public static final RegistryObject<MobEffect> BLEEDING = EFFECTS.register("bleeding", MagicBleeding::new);
    public static final RegistryObject<MobEffect> PRECISION = beneficial("precision", 0xf6f066);
    public static final RegistryObject<MobEffect> BRUTALITY = beneficial("brutality", 0xf66066);
    public static final RegistryObject<MobEffect> AETHEREALIZED = beneficial("aetherealized", 0x79f6f0);

    public static void register(IEventBus bus) {
        ENCHANTS.register(bus);
        EFFECTS.register(bus);
        MinecraftForge.EVENT_BUS.register(Magic.class);
        MinecraftForge.EVENT_BUS.register(MagicBleeding.class);
        MinecraftForge.EVENT_BUS.register(MagicArrows.class);
    }

    private static RegistryObject<MobEffect> beneficial(String id, int color) {
        return EFFECTS.register(id, () -> new MobEffect(MobEffectCategory.BENEFICIAL, color) {});
    }

    private static Enchantment wearable() {
        return new Spell(COMMON, WEARABLE, 5, 10, 5, HEAD, CHEST, LEGS, FEET);
    }

    private static final class Spell extends Enchantment {
        private final int max, base, step;
        Spell(Rarity rarity, EnchantmentCategory category, int max, int base, int step, EquipmentSlot... slots) {
            super(rarity, category, slots);
            this.max = max;
            this.base = base;
            this.step = step;
        }
        @Override public int getMaxLevel() { return max; }
        @Override public int getMinCost(int level) { return base + step * level; }
        @Override public int getMaxCost(int level) { return getMinCost(level) + 50; }
        @Override public boolean isTreasureOnly() { return this == GOURMAND.get(); }
        @Override protected boolean checkCompatibility(Enchantment other) {
            return super.checkCompatibility(other) && !(this == WEBBING.get() && other == Enchantments.PUNCH_ARROWS);
        }
    }

    @SubscribeEvent
    public static void heal(LivingHealEvent event) {
        int level = EnchantmentHelper.getEnchantmentLevel(REVITALIZE.get(), event.getEntity());
        if (level > 0) event.setAmount(event.getAmount() * (1 + .2f * level));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void absorb(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide || event.getAmount() <= 0
            || EnchantmentHelper.getEnchantmentLevel(GOURMAND.get(), player) == 0) return;
        var food = player.getFoodData();
        float remaining = food.getFoodLevel() + food.getSaturationLevel() - event.getAmount();
        int hunger = Math.max(0, Math.min((int) remaining, food.getFoodLevel() - (int) event.getAmount()));
        food.setFoodLevel(hunger);
        food.setSaturation(Math.max(0, remaining - hunger));
        event.setAmount(Math.max(0, -remaining));
    }

    private static int level(LivingEntity entity, RegistryObject<MobEffect> type) {
        var instance = entity.getEffect(type.get());
        return instance == null ? 0 : instance.getAmplifier() + 1;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void critical(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (event.getResult() == Event.Result.DENY || player.level().isClientSide) return;
        if (!event.isVanillaCritical() && event.getResult() != Event.Result.ALLOW) {
            int precision = level(player, PRECISION);
            if (precision == 0 || player.getRandom().nextFloat() >= .1f * precision) return;
            event.setResult(Event.Result.ALLOW);
            event.setDamageModifier(Math.max(1.5f, event.getDamageModifier()));
        }
        event.setDamageModifier(event.getDamageModifier() + .1f * level(player, BRUTALITY));
    }

    @SubscribeEvent
    public static void convert(LivingHurtEvent event) {
        var source = event.getSource();
        var target = event.getEntity();
        if (!(target.level() instanceof ServerLevel world) || !(source.getEntity() instanceof LivingEntity attacker)) return;
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) {
            int sorcery = EnchantmentHelper.getEnchantmentLevel(SORCERY.get(), attacker);
            event.setAmount(event.getAmount() * (1 + .1f * sorcery));
            return;
        }
        int power = level(attacker, AETHEREALIZED);
        if (power == 0 || event.getAmount() <= 0 || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)) return;
        float magic = event.getAmount() * Math.min(1, .2f * power);
        event.setAmount(event.getAmount() - magic);
        int previous = target.invulnerableTime;
        target.invulnerableTime = 0;
        target.hurt(world.damageSources().indirectMagic(attacker, attacker), magic);
        target.invulnerableTime = previous;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            double x = target.getX() + 1.5 * Math.cos(angle), z = target.getZ() + 1.5 * Math.sin(angle);
            world.sendParticles(ParticleTypes.ENCHANTED_HIT, x, target.getY(.5), z, 2, .05, .1, .05, .05);
            if (i % 3 == 0) world.sendParticles(ParticleTypes.ENCHANT, x, target.getY(.5), z, 3, .1, .1, .1, .15);
        }
    }
}
