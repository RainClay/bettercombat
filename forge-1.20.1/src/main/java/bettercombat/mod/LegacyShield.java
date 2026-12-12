package bettercombat.mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.HitResult;

final class LegacyShield {
    private LegacyShield() {}

    private static final class Motion {
        int owner, tick;
        Item item;
        float fraction, block, close, equip;
    }
    private static final Motion[] HANDS = {new Motion(), new Motion()};

    // Caller owns push/pop and draws with ItemDisplayContext.NONE.
    static void apply(PoseStack pose, LocalPlayer player, InteractionHand hand, float energy, float partial) {
        var stack = player.getItemInHand(hand);
        var mc = Minecraft.getInstance();
        Motion state = HANDS[hand.ordinal()];
        float dt = (player.tickCount - state.tick) + partial - state.fraction;
        if (state.owner != player.getId() || state.item != stack.getItem() || dt > 6 || dt < -1) {
            state.owner = player.getId();
            state.item = stack.getItem();
            state.block = state.close = 0;
            state.equip = -1;
            dt = 0;
        }
        state.tick = player.tickCount;
        state.fraction = partial;
        dt = Math.max(0, dt);
        boolean blocking = player.isUsingItem() && player.getUsedItemHand() == hand
                && player.getUseItem().getUseAnimation() == UseAnim.BLOCK;
        state.block = Mth.clamp(state.block + dt * (blocking ? 3 : -2), 0f, 10f);
        state.equip = Math.min(0f, state.equip + .25f * dt);

        float cap = 0;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            var delta = mc.hitResult.getLocation().subtract(player.getEyePosition(partial));
            double x = delta.x * delta.x, z = delta.z * delta.z;
            if (x < 1 && z < 1) cap = (float) Mth.clamp(.6 - 3 * (Math.min(x,z) + .1 * Math.max(x,z)), .1, .6);
        }
        if (cap == 0) state.close = Math.max(0, state.close - dt * .05f);
        else if (state.close < cap * .8f) state.close = Math.min(cap, state.close + dt * .04f);
        else if (state.close > cap * 1.2f) state.close = Math.max(cap, state.close - dt * .03f);

        // Original animation assumes the shield is on the physical left.
        boolean main = hand == InteractionHand.MAIN_HAND;
        float mirror = (player.getMainArm() == HumanoidArm.LEFT) == main ? 1f : -1f;
        if (player.swingingArm != null && player.swingingArm != hand) {
            float away = Mth.sin(player.getAttackAnim(partial) * Mth.PI);
            pose.translate(-mirror * .125f * away, -.05f * away, 0);
        }
        if (energy > 0 && energy < 1) {
            float bash = Math.min(1f, Mth.sin(energy * Mth.PI) * 1.25f);
            pose.mulPose(Axis.YP.rotationDegrees(mirror * 40f * bash));
            pose.mulPose(Axis.XP.rotationDegrees(-5f * bash));
            pose.mulPose(Axis.ZP.rotationDegrees(mirror * 1.5f * bash));
            pose.translate(0, .05f * bash, -1.25f * bash);
        }
        float block = state.block;
        if (block > 0) {
            pose.mulPose(Axis.YP.rotationDegrees(-mirror * .75f * block));
            pose.mulPose(Axis.XP.rotationDegrees(1.25f * block));
            pose.mulPose(Axis.ZP.rotationDegrees(-mirror * 1.5f * block));
            pose.translate(mirror * .06f * block, .008f * block, .04f * block);
        }
        pose.mulPose(Axis.YP.rotationDegrees(mirror * 210f));
        var model = mc.getItemRenderer().getModel(stack, player.level(), player, player.getId());
        if (model.isCustomRenderer() || model.isGui3d()) pose.translate(mirror, -.52f, 1.8f);
        else pose.translate(mirror * .27f, -.9f, 1.3f);
        pose.translate(0, .02f * Mth.sin((player.tickCount + partial) * .02f), -.6f * state.close);
        pose.translate(0, state.equip, -.25f * state.equip);
        pose.scale(1.36f, 1.36f, 1.36f);
    }
}
