package bettercombat.mod.mixin;

import bettercombat.mod.Combat;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class TwoHandChargeMixin {
    @Inject(method={"getAttackStrengthScale(F)F", "m_36403_(F)F"},at=@At("HEAD"),remap=false,cancellable=true,require=1)
    private void bettercombat$charge(float partial, CallbackInfoReturnable<Float> callback) {
        if (Combat.fullSwing((Player)(Object)this)) callback.setReturnValue(1f);
    }
}
