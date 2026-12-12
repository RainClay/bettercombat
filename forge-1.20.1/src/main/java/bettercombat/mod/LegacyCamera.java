package bettercombat.mod;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.client.event.ViewportEvent;

/** First-person camera displacement, evaluated from swing time without changing player angles. */
final class LegacyCamera {
    private LegacyCamera() {}

    private enum Curve {
        SWEEP, STAB, CHOP, SHIELD;

        private static final int STEPS = 512;
        private final double[] pitch = new double[STEPS + 1];
        private final double[] yaw = new double[STEPS + 1];

        // Integrate the original angular velocities once, including the asymmetric chop.
        static {
            for (Curve curve : values()) {
                for (int i = 1; i <= STEPS; ++i) {
                    double phase = (i - 0.5) * Math.PI / STEPS;
                    double r = switch (curve) {
                        case SWEEP -> Math.sin(-0.3 + 2.09549297 * phase);
                        case STAB -> Math.sin(-1.8 + phase);
                        case CHOP -> Math.cos(1.0 + 2.18169 * phase);
                        case SHIELD -> Math.cos(-0.4 + 2 * phase);
                    };
                    double vertical = curve == CHOP && r < 0 ? -2 * r : -r;
                    double horizontal = switch (curve) {
                        case CHOP -> 0.2 * r;
                        case SHIELD -> -2 * r;
                        default -> -r;
                    };
                    curve.pitch[i] = curve.pitch[i - 1] + vertical / STEPS;
                    curve.yaw[i] = curve.yaw[i - 1] + horizontal / STEPS;
                }
            }
        }

        private static double sample(double[] integral, double t) {
            double position = t * STEPS;
            int i = Math.min((int) position, STEPS - 1);
            double angle = integral[i] + (position - i) * (integral[i + 1] - integral[i]);
            // Remove the residual with zero correction velocity at both ends.
            return angle - integral[STEPS] * t * t * (3 - 2 * t);
        }
    }

    static void apply(LocalPlayer p, ViewportEvent.ComputeCameraAngles event) {
        if (p == null || event.getCamera().getEntity() != p || event.getCamera().isDetached()) return;
        double pitch = 0, yaw = 0;
        for (InteractionHand hand : InteractionHand.values()) {
            double t = LegacyTiming.energy(p, hand, (float) event.getPartialTick());
            if (!(t > 0 && t < 1)) continue;
            int ticks = LegacyTiming.duration(hand);
            if (ticks <= 0) continue;
            Curve curve = switch (LegacyTiming.type(hand)) {
                case "sweep1", "sweep2" -> Curve.SWEEP;
                case "stab" -> Curve.STAB;
                case "chop" -> Curve.CHOP;
                case "shield" -> Curve.SHIELD;
                default -> null;
            };
            if (curve == null) continue;
            boolean main = hand == InteractionHand.MAIN_HAND;
            // Legacy f = swingTimerCap * deltaTicks; deltaTicks = duration * deltaEnergy.
            double scale = (double) ticks * ticks;
            pitch += Curve.sample(curve.pitch, t) * scale * (main && curve == Curve.STAB ? -1 : 1);
            yaw += Curve.sample(curve.yaw, t) * scale * (main ? 1 : -1);
        }
        if (p.getMainArm() == HumanoidArm.LEFT) yaw = -yaw;
        event.setPitch(event.getPitch() + (float) (0.06 * pitch));
        event.setYaw(event.getYaw() + (float) (0.16 * yaw));
    }
}
