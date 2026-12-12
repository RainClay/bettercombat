package bettercombat.mod;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.eventbus.api.*;

public final class MagicArrows {
    private static final String POWER = "bettercombat:lightning", WEB = "bettercombat:webbing";

    @SubscribeEvent
    public static void shoot(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || !(event.getEntity() instanceof AbstractArrow arrow)
            || !(arrow.getOwner() instanceof LivingEntity owner)) return;
        var bow = owner.getUseItem();
        if (!(bow.getItem() instanceof BowItem)) bow = owner.getMainHandItem();
        if (!(bow.getItem() instanceof BowItem)) bow = owner.getOffhandItem();
        if (!(bow.getItem() instanceof BowItem)) return;
        int level = bow.getEnchantmentLevel(Magic.LIGHTNING.get());
        if (level > 0) arrow.getPersistentData().putInt(POWER, Math.min(level, 5));
        if (bow.getEnchantmentLevel(Magic.WEBBING.get()) > 0) arrow.getPersistentData().putBoolean(WEB, true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || !(arrow.level() instanceof ServerLevel world)) return;
        var hit = event.getRayTraceResult();
        if (hit.getType() == HitResult.Type.MISS) return;
        Entity victim = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
        Entity owner = arrow.getOwner();
        if (victim instanceof Player player && owner instanceof Player shooter && !shooter.canHarmPlayer(player)) return;
        var data = arrow.getPersistentData();
        if (victim instanceof LivingEntity && data.getBoolean(WEB) && owner instanceof Player player) {
            var pos = victim.blockPosition();
            var state = world.getBlockState(pos);
            if (state.canBeReplaced() && state.getFluidState().isEmpty() && world.mayInteract(player, pos) && player.mayBuild())
                world.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
        }
        int power = data.getInt(POWER);
        if (power < 1) return;
        Vec3 center = victim == null ? hit.getLocation() : victim.position();
        if (victim != null) victim.setSecondsOnFire(1);
        for (int i = 0; i < power; i++) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(world);
            if (bolt != null) {
                bolt.setVisualOnly(true);
                bolt.moveTo(center.x + (world.random.nextDouble() - .5) * i, center.y, center.z + (world.random.nextDouble() - .5) * i);
                world.addFreshEntity(bolt);
            }
        }
        double range = .4 + power * .4;
        var area = new AABB(center, center).inflate(range);
        for (var target : world.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target instanceof Player player && owner instanceof Player shooter && !shooter.canHarmPlayer(player)) continue;
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 13, 1, true, false));
            target.invulnerableTime = 0;
            target.hurt(world.damageSources().indirectMagic(arrow, owner), (3 + 2 * power) * (target.isInWaterOrRain() ? 1.5f : 1f));
            target.invulnerableTime = 0;
        }
    }
}
