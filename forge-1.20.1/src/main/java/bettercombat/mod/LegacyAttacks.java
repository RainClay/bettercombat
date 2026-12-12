package bettercombat.mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;

// AnimationHandler attack curves with neutral variance. Caller supplies base pose and scale.
final class LegacyAttacks {
    private static final float PI = (float)Math.PI;
    private static float clamp(float a, float b) { return a > b ? b : a; }
    private static float negativeClamp(float a, float b) { return a < b ? b : a; }
    private static float clampMultiplier(float a, float b, float cap) { return clamp(a*b*cap, cap); }

    static void apply(PoseStack pose, boolean off, String type, float energy, float close) {
        switch (type) {
            case "sweep1" -> {
                if (off) animationSweepOffhand1(pose, energy, close);
                else animationSweepMainhand1(pose, energy, close);
            }
            case "sweep2" -> {
                if (off) animationSweepOffhand2(pose, energy, close);
                else animationSweepMainhand2(pose, energy, close);
            }
            case "chop" -> {
                if (off) animationChopOffhand(pose, energy, close);
                else animationChopMainhand(pose, energy, close);
            }
            case "stab" -> {
                if (off) animationStabOffhand(pose, energy, close);
                else animationStabMainhand(pose, energy, close);
            }
        }
    }

    private static void animationSweepMainhand1(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = 0.0F;
        float rotateLeft = 0.0F;
        float closeCap = 0.4F - close;
        rotateUp = -clampMultiplier(energy, 6.0F, 140.0F + closeCap * 40.0F);
        rotateCounterClockwise = clampMultiplier(energy, 12.0F, 150.0F) - clampMultiplier(energy, 3.0F, 50.0F + closeCap * 100.0F) - energy * 15.0F;
        rotateLeft = clampMultiplier(energy, 6.0F, 85.0F);
        moveRight = clampMultiplier(energy, 12.0F, 3.5F) + 0.5F;
        moveUp = clamp(energy*10.0F, 0.47F);
        moveClose = -clamp(energy*10.0F, closeCap);
        if ( energy > 0.6F )
        {
            moveRight -= 4.5F + closeCap - (1.0F - Mth.sin(energy * PI)) * 0.3F;
            if ( energy > 0.85F )
            {
                float f = energy - 0.85F;
                moveUp -= Mth.sin(f) * 6.0F;
                moveClose += Mth.sin(f) * 6.0F;
                moveRight += f * 5.5F;
            }
        }
        else
        {
            moveRight -= clamp(Mth.sin(energy * PI) * 5.5F, 4.5F + closeCap);
        }
        pose.translate(
        1.2F * moveRight * 1.0F,
        1.1F * moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(rotateLeft * 1.0F));
    }

    private static void animationSweepMainhand2(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = 0.0F;
        float rotateLeft = 0.0F;
        float closeCap = 1.0F - close * 2.5F;
        if ( energy > 0.2F )
        {
            if ( energy > 0.6F )
            {
                float f = (energy - 0.6F);
                rotateCounterClockwise = f * -400.0F;
                moveUp = 0.2F - f * 0.5F;
                moveRight = -1.55F + f * 30.0F;
                rotateLeft = 83.0F + f * 12.5F;
                moveClose = (-f * 3.0F) * closeCap;
            }
            else
            {
                if ( energy > 0.4F )
                {
                    float f = (energy - 0.4F);
                    moveUp = 0.2F;
                    moveRight = -1.5F - f * 0.25F;
                    rotateLeft = 75.0F + f * 40.0F;
                    moveClose = (0.2F - f) * closeCap;
                }
                else
                {
                    float f = (energy - 0.2F);
                    moveUp = -0.2F + Mth.sin(f*PI*2.5F) * 0.4F;
                    moveRight = -1.2F - Mth.sin(f*PI*2.5F) * 0.3F;
                    rotateLeft = 25.0F + f * 250.0F;
                    moveClose = energy * 0.5F * closeCap;
                }
            }
        }
        else
        {
            moveUp = -energy;
            moveRight = energy * -6.0F;
            rotateLeft = energy * 125.0F;
            moveClose = energy * 0.5F * closeCap;
        }
        pose.translate(
        0.75F * moveRight * 1.0F,
        1.15F * moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(rotateLeft * 1.0F));
    }

    private static void animationChopMainhand(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = clamp(energy*300.0F,15.0F) - energy*15.0F;
        float rotateLeft = clamp(energy*100.0F,30.0F);
        float closeCap = close - 0.4F;
        if ( energy > 0.2F )
        {
            if ( energy > 0.7F )
            {
                float f = energy - 0.7F;
                moveUp = -f;
                moveRight = -0.7F + f * 2.0F;
                moveClose = closeCap + f * 6.0F;
                rotateUp = -95.0F;
            }
            else
            {
                moveRight = -0.7F;
                moveClose = closeCap;
                rotateUp = -95.0F;
                if ( energy < 0.4F )
                {
                    rotateUp += Mth.sin((energy-0.2F)*PI*5.0F) * 5.0F;
                }
            }
        }
        else
        {
            float f = 1.0F - Mth.cos(energy*PI*2.5F);
            moveRight = f * -0.7F;
            moveClose = f * closeCap;
            rotateUp = f * -95.0F;
        }
        if ( energy <= 0.22F )
        {
            moveUp = Mth.sin(energy*PI*4.6F) * 0.2F;
        }
        pose.translate(
        1.1F * moveRight * 1.0F,
        moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(rotateLeft * 1.0F));
    }

    private static void animationStabMainhand(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = 0.0F;
        float rotateLeft = 0.0F;
        float closeCap = (0.6F - close);
        rotateUp = -clamp(energy * 240.0F, 60.0F);
        rotateCounterClockwise = clamp(energy * 125.0F, 50.0F) - energy * 10.0F;
        rotateLeft = clamp(energy * 75.0F, 30.0F) - energy * 10.0F;
        if ( energy > 0.2F )
        {
            if ( energy > 0.4F )
            {
                if ( energy > 0.8F )
                {
                    float f = (energy - 0.8F);
                    moveClose = -closeCap + f * 2.5F;
                    moveRight = moveClose;
                    moveUp = -moveClose;
                    f *= f;
                    rotateUp += clampMultiplier(f, 25.0F, 70.0F);
                    rotateCounterClockwise -= clampMultiplier(f, 25.0F, 30.0F);
                    rotateLeft -= clampMultiplier(f, 25.0F, 10.0F);
                }
                else
                {
                    moveClose = -closeCap * (energy * 0.25F + 0.9F);
                    moveRight = moveClose;
                    moveUp = -moveClose;
                }
            }
            else
            {
                moveClose = (0.2F - energy) * closeCap * 5.0F;
                moveRight = moveClose;
                moveUp = -moveClose -0.25F * closeCap;
            }
        }
        else
        {
            moveClose = Mth.sin(energy*PI*5.0F) * 0.2F;
            moveUp = -energy * closeCap * 2.5F;
        }
        pose.translate(
        moveRight * 1.0F,
        1.3F * moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(rotateLeft * 1.0F));
    }

    private static void animationChopOffhand(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = clamp(energy*300.0F,15.0F) - energy*15.0F;
        float rotateLeft = clamp(energy*100.0F,30.0F);
        float closeCap = close - 0.4F;
        if ( energy > 0.2F )
        {
            if ( energy > 0.7F )
            {
                float f = energy - 0.7F;
                moveUp = -f;
                moveRight = -0.7F + f * 2.0F;
                moveClose = closeCap + f * 6.0F;
                rotateUp = -95.0F;
            }
            else
            {
                moveRight = -0.7F;
                moveClose = closeCap;
                rotateUp = -95.0F;
                if ( energy < 0.4F )
                {
                    rotateUp += Mth.sin((energy-0.2F)*PI*5.0F) * 5.0F;
                }
            }
        }
        else
        {
            float f = 1.0F - Mth.cos(energy*PI*2.5F);
            moveRight = f * -0.7F;
            moveClose = f * closeCap;
            rotateUp = f * -95.0F;
        }
        if ( energy <= 0.22F )
        {
            moveUp = Mth.sin(energy*PI*4.6F) * 0.2F;
        }
        pose.translate(
        -1.1F * moveRight * 1.0F,
        moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(-rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(-rotateLeft * 1.0F));
    }

    private static void animationSweepOffhand1(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = 0.0F;
        float rotateLeft = 0.0F;
        float closeCap = 0.4F - close;
        rotateUp = -clampMultiplier(energy, 6.0F, 140.0F + closeCap * 40.0F);
        rotateCounterClockwise = clampMultiplier(energy, 12.0F, 150.0F) - clampMultiplier(energy, 3.0F, 50.0F + closeCap * 100.0F) - energy * 15.0F;
        rotateLeft = clampMultiplier(energy, 6.0F, 85.0F);
        moveRight = clampMultiplier(energy, 12.0F, 3.5F) + 0.5F;
        moveUp = clamp(energy*10.0F, 0.47F);
        moveClose = -clamp(energy*10.0F, closeCap);
        if ( energy > 0.6F )
        {
            moveRight -= 4.5F + closeCap - (1.0F - Mth.sin(energy * PI)) * 0.3F;
            if ( energy > 0.85F )
            {
                float f = energy - 0.85F;
                moveUp -= Mth.sin(f) * 6.0F;
                moveClose += Mth.sin(f) * 6.0F;
                moveRight += f * 5.5F;
            }
        }
        else
        {
            moveRight -= clamp(Mth.sin(energy * PI) * 5.5F, 4.5F + closeCap);
        }
        pose.translate(
        1.2F * -moveRight * 1.0F,
        1.1F * moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(-rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(-rotateLeft * 1.0F));
    }

    private static void animationSweepOffhand2(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = 0.0F;
        float rotateLeft = 0.0F;
        float closeCap = 1.0F - close * 2.5F;
        if ( energy > 0.2F )
        {
            if ( energy > 0.6F )
            {
                float f = (energy - 0.6F);
                rotateCounterClockwise = f * -400.0F;
                moveUp = 0.2F - f * 0.5F;
                moveRight = -1.55F + f * 30.0F;
                rotateLeft = 83.0F + f * 12.5F;
                moveClose = (-f * 3.0F) * closeCap;
            }
            else
            {
                if ( energy > 0.4F )
                {
                    float f = (energy - 0.4F);
                    moveUp = 0.2F;
                    moveRight = -1.5F - f * 0.25F;
                    rotateLeft = 75.0F + f * 40.0F;
                    moveClose = (0.2F - f) * closeCap;
                }
                else
                {
                    float f = (energy - 0.2F);
                    moveUp = -0.2F + Mth.sin(f*PI*2.5F) * 0.4F;
                    moveRight = -1.2F - Mth.sin(f*PI*2.5F) * 0.3F;
                    rotateLeft = 25.0F + f * 250.0F;
                    moveClose = energy * 0.5F * closeCap;
                }
            }
        }
        else
        {
            moveUp = -energy;
            moveRight = energy * -6.0F;
            rotateLeft = energy * 125.0F;
            moveClose = energy * 0.5F * closeCap;
        }
        pose.translate(
        0.75F * -moveRight * 1.0F,
        1.15F * moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(-rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(-rotateLeft * 1.0F));
    }

    private static void animationStabOffhand(PoseStack pose, float energy, float close) {
        float moveRight = 0.0F;
        float moveUp = 0.0F;
        float moveClose = 0.0F;
        float rotateUp = 0.0F;
        float rotateCounterClockwise = 0.0F;
        float rotateLeft = 0.0F;
        float closeCap = (0.6F - close);
        rotateUp = -clamp(energy * 240.0F, 60.0F);
        rotateCounterClockwise = clamp(energy * 125.0F, 50.0F) - energy * 10.0F;
        rotateLeft = clamp(energy * 75.0F, 30.0F) - energy * 10.0F;
        if ( energy > 0.2F )
        {
            if ( energy > 0.4F )
            {
                if ( energy > 0.8F )
                {
                    float f = (energy - 0.8F);
                    moveClose = -closeCap + f * 2.5F;
                    moveRight = moveClose;
                    moveUp = -moveClose;
                    f *= f;
                    rotateUp += clampMultiplier(f, 25.0F, 70.0F);
                    rotateCounterClockwise -= clampMultiplier(f, 25.0F, 30.0F);
                    rotateLeft -= clampMultiplier(f, 25.0F, 10.0F);
                }
                else
                {
                    moveClose = -closeCap * (energy * 0.25F + 0.9F);
                    moveRight = moveClose;
                    moveUp = -moveClose;
                }
            }
            else
            {
                moveClose = (0.2F - energy) * closeCap * 5.0F;
                moveRight = moveClose;
                moveUp = -moveClose -0.25F * closeCap;
            }
        }
        else
        {
            moveClose = Mth.sin(energy*PI*5.0F) * 0.2F;
            moveUp = -energy * closeCap * 2.5F;
        }
        pose.translate(
        -moveRight * 1.0F,
        1.3F * moveUp * 1.0F,
        moveClose * 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(rotateUp * 1.0F));
        pose.mulPose(Axis.YP.rotationDegrees(-rotateCounterClockwise * 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(-rotateLeft * 1.0F));
    }
}
