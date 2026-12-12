package bettercombat.mod;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = "bettercombat", value = Dist.CLIENT)
public final class ClientCombat {
    private static final KeyMapping OFF = key("offhand", GLFW.GLFW_KEY_R);
    private static final KeyMapping PARRY = key("parry", GLFW.GLFW_KEY_G);
    private static final KeyMapping BASH = key("bash", GLFW.GLFW_KEY_V);
    private static final KeyMapping EQUIP = key("fast_equip", GLFW.GLFW_KEY_X);
    private static boolean guarding;
    private static int owner = -1, readyAt;
    private static float guardPose;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.bettercombat." + name, code, KeyMapping.CATEGORY_GAMEPLAY);
    }

    @Mod.EventBusSubscriber(modid = "bettercombat", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(OFF);
            event.register(PARRY);
            event.register(BASH);
            event.register(EQUIP);
        }
    }

    private static boolean active(Minecraft mc) {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && mc.screen == null && mc.isWindowActive() && CombatConfig.enabled();
    }

    private static int mainStart, mainTicks, mainOwner = -1;
    static float mainProgress(LocalPlayer p, float partial) {
        if (mainOwner == p.getId() && mainTicks > 0 && p.tickCount >= mainStart && p.tickCount < mainStart + mainTicks)
            return (p.tickCount-mainStart+partial)/mainTicks;
        return p.getAttackStrengthScale(partial);
    }

    private static void strike(Minecraft mc, int action, InteractionHand hand) {
        var player = mc.player;
        var stack = player.getItemInHand(hand);
        boolean bash = action == 3;
        if (Spartan.locked(player)) return;
        if (hand != InteractionHand.OFF_HAND || (bash ? !(stack.getItem() instanceof ShieldItem) : !Combat.melee(stack))
                || player.getCooldowns().isOnCooldown(stack.getItem()) || player.isUsingItem() && !(bash && player.isBlocking())) return;
        if (owner == player.getId() && player.tickCount < readyAt) return;
        owner = player.getId();
        int ticks = SwingRules.cooldown(player, hand);
        readyAt = player.tickCount + ticks;
        HandMotion.start(player, hand);
        CombatNetwork.send(action, LegacyTiming.type(hand).equals("sweep2") ? 1 : 0);
        LegacyHud.offhand(ticks);
        player.swing(hand);
    }

    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack()) {
            Minecraft game = Minecraft.getInstance();
            if (active(game) && Combat.weapon(game.player.getMainHandItem())
                    && (game.hitResult == null || game.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK)) {
                if (game.hitResult instanceof EntityHitResult hit && !(hit.getEntity() instanceof LivingEntity)) return;
                event.setCanceled(true);
                event.setSwingHand(false);
                LocalPlayer p = game.player;
                if (p.isUsingItem() || p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem())
                        || (mainOwner == p.getId() && p.tickCount >= mainStart && p.tickCount < mainStart + mainTicks)) return;
                mainOwner = p.getId();
                mainStart = p.tickCount;
                mainTicks = SwingRules.cooldown(p,InteractionHand.MAIN_HAND);
                HandMotion.start(p, InteractionHand.MAIN_HAND);
                CombatNetwork.send(5, LegacyTiming.type(InteractionHand.MAIN_HAND).equals("sweep2") ? 1 : 0);
                p.resetAttackStrengthTicker();
                p.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }
        if (!event.isUseItem()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc)) return;
        if (Spartan.locked(mc.player)) {
            if (event.getHand() == InteractionHand.OFF_HAND) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
            return;
        }
        if (mc.player.isShiftKeyDown()) return;
        var main = mc.player.getMainHandItem();
        if (!main.isEmpty() && !Combat.weapon(main)) return;
        if (!Combat.melee(mc.player.getOffhandItem())) return;
        event.setSwingHand(false);
        event.setCanceled(true);
        strike(mc, 0, InteractionHand.OFF_HAND);
    }

    private static boolean pressed(KeyMapping key) {
        boolean clicked = false;
        while (key.consumeClick()) clicked = true;
        return clicked;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean off = pressed(OFF), bash = pressed(BASH), equip = pressed(EQUIP);
        pressed(PARRY);
        boolean ready = active(mc);
        boolean held = ready && PARRY.isDown();
        if (held != guarding) {
            if (player != null && mc.getConnection() != null) CombatNetwork.send(held ? 1 : 2, -1);
            guarding = held;
        }
        if (!ready) {
            guardPose = 0;
            if (player == null) mainOwner = owner = -1;
            return;
        }
        guardPose = Math.max(0, Math.min(1, guardPose + (held ? 0.25f : -0.25f)));
        if (equip) CombatNetwork.send(4, -1);
        if (bash) {
            strike(mc, 3, InteractionHand.OFF_HAND);
        } else if (off) strike(mc, 0, InteractionHand.OFF_HAND);
    }

    @SubscribeEvent
    public static void renderHand(net.minecraftforge.client.event.RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && CombatConfig.enabled() && event.getHand() == InteractionHand.OFF_HAND && Spartan.locked(mc.player)) {
            event.setCanceled(true);
            return;
        }
        if (mc.player != null && CombatConfig.enabled() && CombatConfig.animations())
            HandMotion.render(mc, event, guardPose);
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || !CombatConfig.animations() || !mc.options.getCameraType().isFirstPerson()) return;
        LegacyCamera.apply(mc.player, event);
    }

}
