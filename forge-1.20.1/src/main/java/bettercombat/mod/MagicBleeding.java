package bettercombat.mod;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.registries.ForgeRegistries;

public final class MagicBleeding extends MobEffect {
    MagicBleeding() { super(MobEffectCategory.HARMFUL, 0xff6066); }

    private static boolean immune(LivingEntity e) {
        if (e instanceof AbstractSkeleton || e instanceof AbstractGolem || e instanceof Guardian
            || e instanceof WitherBoss || e instanceof EnderDragon || e instanceof Blaze || e instanceof EnderMan
            || e instanceof Endermite || e instanceof Silverfish || e instanceof Creeper) return true;
        for (var type : e.getActiveEffectsMap().keySet()) {
            var id = ForgeRegistries.MOB_EFFECTS.getKey(type);
            if (id != null && id.getNamespace().equals("potioncore") &&
                (id.getPath().equals("iron_skin") || id.getPath().equals("diamond_skin"))) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void applicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().getEffect() == Magic.BLEEDING.get() && immune(event.getEntity()))
            event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void stack(MobEffectEvent.Added event) {
        var next = event.getEffectInstance();
        var old = event.getOldEffectInstance();
        if (old == null || next.getEffect() != Magic.BLEEDING.get() || next == old) return;
        int duration = old.isInfiniteDuration() || next.isInfiniteDuration() ? -1 : Math.max(old.getDuration(), next.getDuration());
        int amplifier = Math.min(255, old.getAmplifier() + next.getAmplifier());
        next.update(new MobEffectInstance(next.getEffect(), duration, amplifier, old.isAmbient(), old.isVisible(), old.showIcon()));
    }

    // Tick outside the active effect iterator so refreshing the duration synchronizes safely.
    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        var e = event.getEntity();
        if (!(e.level() instanceof ServerLevel world) || !e.isAlive()) return;
        var effect = e.getEffect(Magic.BLEEDING.get());
        if (effect == null) return;
        if (immune(e)) {
            e.removeEffect(effect.getEffect());
            return;
        }
        if (e.tickCount % 20 != 10) return;
        int amp = effect.getAmplifier();
        int extra = e.isInWaterOrRain() && !e.canBreatheUnderwater() ? 10 : 0;
        if (e.isSprinting() && e.getRandom().nextFloat() < .2f) extra += 20;
        if (extra > 0 && !effect.isInfiniteDuration()) {
            e.forceAddEffect(new MobEffectInstance(effect.getEffect(), effect.getDuration() + extra, amp,
                effect.isAmbient(), effect.isVisible(), effect.showIcon()), null);
        }
        e.invulnerableTime = 0;
        e.hurt(world.damageSources().magic(), .5f * (amp + 1));
        e.invulnerableTime = e.hurtTime = 0;
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
            e.getX(), e.getY(.55), e.getZ(), Math.min(127, 16 + amp * 8), e.getBbWidth() * .3, e.getBbHeight() * .2, e.getBbWidth() * .3, .12);
    }
}
