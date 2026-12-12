package bettercombat.mod.mixin;

import bettercombat.mod.Combat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.oblivioussp.spartanweaponry.api.trait.TwoHandedWeaponTrait",remap=false)
abstract class TwoHandedTraitMixin {
    @Inject(method="onItemUpdate", at=@At("HEAD"), cancellable=true, remap=false, require=0)
    private void bettercombat$skipFatigue(@Coerce Object material, net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.level.Level level, LivingEntity actor, int slot, boolean selected,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        // In Spartan 3.2.1 this callback only manages mining fatigue, for either hand.
        if (Combat.ignoreOccupiedSlot(actor)) ci.cancel();
    }

    @Inject(method="modifyDamageDealt",at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void bettercombat$lockedHand(@Coerce Object material, float damage, DamageSource source,
            LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Float> callback) {
        if (Combat.ignoreOccupiedSlot(attacker)) callback.setReturnValue(damage);
    }
}
