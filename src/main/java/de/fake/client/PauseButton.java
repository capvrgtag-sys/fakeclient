package de.fake.client;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Mod-Logo als Knopf im Pausenmenue, links neben "Optionen". */
public class PauseButton {
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("fakeclient", "textures/gui/logo_btn.png");

    /** x, y, Groesse; null, wenn der Optionen-Knopf nicht gefunden wurde. */
    private static int[] rect(Screen screen) {
        String options = Component.translatable("menu.options").getString();
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget w && w.getMessage().getString().equals(options)) {
                return new int[]{w.getX() - 24, w.getY(), 20};
            }
        }
        return null;
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof PauseScreen)) return;
            ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
                int[] r = rect(s);
                if (r == null) return;
                boolean over = mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[2];
                int accent = 0xFF000000 | Theme.accent();
                g.fill(r[0], r[1], r[0] + r[2], r[1] + r[2], over ? 0xE0303040 : 0xE0181820);
                g.outline(r[0], r[1], r[2], r[2], over ? accent : 0xFF55556A);
                g.blit(RenderPipelines.GUI_TEXTURED, LOGO, r[0] + 2, r[1] + 2, 0f, 0f, 16, 16, 32, 32, 32, 32);
                if (over) g.setTooltipForNextFrame(Minecraft.getInstance().font, Component.literal("Fake Client"), mx, my);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                int[] r = rect(s);
                if (r == null) return true;
                double x = event.x(), y = event.y();
                if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[2]) {
                    Sfx.click(1.9f, 0.28f);
                    Minecraft.getInstance().gui.setScreen(new MenuScreen());
                    return false;
                }
                return true;
            });
        });
    }
}
