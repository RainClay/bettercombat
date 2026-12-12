package bettercombat.mod;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CombatNetwork {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("bettercombat", "combat"), () -> VERSION, VERSION::equals, VERSION::equals);
    private record Action(int action, int variant) {}

    public static void init() {
        CHANNEL.registerMessage(0, Action.class,
                (a, buf) -> buf.writeByte(a.action()).writeInt(a.variant()),
                buf -> new Action(buf.readUnsignedByte(), buf.readInt()),
                (a, supplier) -> {
                    var context = supplier.get();
                    var sender = context.getSender();
                    if (sender != null && a.action() <= 5) {
                        context.enqueueWork(() -> Combat.handle(sender, a.action(), a.variant()));
                    }
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void send(int action, int variant) {
        if (action >= 0 && action <= 5) CHANNEL.sendToServer(new Action(action, variant));
    }
}
