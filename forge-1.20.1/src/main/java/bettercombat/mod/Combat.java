package bettercombat.mod;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bettercombat")
public final class Combat {
    private static final ThreadLocal<Player> FULL_SWING = new ThreadLocal<>();
    public static boolean fullSwing(Player player) { return FULL_SWING.get() == player; }
    public static boolean ignoreOccupiedSlot(LivingEntity actor) {
        return actor instanceof Player player && CombatConfig.enabled() && !player.getOffhandItem().isEmpty()
                && Spartan.locked(player);
    }
    private record Pending(long due, ItemStack stack, boolean bash, net.minecraft.world.level.Level level) {}
    private static final class State {
        Pending main, off;
        long mainReady, ready, guardUntil, guardReady, equipReady, counterUntil;
        ItemStack guardItem;
        boolean secondary;
    }
    private static final WeakHashMap<ServerPlayer, State> STATES = new WeakHashMap<>();
    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p, k -> new State()); }
    private static boolean shield(ItemStack stack) { return stack.canPerformAction(ToolActions.SHIELD_BLOCK); }
    static boolean melee(ItemStack stack) {
        if (!Spartan.group(stack.getItem()).isEmpty()) return Spartan.melee(stack.getItem());
        return stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof TridentItem;
    }

    static boolean weapon(ItemStack stack) {
        return melee(stack) || Spartan.group(stack.getItem()).isEmpty() && stack.getItem() instanceof DiggerItem;
    }

    // Direct hits take priority over the expanded legacy hit boxes.
    static LivingEntity pick(Player p, InteractionHand hand) {
        double reach = SwingRules.reach(p, hand);
        var eye = p.getEyePosition();
        var aim = p.getLookAngle();
        var end = eye.add(aim.scale(reach));
        LivingEntity best = null;
        double score = Double.MAX_VALUE;
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(reach+1))) {
            if (t == p || !t.isAlive() || !t.isAttackable() || !t.isPickable() || t.isSpectator()
                || p.isPassengerOfSameVehicle(t) || !p.canAttack(t) || !p.hasLineOfSight(t)
                || (t instanceof Player other && !p.canHarmPlayer(other))) continue;
            var box = t.getBoundingBox();
            if (box.distanceToSqr(eye)>reach*reach || box.getCenter().subtract(eye).dot(aim)<=0) continue;
            var wide = box.inflate(.5,0,.5).expandTowards(0,1,0);
            if (!wide.contains(eye) && wide.clip(eye,end).isEmpty()) continue;
            double rank = box.distanceToSqr(eye) + (box.contains(eye) || box.clip(eye,end).isPresent() ? 0 : 20);
            if (rank < score) { best=t; score=rank; }
        }
        return best;
    }

    static void handle(ServerPlayer p, int action, int id) {
        if (!CombatConfig.enabled() || !p.isAlive() || p.isRemoved() || p.isSpectator()) return;
        State s = state(p);
        long now = p.level().getGameTime();
        if (action == 2) { s.guardUntil = 0; return; }
        if (p.isSleeping() || p.containerMenu != p.inventoryMenu) return;
        ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
        if (action == 5) {
            if (now < s.mainReady || s.main != null || !weapon(main) || p.isUsingItem() || p.getCooldowns().isOnCooldown(main.getItem())) return;
            s.guardUntil = 0;
            s.mainReady = now + SwingRules.cooldown(p, InteractionHand.MAIN_HAND);
            s.main = begin(p, InteractionHand.MAIN_HAND, id, false, now);
            return;
        }
        if (action == 1) {
            if (now >= s.guardReady && !p.isUsingItem() && melee(main) && !p.getCooldowns().isOnCooldown(main.getItem())) {
                s.guardUntil = now + CombatConfig.parryTicks();
                s.guardReady = s.guardUntil + 10;
                s.guardItem = main;
            }
            return;
        }
        if (action == 4) {
            if (now >= s.equipReady && !p.isUsingItem()) {
                s.equipReady = now + 6;
                if (!melee(main)) equip(p, InteractionHand.MAIN_HAND, false);
                if (!Spartan.locked(p) && !shield(off) && !melee(off) && !equip(p, InteractionHand.OFF_HAND, true))
                    equip(p, InteractionHand.OFF_HAND, false);
                p.inventoryMenu.broadcastChanges();
            }
            return;
        }
        if (Spartan.locked(p)) return;
        boolean bash = action == 3;
        if (now < s.ready || s.secondary || (bash ? !shield(off) : !melee(off))
                || p.getCooldowns().isOnCooldown(off.getItem())
                || (p.isUsingItem() && !(bash && p.isBlocking() && p.getUsedItemHand() == InteractionHand.OFF_HAND))) return;
        if (s.off != null) return;
        s.ready = now + SwingRules.cooldown(p, InteractionHand.OFF_HAND);
        s.guardUntil = 0;
        s.off = begin(p, InteractionHand.OFF_HAND, id, bash, now);
    }

    private static Pending begin(ServerPlayer p, InteractionHand hand, int variant, boolean bash, long now) {
        ItemStack stack = p.getItemInHand(hand);
        String type = bash ? "shield" : stack.getItem() instanceof TridentItem ? "stab"
                : stack.getItem() instanceof SwordItem ? (variant == 1 ? "sweep2" : "sweep1") : "chop";
        String motion = Spartan.motion(stack.getItem());
        if (!motion.isEmpty()) type = motion.equals("sweep") ? (variant == 1 ? "sweep2" : "sweep1") : motion;
        if (!bash) {
            String sound = stack.getItem() instanceof AxeItem ? "metal_axe" : stack.getItem() instanceof SwordItem ? "metal_blade" : "normal";
            boolean left = (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) == (hand == InteractionHand.MAIN_HAND);
            CombatSounds.play(p,"player.swing_" + sound + (left ? "_left_0" : "_right_0"));
        }
        return new Pending(now + SwingRules.impact(p,hand,type),stack,bash,p.level());
    }

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        State s = STATES.get(p);
        if (s == null) return;
        s.main = resolve(p,s,s.main,InteractionHand.MAIN_HAND);
        s.off = resolve(p,s,s.off,InteractionHand.OFF_HAND);
    }

    private static Pending resolve(ServerPlayer p, State s, Pending swing, InteractionHand hand) {
        if (swing == null || (hand == InteractionHand.OFF_HAND && Spartan.locked(p)) || !CombatConfig.enabled() || !p.isAlive() || p.isSpectator() || p.isSleeping()
                || p.containerMenu != p.inventoryMenu || p.level() != swing.level || p.getItemInHand(hand) != swing.stack
                || swing.stack.isEmpty() || p.getCooldowns().isOnCooldown(swing.stack.getItem())
                || (p.isUsingItem() && !(swing.bash && p.isBlocking()))) return null;
        if (p.level().getGameTime() < swing.due) return swing;
        LivingEntity t = pick(p,hand);
        if (hand == InteractionHand.MAIN_HAND) {
            if (t == null) p.resetAttackStrengthTicker();
            else if (Spartan.twoHanded(swing.stack.getItem())) {
                // This swing already passed our server cooldown gate at wind-up.
                FULL_SWING.set(p);
                try { p.attack(t); } finally { FULL_SWING.remove(); }
            } else p.attack(t);
            return null;
        }
        if (t == null || swing.bash && !p.canReach(t,0)) return null;
        s.secondary = true;
        try {
            if (MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(p,t)) || p.getOffhandItem() != swing.stack) return null;
            if (!swing.bash) OffhandDamage.hit(p,t,swing.stack);
            else if (t.hurt(p.damageSources().playerAttack(p),3F)) {
                t.knockback(1.2,p.getX()-t.getX(),p.getZ()-t.getZ());
                swing.stack.hurtAndBreak(1,p,user -> user.broadcastBreakEvent(hand));
                CombatSounds.play(p,"player.bash_metal_shield_0");
                p.causeFoodExhaustion(.1f);
            }
        } finally { s.secondary = false; }
        return null;
    }

    @SubscribeEvent
    public static void preventOffhandUse(net.minecraftforge.event.entity.player.PlayerInteractEvent event) {
        if (event.isCancelable() && event.getHand() == InteractionHand.OFF_HAND && CombatConfig.enabled()
                && Spartan.locked(event.getEntity())) event.setCanceled(true);
    }

    private static boolean equip(ServerPlayer p, InteractionHand hand, boolean wantShield) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == inv.selected) continue;
            var candidate = inv.items.get(i);
            if (hand == InteractionHand.OFF_HAND && Spartan.offhandDisabled(candidate.getItem())) continue;
            if (wantShield ? shield(candidate) : melee(candidate)) {
                inv.items.set(i, p.getItemInHand(hand));
                p.setItemInHand(hand, candidate);
                inv.setChanged();
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void parry(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !CombatConfig.enabled()
                || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker)
                || event.getSource().is(DamageTypeTags.BYPASSES_SHIELD)) return;
        State s = state(p);
        long now = p.level().getGameTime();
        if (now >= s.guardUntil || p.getMainHandItem() != s.guardItem || p.isUsingItem()
                || p.getLookAngle().dot(attacker.position().subtract(p.position())) <= 0) return;
        event.setCanceled(true);
        s.guardUntil = 0;
        s.counterUntil = now + 20;
        attacker.knockback(0.8, p.getX()-attacker.getX(), p.getZ()-attacker.getZ());
        CombatSounds.play(p, "player.block_metal_light_0");
    }

    @SubscribeEvent
    public static void mainAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && CombatConfig.enabled()) state(p).guardUntil = 0;
    }

    @SubscribeEvent
    public static void counter(LivingHurtEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer p) || !CombatConfig.enabled()
                || !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        State s = state(p);
        if (!s.secondary && s.counterUntil > p.level().getGameTime() && melee(p.getMainHandItem())) {
            s.counterUntil = 0;
            event.setAmount(event.getAmount() * 1.25F);
        }
    }
}
