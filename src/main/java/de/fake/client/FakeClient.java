package de.fake.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.fake.client.mixin.SlotAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public class FakeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PauseButton.register();
        KeyMapping menu = key("key.fakeclient.menu", InputConstants.KEY_J);
        KeyMapping capture = key("key.fakeclient.capture", InputConstants.KEY_K);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) {
                if (mc.player != null && Config.data.keyEnabled) mc.gui.setScreen(new MenuScreen());
            }
            while (capture.consumeClick()) {
                if (mc.player != null) Fakes.capture(mc.player.getMainHandItem());
            }
        });

        // K ueber einem Item in einem Inventar oder Server-Menue
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                ScreenKeyboardEvents.afterKeyPress(screen).register((s, event) -> {
                    var slot = ((SlotAccessor) s).fake$hovered();
                    if (capture.matches(event) && slot != null) Fakes.capture(slot.getItem());
                });
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (mc.level == null) Fakes.reset(); });

        int[] ticks = {0};
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null) return;
            ticks[0]++;
            if (ticks[0] % 100 == 0) Fakes.collect();
            if (ticks[0] % 20 == 0) Fakes.snapshot();
            if (ticks[0] % 200 == 0) Fakes.saveIfDirty();
        });

        // /spawn und /rtp in Einzelspielerwelten (braucht Cheats). Auf Servern bleiben die echten Befehle.
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.getCurrentServer() != null) return true;
            String cmd = command.trim().toLowerCase();
            if (cmd.equals("spawn")) {
                mc.player.connection.sendCommand("spreadplayers 0 0 0 1 false @s");
                return false;
            }
            if (cmd.equals("rtp")) {
                mc.player.connection.sendCommand("spreadplayers 0 0 200 5000 false @s");
                return false;
            }
            return true;
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("fakeclient", "leaderboard"), (g, tick) -> Fakes.drawLeaderboard(g));

        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> overlay ? message : Fakes.chat(message));

        // kleines Fake-Client-Logo oben rechts
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("fakeclient", "watermark"), (g, tick) -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (!Config.data.watermark || !Fakes.active()) return;
                    int accent = Theme.accent();
                    String text = "Fake Client";
                    int w = mc.font.width(text) + 12;
                    int x = g.guiWidth() - w - 4, y = 4;
                    g.fill(x, y, x + w, y + 14, 0xB0000000);
                    g.fill(x, y, x + 2, y + 14, 0xFF000000 | accent);
                    g.text(mc.font, text, x + 7, y + 3, 0xFF000000 | accent, true);
                });

        // Fake-Items werden nur gezeichnet, nie ins echte Inventar gelegt
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("fakeclient", "items"), (g, tick) -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (!Fakes.active()) return;
                    var items = Fakes.library();
                    for (int i = 0; i < 9; i++) {
                        int n = Config.data.hotbar[i];
                        if (n <= 0 || n > items.size() || !mc.player.getInventory().getItem(i).isEmpty()) continue;
                        ItemStack stack = items.get(n - 1);
                        int x = g.guiWidth() / 2 - 88 + i * 20;
                        int y = g.guiHeight() - 19;
                        g.item(stack, x, y);
                        g.itemDecorations(mc.font, stack, x, y);
                    }
                });
    }

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping(name, InputConstants.Type.KEYBOARD, code, KeyMapping.Category.MISC));
    }
}
