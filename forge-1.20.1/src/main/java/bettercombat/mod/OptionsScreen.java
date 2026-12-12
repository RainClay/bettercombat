package bettercombat.mod;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.fml.ModLoadingContext;

final class OptionsScreen extends Screen {
    private final Screen parent;
    static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenFactory.class,
                () -> new ConfigScreenFactory((mc, parent) -> new OptionsScreen(parent)));
    }
    private OptionsScreen(Screen parent) {
        super(Component.literal("Better Combat"));
        this.parent = parent;
    }
    @Override protected void init() {
        toggle("actions", CombatConfig.ENABLED, -55);
        toggle("animations", CombatConfig.ANIMATIONS, -31);
        button(value("damage", Math.round(100 * CombatConfig.offhandMultiplier()) + "%"), -7, b -> {
            CombatConfig.DAMAGE.set((Math.round(100 * CombatConfig.offhandMultiplier()) + 5) % 305 / 100.0);
            b.setMessage(value("damage", Math.round(100 * CombatConfig.offhandMultiplier()) + "%"));
        });
        button(value("parry", CombatConfig.parryTicks()), 17, b -> {
            CombatConfig.PARRY.set(CombatConfig.parryTicks() % 40 + 1);
            b.setMessage(value("parry", CombatConfig.parryTicks()));
        });
        button(CommonComponents.GUI_DONE, 46, b -> onClose());
    }
    private Component value(String key, Object v) { return Component.translatable("bettercombat.config." + key, v); }
    private void toggle(String key, BooleanValue option, int y) {
        button(value(key, CommonComponents.optionStatus(option.get())), y, b -> {
            option.set(!option.get());
            b.setMessage(value(key, CommonComponents.optionStatus(option.get())));
        });
    }
    private void button(Component label, int y, Button.OnPress action) {
        addRenderableWidget(Button.builder(label, action).bounds(width/2 - 105, height/2 + y, 210, 20).build());
    }
    @Override public void onClose() { CombatConfig.SPEC.save(); minecraft.setScreen(parent); }
    @Override public void render(GuiGraphics g, int x, int y, float delta) {
        renderBackground(g);
        g.drawCenteredString(font, title, width/2, height/2 - 74, 0xffffff);
        super.render(g, x, y, delta);
    }
}
