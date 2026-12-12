package bettercombat.mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.HitResult;

final class LegacyMining {
    private static Item tool;
    private static int owner;
    private static double last;
    private static float energy, fade, close;
    private static boolean playing;

    private static int duration(Item item) {
        if (!(item instanceof DiggerItem digger)) return 12;
        float speed = digger.getTier().getSpeed();
        if (item instanceof ShovelItem) return Mth.clamp(22-(int)(speed*.33f),13,22);
        if (item instanceof PickaxeItem) return Mth.clamp(17-(int)(speed*.5f),8,17);
        return Mth.clamp(15-(int)(speed*.5f),6,15);
    }

    static boolean active(Minecraft mc, float partial) {
        var p = mc.player;
        if (p == null || mc.gameMode == null || p.isSpectator() || p.isUsingItem()) {
            tool = null;
            return playing = false;
        }
        Item item = p.getMainHandItem().getItem();
        double now = (double)p.tickCount + partial;
        if (item != tool || owner != p.getId() || now < last || now-last > 24) {
            playing = false;
            tool = item;
            owner = p.getId();
            close = energy = fade = 0;
            last = now;
        }
        float dt = (float)(now-last);
        last = now;
        if (!(item instanceof DiggerItem || item instanceof SwordItem)) return false;
        boolean block = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        boolean held = mc.screen == null && mc.options.keyAttack.isDown();
        boolean mining = held && (mc.gameMode.isDestroying() || block);
        if (held && !block && !mc.gameMode.isDestroying()) return playing = false;
        if (!playing) {
            if (!mining) return false;
            playing = true;
            energy = fade = 0;
            dt = 0;
        }
        if (dt == 0) return true;
        double cap = 0;
        if (block) {
            var d = mc.hitResult.getLocation().subtract(p.getEyePosition(partial));
            double x = d.x*d.x, z = d.z*d.z;
            if (x < 1 && z < 1) cap = Mth.clamp(.6-3*(Math.min(x,z)+.1*Math.max(x,z)),.1,.6);
        }
        if (cap == 0) close = Math.max(0,close-.05f*dt);
        else if (close < .8*cap) close += .04f*dt;
        else if (close > 1.2*cap) close -= .03f*dt;
        float step = dt/duration(item);
        energy += step;
        if (item instanceof AxeItem) {
            if (mining && energy > 1) energy %= 1;
        } else if (item instanceof ShovelItem) {
            if (mining && energy > .75f) energy = 1-energy+step;
        } else {
            fade = Mth.clamp(fade + (mining || energy < .7f ? .33f : -.33f)*dt,0,1);
            if (mining && energy >= .7f) energy = (1-energy)/3+step;
        }
        if (!mining && energy >= 1) playing = false;
        return playing;
    }

    static void apply(PoseStack pose, Minecraft mc, float partial) {
        if (!active(mc,partial)) return;
        if (tool instanceof ShovelItem) dig(pose,energy);
        else if (tool instanceof AxeItem) chop(pose,energy);
        else mine(pose,energy);
    }

    private static void rotate(PoseStack pose,float x,float y,float z) {
        pose.mulPose(Axis.XP.rotationDegrees(x));
        pose.mulPose(Axis.YP.rotationDegrees(y));
        pose.mulPose(Axis.ZP.rotationDegrees(z));
    }

    private static void mine(PoseStack pose,float t) {
        float f, up, twist, bounce = 0;
        if (t <= .2f) {
            float a = t*Mth.PI*2.5f;
            f = 1-Mth.cos(a);
            up = .2f*f;
            twist = Mth.sin(a);
        } else if (t <= .4f) {
            f = 1;
            bounce = Mth.sin((t-.2f)*Mth.PI*5);
            up = .2f;
            twist = fade;
        } else {
            float a = (t-.4f)*Mth.PI*.83333333f;
            f = 1-Mth.sin(a);
            up = .2f-(t-.4f)/3;
            twist = Mth.cos(a);
        }
        pose.translate(-.84f*f+.4f*close,up,f*(close-.5f)+.01f*bounce);
        rotate(pose,-105*f+5*bounce,5*twist,25*twist);
    }

    private static void dig(PoseStack pose,float t) {
        float depth = (.5f-close)*2.5f;
        if (t <= .25f || t > .75f) {
            float f = Math.min(t,1-t);
            pose.translate(-2.2f*f,.4f*f,f*depth);
            rotate(pose,-440*f,280*f,320*f);
            return;
        }
        float f = 1, z = 1;
        if (t <= .45f) {
            f = Mth.sin((t-.25f)*Mth.PI*2.5f);
            z = f*f;
        } else if (t > .55f) {
            float wave = Mth.sin((t-.35f)*Mth.PI*2.5f);
            f = z = wave*wave;
        }
        pose.translate(-.55f-.2f*f,.4f*(.25f-.2f*f),(.25f-.5f*z)*depth);
        rotate(pose,-110-20*f,70-20*f,80-15*f);
    }

    private static void chop(PoseStack pose,float t) {
        float cap = .2f-close;
        float wave = Mth.sin(t*Mth.PI);
        float x = Math.min(12*t,1)*3.5f+.5f;
        float y = Math.min(t*10,.47f);
        float z = -Math.min(t*10,cap);
        if (t <= .6f) x -= Math.min(wave*5.5f,4.5f+cap);
        else {
            x -= 4.5f+cap-(1-wave)*.3f;
            if (t > .85f) {
                float offset = Mth.sin(t-.85f)*6;
                y -= offset;
                z += offset;
                x += (t-.85f)*5.5f;
            }
        }
        pose.translate(1.2f*x,1.1f*y,z);
        rotate(pose,-Math.min(6*t,1)*(140+cap*50),
                Math.min(12*t,1)*150-Math.min(3*t,1)*(50+cap*100)-t*15,
                Math.min(6*t,1)*85);
    }
}
