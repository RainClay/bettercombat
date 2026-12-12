package bettercombat.mod;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;

final class HandMotion {
    private static float last, close, parry, block;
    private static final float[] sprint = new float[2];
    private static int owner = -1;
    static void start(LocalPlayer player, InteractionHand hand) {
        LegacyTiming.start(player, hand);
    }
    private static void update(Minecraft mc, LocalPlayer p, float partial, boolean guarding) {
        float now = p.tickCount + partial;
        if (owner != p.getId() || now < last - 1) {
            owner = p.getId();
            close = parry = block = sprint[0] = sprint[1] = 0;
            last = now;
        }
        float dt = Mth.clamp(now-last, 0, 1);
        last = now;
        if (dt == 0) return;
        parry = Mth.clamp(parry + dt*(guarding ? 3 : -3), 0, 10);
        block = Mth.clamp(block + dt*(p.isBlocking() ? 3 : -3), 0, 10);
        for (var hand : InteractionHand.values()) {
            int i = hand.ordinal();
            boolean running = p.isSprinting() && LegacyTiming.energy(p,hand,partial) == 0;
            sprint[i] = Mth.clamp(sprint[i]+dt*(running ? 4 : -3),0,20);
        }
        double cap = 0;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            var d = mc.hitResult.getLocation().subtract(p.getEyePosition(partial));
            double x = d.x*d.x, z = d.z*d.z;
            if (x < 1 && z < 1) cap = Mth.clamp(.6-3*(Math.min(x,z)+.1*Math.max(x,z)), .1,.6);
        }
        if (cap == 0) close = Math.max(0,close-dt*.05f);
        else if (close < cap*.8) close += dt*.04f;
        else if (close > cap*1.2) close -= dt*.03f;
    }
    static void render(Minecraft mc, RenderHandEvent event, float guard) {
        var p = mc.player;
        var hand = event.getHand();
        var stack = event.getItemStack();
        var item = stack.getItem();
        boolean shield = item instanceof ShieldItem;
        if (!shield && !Combat.weapon(stack)) return;
        String motion = Spartan.motion(item);
        if (p.isUsingItem() && p.getUsedItemHand() == hand && !shield) return;
        boolean off = hand == InteractionHand.OFF_HAND;
        float partial = event.getPartialTick();
        boolean mining = !off && !shield && LegacyMining.active(mc,partial);
        update(mc,p,partial,guard>0);
        float energy = LegacyTiming.energy(p,hand,partial);
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            boolean mirror = p.getMainArm() == HumanoidArm.LEFT;
            if (!shield && mirror) pose.scale(-1,1,1);
            if (shield) LegacyShield.apply(pose,p,hand,energy,partial);
            else {
                int side = off ? -1 : 1;
                float run = sprint[hand.ordinal()];
                pose.translate(off ? -.7f : .685f,-.6f,-1);
                if (motion.equals("chop") || motion.isEmpty() && item instanceof DiggerItem) {
                    pose.mulPose(Axis.XP.rotationDegrees(-11-run));
                    pose.translate(.02f*side,.08f,0);
                    pose.mulPose(Axis.YP.rotationDegrees(-16*side));
                    pose.mulPose(Axis.ZP.rotationDegrees(-8*side));
                } else if (motion.equals("stab") || item instanceof TridentItem) {
                    pose.mulPose(Axis.XP.rotationDegrees(-44-run));
                    pose.translate(0,-close,0);
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(-13-run));
                    pose.mulPose(Axis.YP.rotationDegrees(-13*side));
                    pose.mulPose(Axis.ZP.rotationDegrees(-13*side));
                }
                if (!off) pose.translate(block*.016f,-block*.012f,0);
                float other = LegacyTiming.energy(p,off ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND,partial);
                float f = Mth.sin(other*Mth.PI);
                pose.translate(f*(off ? -.125f : .0625f),f*(off ? -.05f : -.025f),0);
                pose.translate(0,Mth.sin(last*.02f)*.02f,close*.6f);
                if (mining) LegacyMining.apply(pose,mc,partial);
                else if (energy > 0) LegacyAttacks.apply(pose,off,LegacyTiming.type(hand),energy,close);
                else {
                    if (!off && parry > 0) {
                        float t = parry*Mth.PI*.1f;
                        float x = .5f*(parry < 5 ? 1-Mth.cos(t) : 2-Mth.sin(t));
                        pose.mulPose(new Quaternionf().rotationAxis(x*40*Mth.DEG_TO_RAD,-15,50,85));
                        pose.translate(-x*.35f,x*.2f,x*.01f);
                    }
                    float equip = LegacyTiming.equip(p,hand,partial);
                    pose.translate(0,equip,-equip*.25f);
                }
                pose.scale(1.36f,1.36f,1.36f);
                if (mirror) pose.scale(-1,1,1);
            }
            boolean left = off != mirror;
            var context = shield ? ItemDisplayContext.NONE : left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            mc.gameRenderer.itemInHandRenderer.renderItem(p,stack,context,left,pose,event.getMultiBufferSource(),event.getPackedLight());
            event.setCanceled(true);
        } finally { pose.popPose(); }
    }
}
