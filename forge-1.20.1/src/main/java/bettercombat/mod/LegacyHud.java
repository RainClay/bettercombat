package bettercombat.mod;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import java.lang.ref.WeakReference;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Bettercombat.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LegacyHud {
    private static final ResourceLocation ICONS = texture("icons");
    private static final ResourceLocation[][] SWEEPS = {
        {texture("mainhand_sweep_1"), texture("mainhand_sweep_2")},
        {texture("offhand_sweep_1"), texture("offhand_sweep_2")}
    };
    private static final int[] frames = new int[2];
    private static final float[] previous = new float[2];
    private static WeakReference<LocalPlayer> owner = new WeakReference<>(null);
    private static int start, duration;

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(Bettercombat.MODID, "textures/gui/" + name + ".png");
    }

    @SubscribeEvent
    public static void disabledSlot(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.isSpectator() || mc.options.hideGui || !CombatConfig.enabled()
                || p.getOffhandItem().isEmpty() || !Spartan.locked(p)) return;
        GuiGraphics g = event.getGuiGraphics();
        int x = g.guiWidth()/2 + (p.getMainArm() == HumanoidArm.LEFT ? 102 : -118);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(ICONS,x,g.guiHeight()-19,16,0,16,16);
        RenderSystem.disableBlend();
    }

    public static void offhand(int ticks) {
        LocalPlayer p = Minecraft.getInstance().player;
        owner = new WeakReference<>(p);
        start = p == null ? 0 : p.tickCount;
        duration = Math.max(0, ticks);
        frames[1] = 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderGuiOverlayEvent.Pre event) {
        if (!VanillaGuiOverlay.CROSSHAIR.id().equals(event.getOverlay().id())) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.isSpectator() || mc.options.hideGui || mc.options.renderDebug
                || !mc.options.getCameraType().isFirstPerson() || !CombatConfig.enabled()) return;
        GuiGraphics g = event.getGuiGraphics();
        float partial = event.getPartialTick();
        event.setCanceled(true);
        g.pose().pushPose();
        RenderSystem.enableBlend();
        try {
            g.pose().translate(0, 0, 200);
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            int x = g.guiWidth()/2 - 7, y = g.guiHeight()/2 - 7;
            g.blit(ICONS, x, y, 0, 0, 16, 16);
            if (mc.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR)
                cooldowns(g, p, partial, x, y);
            RenderSystem.defaultBlendFunc();
            if (CombatConfig.animations()) {
                sweep(mc, g, InteractionHand.MAIN_HAND, partial);
                if (!Spartan.locked(p)) sweep(mc, g, InteractionHand.OFF_HAND, partial);
            }
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    private static void cooldowns(GuiGraphics g, LocalPlayer p, float partial, int x, int y) {
        float main = ClientCombat.mainProgress(p, partial);
        float off = owner.get() == p && duration > 0
                ? Mth.clamp((p.tickCount - start + partial) / duration, 0f, 1f) : 1f;
        Item item = p.getOffhandItem().getItem();
        if (item instanceof ShieldItem)
            off = Math.min(off, 1f - p.getCooldowns().getCooldownPercent(item, partial));
        if (Spartan.locked(p)) {
            if (main < 1) {
                g.blit(ICONS,x-1,y+12,68,94,17,8);
                g.blit(ICONS,x-1,y+12,68,102,(int)(main*18),8);
            }
            return;
        }
        if (Combat.melee(p.getOffhandItem())
                || item instanceof ShieldItem || (off < 1 && !p.getOffhandItem().isEmpty())) {
            boolean left = p.getMainArm() == HumanoidArm.LEFT;
            vertical(g, x, y, main, left);
            vertical(g, x, y, off, !left);
        } else if (main < 1) {
            g.blit(ICONS, x-1, y+12, 68, 94, 17, 8);
            g.blit(ICONS, x-1, y+12, 68, 102, (int)(main*18), 8);
        }
    }

    private static void vertical(GuiGraphics g, int x, int y, float progress, boolean left) {
        if (progress >= 1) return;
        int h = (int)(progress * 18), u = left ? 35 : 51;
        x += left ? -8 : 15;
        g.blit(ICONS, x, y, u, 94, 8, 17);
        if (h > 0) g.blit(ICONS, x, y+17-h, u+8, 111-h, 8, h);
    }

    private static void sweep(Minecraft mc, GuiGraphics g, InteractionHand hand, float partial) {
        int index = hand.ordinal();
        float energy = LegacyTiming.energy(mc.player, hand, partial);
        String type = LegacyTiming.type(hand);
        boolean alt = "sweep2".equals(type);
        if (energy < previous[index]) frames[index] = 0;
        previous[index] = energy;
        if ((!alt && !"sweep1".equals(type)) || energy <= (alt ? .625f : .25f)
                || (index == 0 && mc.gameMode != null && mc.gameMode.isDestroying())) {
            frames[index] = 0;
            return;
        }
        int frame = frames[index];
        if (frame >= 16) return;
        if (!mc.isPaused()) frames[index]++;
        boolean left = (index == 1) != (mc.player.getMainArm() == HumanoidArm.LEFT);
        int dx = alt ? (left ? 8-64 : -18) : (left ? 2-64 : -2);
        int dy = alt ? (left ? 13 : -42) : (left ? -13 : -10);
        float scale = (float)(mc.getWindow().getHeight() / (128.0 * mc.getWindow().getGuiScale()));
        if (scale <= 0) return;
        var pose = g.pose();
        pose.pushPose();
        try {
            pose.scale(scale, scale, 1);
            if (alt) pose.mulPose(Axis.ZP.rotationDegrees(left ? -14 : 14));
            pose.translate(g.guiWidth()/(2*scale) + dx, g.guiHeight()/(2*scale) + dy, 0);
            // Legacy Gui.drawTexturedModalRect used a 256-unit UV space even for 512px sheets.
            g.blit(SWEEPS[left ? 1 : 0][alt ? 1 : 0], 0, 0, (frame%4)*64, (frame/4)*32, 64, 32);
        } finally {
            pose.popPose();
        }
    }
}
